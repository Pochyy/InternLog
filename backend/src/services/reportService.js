const crypto = require('crypto');
const { queryOne, queryAll, execute } = require('../config/db');
const {
  getDateInTimeZone,
  isValidDateString,
  addDays,
  getDayName,
  getWeekStart,
  minutesToHours
} = require('../utils/dateTime');
const { summarizeWeeklyReport: requestGeminiWeeklySummary } = require('./geminiService');
const {
  DEFAULT_REPORT_PAGE_SIZE,
  buildPagination
} = require('../utils/pagination');

const APP_TIMEZONE = process.env.APP_TIMEZONE || 'Asia/Manila';
const SUMMARY_MAX_LENGTH = 5000;
const JOURNAL_EXCERPT_MAX_LENGTH = 400;
const DAY_MS = 24 * 60 * 60 * 1000;

class ReportError extends Error {
  constructor(message, statusCode = 400) {
    super(message);
    this.name = 'ReportError';
    this.statusCode = statusCode;
  }
}

function resolveToday(today) {
  return today || getDateInTimeZone(new Date(), APP_TIMEZONE);
}

function daysBetween(from, to) {
  const [fromYear, fromMonth, fromDay] = from.split('-').map(Number);
  const [toYear, toMonth, toDay] = to.split('-').map(Number);
  return Math.round(
    (Date.UTC(toYear, toMonth - 1, toDay) - Date.UTC(fromYear, fromMonth - 1, fromDay)) / DAY_MS
  );
}

function getProfile(userId) {
  const profile = queryOne('SELECT * FROM ojt_profiles WHERE user_id = ?', [userId]);
  if (!profile) {
    throw new ReportError(
      'Please configure your OJT profile before generating weekly reports.',
      400
    );
  }
  return profile;
}

function getPeriod(userId, today) {
  const profile = getProfile(userId);
  const currentDate = resolveToday(today);
  return {
    profile,
    today: currentDate,
    firstWeekStart: getWeekStart(profile.start_date),
    currentWeekStart: getWeekStart(currentDate)
  };
}

function validateWeek(userId, weekStart, today) {
  if (!isValidDateString(weekStart)) {
    throw new ReportError('Week start must be a valid calendar date in YYYY-MM-DD format.', 400);
  }

  if (weekStart !== getWeekStart(weekStart)) {
    throw new ReportError('Week start must be a Monday in YYYY-MM-DD format.', 400);
  }

  const period = getPeriod(userId, today);
  if (weekStart < period.firstWeekStart || weekStart > period.currentWeekStart) {
    throw new ReportError('The requested week must fall within your OJT period.', 400);
  }

  return {
    ...period,
    weekStart,
    weekEnd: addDays(weekStart, 6),
    weekNumber: Math.floor(daysBetween(period.firstWeekStart, weekStart) / 7) + 1
  };
}

function sumCompletedMinutes(userId, weekStart, weekEnd, ojtStartDate) {
  const row = queryOne(
    `SELECT COALESCE(SUM(rendered_minutes), 0) AS minutes
     FROM daily_time_logs
     WHERE user_id = ? AND status = 'completed'
       AND log_date BETWEEN ? AND ? AND log_date >= ?`,
    [userId, weekStart, weekEnd, ojtStartDate]
  );
  return Number(row?.minutes || 0);
}

function serializeReport(row) {
  if (!row) return null;
  return {
    report_id: row.report_id,
    week_start: row.week_start,
    week_end: row.week_end,
    total_minutes: Number(row.total_minutes || 0),
    summary: row.summary,
    created_at: row.created_at,
    updated_at: row.updated_at
  };
}

function normalizeExcerpt(value) {
  if (value === null || value === undefined) return '';
  return String(value).replace(/\s+/g, ' ').trim().slice(0, JOURNAL_EXCERPT_MAX_LENGTH);
}

function excerptForJournal(journalRow) {
  return normalizeExcerpt(journalRow.polished_content || journalRow.raw_notes || '');
}

function normalizeSummary(summary) {
  const text = typeof summary === 'string' ? summary.trim() : '';
  if (text.length < 1 || text.length > SUMMARY_MAX_LENGTH) {
    throw new ReportError('Summary must be between 1 and 5,000 characters long.', 400);
  }
  return text;
}

/**
 * Every Monday-based week from the OJT start week through the current week,
 * with rendered minutes and saved-report state per week.
 */
function listReportWeeks(userId, today, options = {}) {
  const page = options.page || 1;
  const limit = options.limit || DEFAULT_REPORT_PAGE_SIZE;
  const period = getPeriod(userId, today);
  const weeks = [];
  let cursor = period.firstWeekStart;
  let weekNumber = 1;

  while (cursor <= period.currentWeekStart) {
    const weekEnd = addDays(cursor, 6);
    const totalMinutes = sumCompletedMinutes(
      userId,
      cursor,
      weekEnd,
      period.profile.start_date
    );
    const saved = queryOne(
      'SELECT report_id FROM weekly_reports WHERE user_id = ? AND week_start = ?',
      [userId, cursor]
    );

    weeks.push({
      week_number: weekNumber,
      week_start: cursor,
      week_end: weekEnd,
      total_minutes: totalMinutes,
      total_hours: minutesToHours(totalMinutes),
      has_saved_report: Boolean(saved),
      report_id: saved ? saved.report_id : null
    });

    cursor = addDays(cursor, 7);
    weekNumber += 1;
  }

  const total = weeks.length;
  const start = (page - 1) * limit;

  return {
    weeks: weeks.slice(start, start + limit),
    current_week_start: period.currentWeekStart,
    pagination: buildPagination(page, limit, total)
  };
}

function getWeeklyReportDetail(userId, weekStart, today) {
  const week = validateWeek(userId, weekStart, today);
  const totalMinutes = sumCompletedMinutes(
    userId,
    week.weekStart,
    week.weekEnd,
    week.profile.start_date
  );

  const logRows = queryAll(
    `SELECT log_id, log_date, time_in, time_out, break_minutes, rendered_minutes, status
     FROM daily_time_logs
     WHERE user_id = ? AND status = 'completed'
       AND log_date BETWEEN ? AND ? AND log_date >= ?
     ORDER BY log_date ASC`,
    [userId, week.weekStart, week.weekEnd, week.profile.start_date]
  );

  const journalRows = queryAll(
    `SELECT journal_id, entry_date, raw_notes, polished_content, ai_assisted
     FROM journal_entries
     WHERE user_id = ? AND entry_date BETWEEN ? AND ?
     ORDER BY entry_date ASC`,
    [userId, week.weekStart, week.weekEnd]
  );

  const logsByDate = new Map(logRows.map((row) => [row.log_date, row]));
  const journalsByDate = new Map(journalRows.map((row) => [row.entry_date, row]));
  const dates = Array.from(new Set([...logsByDate.keys(), ...journalsByDate.keys()])).sort();

  const dailyRows = dates.map((date) => {
    const log = logsByDate.get(date) || null;
    const journal = journalsByDate.get(date) || null;
    const renderedMinutes = log ? Number(log.rendered_minutes || 0) : null;

    return {
      date,
      day: getDayName(date),
      log_id: log ? log.log_id : null,
      time_in: log ? log.time_in : null,
      time_out: log ? log.time_out : null,
      break_minutes: log ? Number(log.break_minutes) : null,
      rendered_minutes: renderedMinutes,
      hours: renderedMinutes === null ? null : minutesToHours(renderedMinutes),
      status: log ? log.status : null,
      journal_id: journal ? journal.journal_id : null,
      journal_excerpt: journal ? excerptForJournal(journal) : null
    };
  });

  const journalExcerpts = journalRows.map((row) => ({
    journal_id: row.journal_id,
    entry_date: row.entry_date,
    excerpt: excerptForJournal(row),
    ai_assisted: Boolean(row.ai_assisted)
  }));

  const saved = queryOne(
    'SELECT * FROM weekly_reports WHERE user_id = ? AND week_start = ?',
    [userId, week.weekStart]
  );
  const student = queryOne(
    'SELECT full_name, email, student_id_number, academic_program FROM users WHERE user_id = ?',
    [userId]
  );

  return {
    week_number: week.weekNumber,
    week_start: week.weekStart,
    week_end: week.weekEnd,
    total_minutes: totalMinutes,
    total_hours: minutesToHours(totalMinutes),
    daily_rows: dailyRows,
    journal_excerpts: journalExcerpts,
    saved_report: serializeReport(saved),
    student: {
      full_name: student?.full_name || '',
      email: student?.email || '',
      student_id_number: student?.student_id_number || null,
      academic_program: student?.academic_program || null
    },
    ojt_profile: {
      company_name: week.profile.company_name,
      required_hours: Number(week.profile.required_hours) || 0,
      start_date: week.profile.start_date,
      working_days: week.profile.working_days
    }
  };
}

async function summarizeWeeklyReport(userId, weekStart, today) {
  const detail = getWeeklyReportDetail(userId, weekStart, today);
  const result = await requestGeminiWeeklySummary({
    weekStart: detail.week_start,
    weekEnd: detail.week_end,
    dailyRows: detail.daily_rows,
    journalExcerpts: detail.journal_excerpts
  });

  return {
    draft: result.draft,
    model: result.model,
    week_start: detail.week_start,
    week_end: detail.week_end
  };
}

function saveWeeklyReport(userId, weekStart, summary, today) {
  const week = validateWeek(userId, weekStart, today);
  const text = normalizeSummary(summary);
  const totalMinutes = sumCompletedMinutes(
    userId,
    week.weekStart,
    week.weekEnd,
    week.profile.start_date
  );
  const now = new Date().toISOString();
  const existing = queryOne(
    'SELECT * FROM weekly_reports WHERE user_id = ? AND week_start = ?',
    [userId, week.weekStart]
  );

  const updateExisting = (reportId) => {
    execute(
      `UPDATE weekly_reports
       SET week_end = ?, total_minutes = ?, summary = ?, updated_at = ?
       WHERE report_id = ? AND user_id = ?`,
      [week.weekEnd, totalMinutes, text, now, reportId, userId]
    );
    const updated = queryOne(
      'SELECT * FROM weekly_reports WHERE report_id = ? AND user_id = ?',
      [reportId, userId]
    );
    return { report: serializeReport(updated), created: false };
  };

  if (existing) {
    return updateExisting(existing.report_id);
  }

  const reportId = crypto.randomUUID();
  try {
    execute(
      `INSERT INTO weekly_reports (
         report_id, user_id, week_start, week_end, total_minutes, summary, created_at, updated_at
       ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)`,
      [reportId, userId, week.weekStart, week.weekEnd, totalMinutes, text, now, now]
    );
  } catch (error) {
    if (/UNIQUE constraint failed/i.test(String(error.message))) {
      const raced = queryOne(
        'SELECT report_id FROM weekly_reports WHERE user_id = ? AND week_start = ?',
        [userId, week.weekStart]
      );
      if (raced) {
        return updateExisting(raced.report_id);
      }
    }
    throw error;
  }

  const created = queryOne(
    'SELECT * FROM weekly_reports WHERE report_id = ? AND user_id = ?',
    [reportId, userId]
  );
  return { report: serializeReport(created), created: true };
}

function updateWeeklyReport(userId, reportId, summary, today) {
  const text = normalizeSummary(summary);
  const existing = queryOne(
    'SELECT * FROM weekly_reports WHERE report_id = ? AND user_id = ?',
    [reportId, userId]
  );

  if (!existing) {
    throw new ReportError('Weekly report not found.', 404);
  }

  const period = getPeriod(userId, today);
  const totalMinutes = sumCompletedMinutes(
    userId,
    existing.week_start,
    addDays(existing.week_start, 6),
    period.profile.start_date
  );
  const now = new Date().toISOString();

  execute(
    `UPDATE weekly_reports SET total_minutes = ?, summary = ?, updated_at = ?
     WHERE report_id = ? AND user_id = ?`,
    [totalMinutes, text, now, reportId, userId]
  );

  const updated = queryOne(
    'SELECT * FROM weekly_reports WHERE report_id = ? AND user_id = ?',
    [reportId, userId]
  );
  return serializeReport(updated);
}

function getReportForPdf(userId, reportId, today) {
  const row = queryOne('SELECT * FROM weekly_reports WHERE report_id = ? AND user_id = ?', [
    reportId,
    userId
  ]);

  if (!row) {
    throw new ReportError('Weekly report not found.', 404);
  }

  const detail = getWeeklyReportDetail(userId, row.week_start, today);
  const report = serializeReport(row);

  return {
    detail: { ...detail, saved_report: report },
    report
  };
}

module.exports = {
  ReportError,
  SUMMARY_MAX_LENGTH,
  listReportWeeks,
  getWeeklyReportDetail,
  summarizeWeeklyReport,
  saveWeeklyReport,
  updateWeeklyReport,
  getReportForPdf
};
