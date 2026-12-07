const crypto = require('crypto');
const { queryOne, queryAll, execute, transaction } = require('../config/db');
const {
  getDateInTimeZone,
  isValidDateString,
  isValidTimeString,
  timeToMinutes,
  minutesToHours
} = require('../utils/dateTime');
const { isIntegerInRange } = require('../utils/validation');
const { parsePagination, buildPagination } = require('../utils/pagination');
const { getMetrics, recalculateProfileCache } = require('../services/metricsService');

const APP_TIMEZONE = process.env.APP_TIMEZONE || 'Asia/Manila';

function serializeLog(row) {
  if (!row) return null;
  return {
    ...row,
    break_minutes: Number(row.break_minutes),
    rendered_minutes: Number(row.rendered_minutes),
    hours_rendered: minutesToHours(row.rendered_minutes)
  };
}

function getActiveSession(userId) {
  return queryOne(
    `SELECT * FROM daily_time_logs
     WHERE user_id = ? AND status = 'in_progress'
     ORDER BY log_date DESC, created_at DESC
     LIMIT 1`,
    [userId]
  );
}

function getToday(req, res) {
  try {
    const userId = req.user.user_id;
    const date = getDateInTimeZone(new Date(), APP_TIMEZONE);
    const profile = queryOne('SELECT user_id FROM ojt_profiles WHERE user_id = ?', [userId]);
    const log = queryOne('SELECT * FROM daily_time_logs WHERE user_id = ? AND log_date = ?', [
      userId,
      date
    ]);
    const activeSession = getActiveSession(userId);

    return res.status(200).json({
      success: true,
      data: {
        date,
        log: serializeLog(log),
        active_session: serializeLog(activeSession),
        profile_configured: Boolean(profile)
      }
    });
  } catch (error) {
    console.error('Get today log error:', error);
    return res.status(500).json({
      success: false,
      message: 'Failed to retrieve today’s time log.'
    });
  }
}

function getSummary(req, res) {
  try {
    const userId = req.user.user_id;
    const metrics = getMetrics(userId);
    const activeSession = getActiveSession(userId);

    return res.status(200).json({
      success: true,
      data: {
        ...metrics,
        active_session: serializeLog(activeSession)
      }
    });
  } catch (error) {
    console.error('Get log summary error:', error);
    return res.status(500).json({
      success: false,
      message: 'Failed to retrieve time log summary.'
    });
  }
}

function timeIn(req, res) {
  try {
    const userId = req.user.user_id;
    const { log_date, time_in, break_minutes } = req.body || {};
    const profile = queryOne('SELECT * FROM ojt_profiles WHERE user_id = ?', [userId]);

    if (!profile) {
      return res.status(400).json({
        success: false,
        message: 'Please configure your OJT profile before logging training hours.'
      });
    }

    if (!isValidDateString(log_date)) {
      return res.status(400).json({
        success: false,
        message: 'Please provide a valid calendar date in YYYY-MM-DD format.'
      });
    }

    const today = getDateInTimeZone(new Date(), APP_TIMEZONE);
    if (log_date > today) {
      return res.status(400).json({
        success: false,
        message: 'Future dates cannot be logged.'
      });
    }

    if (profile.start_date && log_date < profile.start_date) {
      return res.status(400).json({
        success: false,
        message: `Time logs cannot be dated before your official OJT start date (${profile.start_date}).`
      });
    }

    if (!isValidTimeString(time_in)) {
      return res.status(400).json({
        success: false,
        message: 'Time In must be a valid 24-hour time in HH:MM format.'
      });
    }

    const breakMinutes = break_minutes === undefined || break_minutes === null ? 60 : break_minutes;
    if (!isIntegerInRange(breakMinutes, 0, 480)) {
      return res.status(400).json({
        success: false,
        message: 'Break minutes must be a whole number between 0 and 480.'
      });
    }

    const activeSession = getActiveSession(userId);
    if (activeSession) {
      return res.status(409).json({
        success: false,
        message: `You have an unfinished session for ${activeSession.log_date}. Complete or delete it before starting a new one.`,
        data: {
          active_session: serializeLog(activeSession)
        }
      });
    }

    const existing = queryOne('SELECT * FROM daily_time_logs WHERE user_id = ? AND log_date = ?', [
      userId,
      log_date
    ]);
    if (existing) {
      return res.status(409).json({
        success: false,
        message: 'A time log already exists for this date. Edit the existing log instead.',
        data: {
          existing_log: serializeLog(existing)
        }
      });
    }

    const now = new Date().toISOString();
    const logId = crypto.randomUUID();

    execute(
      `INSERT INTO daily_time_logs (
         log_id, user_id, log_date, time_in, time_out, break_minutes,
         rendered_minutes, status, created_at, updated_at
       ) VALUES (?, ?, ?, ?, NULL, ?, 0, 'in_progress', ?, ?)`,
      [logId, userId, log_date, time_in, Number(breakMinutes), now, now]
    );

    const created = queryOne('SELECT * FROM daily_time_logs WHERE log_id = ? AND user_id = ?', [
      logId,
      userId
    ]);

    return res.status(201).json({
      success: true,
      message: 'Time In recorded successfully.',
      data: {
        log: serializeLog(created),
        metrics: getMetrics(userId)
      }
    });
  } catch (error) {
    if (/UNIQUE constraint failed/i.test(String(error.message))) {
      return res.status(409).json({
        success: false,
        message: 'A time log already exists for this date. Edit the existing log instead.'
      });
    }

    console.error('Time in error:', error);
    return res.status(500).json({
      success: false,
      message: 'An error occurred while recording Time In.'
    });
  }
}

function timeOut(req, res) {
  try {
    const userId = req.user.user_id;
    const { logId } = req.params;
    const { time_out } = req.body || {};
    const log = queryOne('SELECT * FROM daily_time_logs WHERE log_id = ? AND user_id = ?', [
      logId,
      userId
    ]);

    if (!log) {
      return res.status(404).json({
        success: false,
        message: 'Time log not found.'
      });
    }

    if (log.status === 'completed') {
      return res.status(400).json({
        success: false,
        message: 'This time log is already completed. Edit it instead.'
      });
    }

    if (!isValidTimeString(time_out)) {
      return res.status(400).json({
        success: false,
        message: 'Time Out must be a valid 24-hour time in HH:MM format.'
      });
    }

    const inMinutes = timeToMinutes(log.time_in);
    const outMinutes = timeToMinutes(time_out);
    const shiftMinutes = outMinutes - inMinutes;
    const renderedMinutes = shiftMinutes - Number(log.break_minutes);

    if (shiftMinutes <= 0) {
      return res.status(400).json({
        success: false,
        message: 'Time Out must be later than Time In on the same calendar day.'
      });
    }

    if (renderedMinutes <= 0) {
      return res.status(400).json({
        success: false,
        message: 'The break must be shorter than the total shift so rendered hours are greater than zero.'
      });
    }

    if (shiftMinutes > 960) {
      return res.status(400).json({
        success: false,
        message: 'A single time log cannot exceed 16 hours.'
      });
    }

    const now = new Date().toISOString();
    transaction(() => {
      execute(
        `UPDATE daily_time_logs
         SET time_out = ?, rendered_minutes = ?, status = 'completed', updated_at = ?
         WHERE log_id = ? AND user_id = ?`,
        [time_out, renderedMinutes, now, logId, userId]
      );

      recalculateProfileCache(userId);
    });

    const updated = queryOne('SELECT * FROM daily_time_logs WHERE log_id = ? AND user_id = ?', [
      logId,
      userId
    ]);

    return res.status(200).json({
      success: true,
      message: 'Time Out recorded successfully.',
      data: {
        log: serializeLog(updated),
        metrics: getMetrics(userId)
      }
    });
  } catch (error) {
    console.error('Time out error:', error);
    return res.status(500).json({
      success: false,
      message: 'An error occurred while recording Time Out.'
    });
  }
}

function listLogs(req, res) {
  try {
    const userId = req.user.user_id;
    const from = req.query.from ? String(req.query.from).trim() : null;
    const to = req.query.to ? String(req.query.to).trim() : null;

    if (from && !isValidDateString(from)) {
      return res.status(400).json({
        success: false,
        message: 'The from filter must be a valid date in YYYY-MM-DD format.'
      });
    }

    if (to && !isValidDateString(to)) {
      return res.status(400).json({
        success: false,
        message: 'The to filter must be a valid date in YYYY-MM-DD format.'
      });
    }

    if (from && to && from > to) {
      return res.status(400).json({
        success: false,
        message: 'The from date cannot be later than the to date.'
      });
    }

    let pagination;
    try {
      pagination = parsePagination(req.query);
    } catch (error) {
      if (error instanceof RangeError) {
        return res.status(400).json({ success: false, message: error.message });
      }
      throw error;
    }

    let where = 'WHERE user_id = ?';
    const params = [userId];

    if (from) {
      where += ' AND log_date >= ?';
      params.push(from);
    }

    if (to) {
      where += ' AND log_date <= ?';
      params.push(to);
    }

    const totalRow = queryOne(`SELECT COUNT(*) AS count FROM daily_time_logs ${where}`, params);
    const minutesRow = queryOne(
      `SELECT COALESCE(SUM(rendered_minutes), 0) AS minutes FROM daily_time_logs ${where}`,
      params
    );
    const rows = queryAll(
      `SELECT * FROM daily_time_logs ${where}
       ORDER BY log_date DESC, created_at DESC
       LIMIT ? OFFSET ?`,
      [...params, pagination.limit, pagination.offset]
    );
    const total = Number(totalRow?.count || 0);

    return res.status(200).json({
      success: true,
      data: {
        logs: rows.map(serializeLog),
        summary: getMetrics(userId),
        filtered_hours: minutesToHours(Number(minutesRow?.minutes || 0)),
        pagination: buildPagination(pagination.page, pagination.limit, total)
      }
    });
  } catch (error) {
    console.error('List logs error:', error);
    return res.status(500).json({
      success: false,
      message: 'Failed to retrieve time logs.'
    });
  }
}

function updateLog(req, res) {
  try {
    const userId = req.user.user_id;
    const { logId } = req.params;
    const body = req.body || {};
    const log = queryOne('SELECT * FROM daily_time_logs WHERE log_id = ? AND user_id = ?', [
      logId,
      userId
    ]);

    if (!log) {
      return res.status(404).json({
        success: false,
        message: 'Time log not found.'
      });
    }

    const profile = queryOne('SELECT * FROM ojt_profiles WHERE user_id = ?', [userId]);
    if (!profile) {
      return res.status(400).json({
        success: false,
        message: 'Please configure your OJT profile before changing training hours.'
      });
    }

    const has = (key) => Object.prototype.hasOwnProperty.call(body, key);
    const newLogDate = has('log_date') ? body.log_date : log.log_date;
    const newTimeIn = has('time_in') ? body.time_in : log.time_in;
    const newTimeOut = has('time_out') ? body.time_out : log.time_out;
    const newBreakMinutes = has('break_minutes') ? body.break_minutes : log.break_minutes;

    if (!isValidDateString(newLogDate)) {
      return res.status(400).json({
        success: false,
        message: 'Please provide a valid calendar date in YYYY-MM-DD format.'
      });
    }

    const today = getDateInTimeZone(new Date(), APP_TIMEZONE);
    if (newLogDate > today) {
      return res.status(400).json({
        success: false,
        message: 'Future dates cannot be logged.'
      });
    }

    if (profile.start_date && newLogDate < profile.start_date) {
      return res.status(400).json({
        success: false,
        message: `Time logs cannot be dated before your official OJT start date (${profile.start_date}).`
      });
    }

    if (newLogDate !== log.log_date) {
      const duplicate = queryOne(
        'SELECT log_id FROM daily_time_logs WHERE user_id = ? AND log_date = ? AND log_id != ?',
        [userId, newLogDate, logId]
      );
      if (duplicate) {
        return res.status(409).json({
          success: false,
          message: 'A time log already exists for this date. Edit the existing log instead.'
        });
      }
    }

    if (!isValidTimeString(newTimeIn)) {
      return res.status(400).json({
        success: false,
        message: 'Time In must be a valid 24-hour time in HH:MM format.'
      });
    }

    if (!isIntegerInRange(newBreakMinutes, 0, 480)) {
      return res.status(400).json({
        success: false,
        message: 'Break minutes must be a whole number between 0 and 480.'
      });
    }

    const clearingCompletedTimeOut =
      log.status === 'completed' &&
      has('time_out') &&
      (newTimeOut === null || newTimeOut === undefined || String(newTimeOut).trim() === '');

    if (clearingCompletedTimeOut) {
      return res.status(400).json({
        success: false,
        message: 'A completed time log cannot be changed back to an in-progress session.'
      });
    }

    const normalizedTimeOut =
      newTimeOut === null || newTimeOut === undefined || String(newTimeOut).trim() === ''
        ? null
        : String(newTimeOut).trim();

    let renderedMinutes = 0;
    let status = 'in_progress';

    if (normalizedTimeOut) {
      if (!isValidTimeString(normalizedTimeOut)) {
        return res.status(400).json({
          success: false,
          message: 'Time Out must be a valid 24-hour time in HH:MM format.'
        });
      }

      const inMinutes = timeToMinutes(newTimeIn);
      const outMinutes = timeToMinutes(normalizedTimeOut);
      const shiftMinutes = outMinutes - inMinutes;
      renderedMinutes = shiftMinutes - Number(newBreakMinutes);

      if (shiftMinutes <= 0) {
        return res.status(400).json({
          success: false,
          message: 'Time Out must be later than Time In on the same calendar day.'
        });
      }

      if (renderedMinutes <= 0) {
        return res.status(400).json({
          success: false,
          message: 'The break must be shorter than the total shift so rendered hours are greater than zero.'
        });
      }

      if (shiftMinutes > 960) {
        return res.status(400).json({
          success: false,
          message: 'A single time log cannot exceed 16 hours.'
        });
      }

      status = 'completed';
    }

    const now = new Date().toISOString();
    transaction(() => {
      execute(
        `UPDATE daily_time_logs
         SET log_date = ?, time_in = ?, time_out = ?, break_minutes = ?,
             rendered_minutes = ?, status = ?, updated_at = ?
         WHERE log_id = ? AND user_id = ?`,
        [
          newLogDate,
          newTimeIn,
          normalizedTimeOut,
          Number(newBreakMinutes),
          renderedMinutes,
          status,
          now,
          logId,
          userId
        ]
      );

      recalculateProfileCache(userId);
    });

    const updated = queryOne('SELECT * FROM daily_time_logs WHERE log_id = ? AND user_id = ?', [
      logId,
      userId
    ]);

    return res.status(200).json({
      success: true,
      message: 'Time log updated successfully.',
      data: {
        log: serializeLog(updated),
        metrics: getMetrics(userId)
      }
    });
  } catch (error) {
    if (/UNIQUE constraint failed/i.test(String(error.message))) {
      return res.status(409).json({
        success: false,
        message: 'A time log already exists for this date. Edit the existing log instead.'
      });
    }

    console.error('Update log error:', error);
    return res.status(500).json({
      success: false,
      message: 'An error occurred while updating the time log.'
    });
  }
}

function deleteLog(req, res) {
  try {
    const userId = req.user.user_id;
    const { logId } = req.params;
    const log = queryOne('SELECT log_id FROM daily_time_logs WHERE log_id = ? AND user_id = ?', [
      logId,
      userId
    ]);

    if (!log) {
      return res.status(404).json({
        success: false,
        message: 'Time log not found.'
      });
    }

    transaction(() => {
      execute('DELETE FROM daily_time_logs WHERE log_id = ? AND user_id = ?', [logId, userId]);
      recalculateProfileCache(userId);
    });

    return res.status(200).json({
      success: true,
      message: 'Time log deleted successfully.',
      data: {
        metrics: getMetrics(userId)
      }
    });
  } catch (error) {
    console.error('Delete log error:', error);
    return res.status(500).json({
      success: false,
      message: 'An error occurred while deleting the time log.'
    });
  }
}

module.exports = {
  getToday,
  getSummary,
  listLogs,
  timeIn,
  timeOut,
  updateLog,
  deleteLog
};
