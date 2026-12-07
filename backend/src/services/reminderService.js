const crypto = require('crypto');
const { queryOne, queryAll, execute } = require('../config/db');
const { getDateInTimeZone, getWeekStart, addDays, getDayName } = require('../utils/dateTime');
const { normalizeWorkingDays, isWorkingDay, getMetrics } = require('./metricsService');
const { sendEmail } = require('./emailService');
const {
  acquireSchedulerLock,
  releaseSchedulerLock,
  cleanupExpiredSchedulerLocks
} = require('./schedulerLockService');

const APP_TIMEZONE = process.env.APP_TIMEZONE || 'Asia/Manila';
const DEFAULT_APP_BASE_URL = 'http://localhost:5173';
const UNLOGGED_DAY = 'unlogged_day';
const PENDING_WEEKLY_REPORT = 'pending_weekly_report';
const SCHEDULER_INTERVAL_MS = 15 * 60 * 1000;

let reminderTimer = null;
let lastRunDate = null;

function appBaseUrl() {
  return (process.env.APP_BASE_URL || DEFAULT_APP_BASE_URL).replace(/\/+$/, '');
}

function findNotification(userId, type, referenceDate) {
  return queryOne(
    `SELECT * FROM notification_logs
     WHERE user_id = ? AND notification_type = ? AND reference_date = ?`,
    [userId, type, referenceDate]
  );
}

/**
 * Claims the (user, type, date) slot. Sent rows are terminal; failed and pending
 * rows are retried so a transient provider error does not suppress the reminder.
 */
function beginNotification(userId, type, referenceDate) {
  const existing = findNotification(userId, type, referenceDate);

  if (existing) {
    if (existing.status === 'sent') {
      return { skip: false, alreadySent: true, notificationId: existing.notification_id };
    }

    execute(
      `UPDATE notification_logs
       SET status = 'pending', sent_at = NULL, provider_message_id = NULL, error_message = NULL
       WHERE notification_id = ?`,
      [existing.notification_id]
    );
    return { skip: false, alreadySent: false, notificationId: existing.notification_id };
  }

  const notificationId = crypto.randomUUID();
  try {
    execute(
      `INSERT INTO notification_logs (
         notification_id, user_id, notification_type, reference_date,
         sent_at, status, provider_message_id, error_message
       ) VALUES (?, ?, ?, ?, NULL, 'pending', NULL, NULL)`,
      [notificationId, userId, type, referenceDate]
    );
    return { skip: false, alreadySent: false, notificationId };
  } catch (error) {
    if (/UNIQUE constraint failed/i.test(String(error.message))) {
      const raced = findNotification(userId, type, referenceDate);
      if (raced) {
        return {
          skip: false,
          alreadySent: raced.status === 'sent',
          notificationId: raced.notification_id
        };
      }
    }
    throw error;
  }
}

function finishNotification(notificationId, { status, messageId = null, error = null }) {
  const now = new Date().toISOString();
  execute(
    `UPDATE notification_logs
     SET status = ?, sent_at = ?, provider_message_id = ?, error_message = ?
     WHERE notification_id = ?`,
    [
      status,
      status === 'sent' ? now : null,
      messageId || null,
      error ? String(error).slice(0, 500) : null,
      notificationId
    ]
  );
}

function escapeHtml(value) {
  return String(value === null || value === undefined ? '' : value)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

function buildUnloggedDayEmail({ fullName, date, dayName, appBaseUrl: baseUrl }) {
  const name = String(fullName || 'Student').trim() || 'Student';
  const link = `${String(baseUrl || '').replace(/\/+$/, '')}/time-logs`;

  return {
    subject: `InternLog reminder: log your hours for ${date}`,
    textContent: [
      `Hi ${name},`,
      '',
      `No completed time log was found for ${date} (${dayName}).`,
      `Log your hours here: ${link}`,
      '',
      '— InternLog'
    ].join('\n'),
    htmlContent:
      `<p>Hi ${escapeHtml(name)},</p>` +
      `<p>No completed time log was found for ${escapeHtml(date)} (${escapeHtml(dayName)}).</p>` +
      `<p><a href="${escapeHtml(link)}">Open Time Logs</a></p>` +
      '<p>— InternLog</p>'
  };
}

function buildPendingWeeklyReportEmail({ fullName, weekStart, weekEnd, appBaseUrl: baseUrl }) {
  const name = String(fullName || 'Student').trim() || 'Student';
  const link = `${String(baseUrl || '').replace(/\/+$/, '')}/reports`;

  return {
    subject: `InternLog reminder: weekly report for ${weekStart} to ${weekEnd} is pending`,
    textContent: [
      `Hi ${name},`,
      '',
      `Your weekly report for ${weekStart} to ${weekEnd} has not been saved yet.`,
      `Compile and save it here: ${link}`,
      '',
      '— InternLog'
    ].join('\n'),
    htmlContent:
      `<p>Hi ${escapeHtml(name)},</p>` +
      `<p>Your weekly report for ${escapeHtml(weekStart)} to ${escapeHtml(weekEnd)} has not been saved yet.</p>` +
      `<p><a href="${escapeHtml(link)}">Open Weekly Reports</a></p>` +
      '<p>— InternLog</p>'
  };
}

function recordResult(summary, userId, outcome) {
  if (outcome.status === 'sent') {
    summary.sent += 1;
  } else if (outcome.status === 'failed') {
    summary.failed += 1;
  } else {
    summary.skipped += 1;
  }
  summary.results.push({ user_id: userId, ...outcome });
}

async function deliverNotification({
  userId,
  type,
  referenceDate,
  email,
  recipient
}) {
  const begun = beginNotification(userId, type, referenceDate);
  if (begun.alreadySent) {
    return { status: 'skipped', reason: 'already_notified' };
  }

  const result = await sendEmail({ to: recipient, ...email });

  if (result.ok) {
    finishNotification(begun.notificationId, {
      status: 'sent',
      messageId: result.messageId
    });
    return { status: 'sent' };
  }

  finishNotification(begun.notificationId, { status: 'failed', error: result.error });
  return { status: 'failed', error: result.error };
}

async function deliverUnloggedDayReminder(student, today, dayName) {
  if (today < student.start_date) {
    return { status: 'skipped', reason: 'before_ojt_start' };
  }

  const workingDays = normalizeWorkingDays(student.working_days);
  if (!isWorkingDay(today, workingDays)) {
    return { status: 'skipped', reason: 'not_working_day' };
  }

  const metrics = getMetrics(student.user_id);
  if (metrics.required_hours > 0 && metrics.rendered_hours >= metrics.required_hours) {
    return { status: 'skipped', reason: 'hours_complete' };
  }

  const completed = queryOne(
    `SELECT log_id FROM daily_time_logs
     WHERE user_id = ? AND log_date = ? AND status = 'completed'`,
    [student.user_id, today]
  );
  if (completed) {
    return { status: 'skipped', reason: 'already_logged' };
  }

  return deliverNotification({
    userId: student.user_id,
    type: UNLOGGED_DAY,
    referenceDate: today,
    email: buildUnloggedDayEmail({
      fullName: student.full_name,
      date: today,
      dayName,
      appBaseUrl: appBaseUrl()
    }),
    recipient: student.email
  });
}

async function deliverPendingWeeklyReportReminder(student, referenceDate) {
  const weekStart = getWeekStart(referenceDate);
  const weekEnd = addDays(weekStart, 6);
  const profile = queryOne('SELECT * FROM ojt_profiles WHERE user_id = ?', [student.user_id]);

  if (!profile) {
    return { status: 'skipped', reason: 'no_profile' };
  }

  if (weekStart < getWeekStart(profile.start_date)) {
    return { status: 'skipped', reason: 'before_ojt_start' };
  }

  const metrics = getMetrics(student.user_id);
  if (metrics.required_hours > 0 && metrics.rendered_hours >= metrics.required_hours) {
    return { status: 'skipped', reason: 'hours_complete' };
  }

  const logs = queryOne(
    `SELECT COUNT(*) AS count FROM daily_time_logs
     WHERE user_id = ? AND log_date BETWEEN ? AND ? AND status = 'completed'`,
    [student.user_id, weekStart, weekEnd]
  );
  const journals = queryOne(
    `SELECT COUNT(*) AS count FROM journal_entries
     WHERE user_id = ? AND entry_date BETWEEN ? AND ?`,
    [student.user_id, weekStart, weekEnd]
  );

  if (Number(logs?.count || 0) === 0 && Number(journals?.count || 0) === 0) {
    return { status: 'skipped', reason: 'no_week_entries' };
  }

  const savedReport = queryOne(
    'SELECT report_id FROM weekly_reports WHERE user_id = ? AND week_start = ?',
    [student.user_id, weekStart]
  );
  if (savedReport) {
    return { status: 'skipped', reason: 'report_saved' };
  }

  return deliverNotification({
    userId: student.user_id,
    type: PENDING_WEEKLY_REPORT,
    referenceDate: weekStart,
    email: buildPendingWeeklyReportEmail({
      fullName: student.full_name,
      weekStart,
      weekEnd,
      appBaseUrl: appBaseUrl()
    }),
    recipient: student.email
  });
}

async function runUnloggedDayReminders({ today, userId } = {}) {
  const currentDate = today || getDateInTimeZone(new Date(), APP_TIMEZONE);
  const dayName = getDayName(currentDate);

  let sql = `SELECT u.user_id, u.full_name, u.email,
                    p.start_date, p.working_days, p.required_hours
             FROM users u
             JOIN ojt_profiles p ON p.user_id = u.user_id
             WHERE u.role = 'student'`;
  const params = [];

  if (userId) {
    sql += ' AND u.user_id = ?';
    params.push(userId);
  }

  const students = queryAll(sql, params);
  const summary = { candidates: students.length, sent: 0, skipped: 0, failed: 0, results: [] };

  for (const student of students) {
    try {
      const outcome = await deliverUnloggedDayReminder(student, currentDate, dayName);
      recordResult(summary, student.user_id, outcome);
    } catch (error) {
      console.error('[reminderService] unlogged-day reminder failed:', error.message);
      recordResult(summary, student.user_id, { status: 'failed', error: error.message });
    }
  }

  return summary;
}

async function runPendingWeeklyReportReminders({ referenceDate, userId, force = false } = {}) {
  const currentDate = referenceDate || getDateInTimeZone(new Date(), APP_TIMEZONE);
  const weeklyDay = process.env.REMINDER_WEEKLY_DAY || 'Friday';

  if (!force && getDayName(currentDate) !== weeklyDay) {
    return {
      skipped: true,
      reason: 'not_weekly_check_day',
      candidates: 0,
      sent: 0,
      skipped: 0,
      failed: 0,
      results: []
    };
  }

  const weekStart = getWeekStart(currentDate);

  let sql = `SELECT u.user_id, u.full_name, u.email, p.profile_id
             FROM users u
             LEFT JOIN ojt_profiles p ON p.user_id = u.user_id
             WHERE u.role = 'student'`;
  const params = [];

  if (userId) {
    sql += ' AND u.user_id = ?';
    params.push(userId);
  }

  const students = queryAll(sql, params);
  const summary = { candidates: students.length, sent: 0, skipped: 0, failed: 0, results: [] };

  for (const student of students) {
    try {
      const outcome = student.profile_id
        ? await deliverPendingWeeklyReportReminder(student, currentDate)
        : { status: 'skipped', reason: 'no_profile' };
      recordResult(summary, student.user_id, outcome);
    } catch (error) {
      console.error('[reminderService] weekly reminder failed:', error.message);
      recordResult(summary, student.user_id, { status: 'failed', error: error.message });
    }
  }

  summary.week_start = weekStart;
  summary.week_end = addDays(weekStart, 6);

  return summary;
}

async function runReminders({ userId, today, force = false } = {}) {
  const currentDate = today || getDateInTimeZone(new Date(), APP_TIMEZONE);

  if (process.env.ENABLE_REMINDERS !== 'true') {
    return {
      enabled: false,
      skipped: true,
      reason: 'disabled',
      today: currentDate,
      unlogged: { candidates: 0, sent: 0, skipped: 0, failed: 0, results: [] },
      weekly: { candidates: 0, sent: 0, skipped: 0, failed: 0, results: [] }
    };
  }

  const unlogged = await runUnloggedDayReminders({ today: currentDate, userId });
  const weekly = await runPendingWeeklyReportReminders({
    referenceDate: currentDate,
    userId,
    force
  });

  return { enabled: true, today: currentDate, unlogged, weekly };
}

function getLocalDateAndHour() {
  const parts = new Intl.DateTimeFormat('en-US', {
    timeZone: APP_TIMEZONE,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    hourCycle: 'h23'
  }).formatToParts(new Date());

  const values = {};
  for (const part of parts) {
    if (part.type !== 'literal') {
      values[part.type] = part.value;
    }
  }

  return {
    date: `${values.year}-${values.month}-${values.day}`,
    hour: Number(values.hour)
  };
}

function startReminderScheduler() {
  if (reminderTimer) return reminderTimer;

  reminderTimer = setInterval(async () => {
    try {
      const { date, hour } = getLocalDateAndHour();
      const targetHour = Number(process.env.REMINDER_HOUR || 18);

      if (hour !== targetHour || lastRunDate === date) {
        return;
      }

      const lockKey = `reminder-${date}`;
      if (!acquireSchedulerLock(lockKey)) {
        console.log('[reminderScheduler] skipped', date, '- another instance owns the run lock');
        return;
      }

      lastRunDate = date;
      let result;

      try {
        result = await runReminders({ today: date });
        cleanupExpiredSchedulerLocks();
      } catch (error) {
        // Allow another tick to retry after a failed run.
        releaseSchedulerLock(lockKey);
        throw error;
      }

      console.log(
        '[reminderScheduler] tick',
        JSON.stringify({
          date,
          enabled: result.enabled,
          unlogged: {
            candidates: result.unlogged.candidates,
            sent: result.unlogged.sent,
            failed: result.unlogged.failed,
            skipped: result.unlogged.skipped
          },
          weekly: {
            candidates: result.weekly.candidates,
            sent: result.weekly.sent,
            failed: result.weekly.failed,
            skipped: result.weekly.skipped
          }
        })
      );
    } catch (error) {
      console.error('[reminderScheduler] tick failed:', error.message);
    }
  }, SCHEDULER_INTERVAL_MS);

  reminderTimer.unref?.();
  return reminderTimer;
}

module.exports = {
  UNLOGGED_DAY,
  PENDING_WEEKLY_REPORT,
  buildUnloggedDayEmail,
  buildPendingWeeklyReportEmail,
  escapeHtml,
  runUnloggedDayReminders,
  runPendingWeeklyReportReminders,
  runReminders,
  startReminderScheduler
};
