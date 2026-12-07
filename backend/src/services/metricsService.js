const { queryOne, execute } = require('../config/db');
const {
  minutesToHours,
  getDateInTimeZone,
  addDays,
  getDayName
} = require('../utils/dateTime');

const APP_TIMEZONE = process.env.APP_TIMEZONE || 'Asia/Manila';

function normalizeWorkingDays(workingDays) {
  if (Array.isArray(workingDays)) {
    return workingDays.map((day) => String(day).trim()).filter(Boolean);
  }

  return String(workingDays || '')
    .split(',')
    .map((day) => day.trim())
    .filter(Boolean);
}

function isWorkingDay(dateString, workingDays) {
  return workingDays.includes(getDayName(dateString));
}

/**
 * Forecasts the completion date from remaining hours, the student's actual
 * average daily output, and the configured working-day schedule.
 */
function computeEstimatedCompletionDate({
  startDate,
  requiredHours,
  renderedHours,
  averageDailyHours,
  workingDays,
  today
}) {
  const currentDate = today || getDateInTimeZone(new Date(), APP_TIMEZONE);
  const remaining = Number(requiredHours) - Number(renderedHours);

  if (!Number.isFinite(remaining) || remaining <= 0) {
    return currentDate;
  }

  const activeDays = normalizeWorkingDays(workingDays);
  if (activeDays.length === 0) {
    return null;
  }

  const parsedAverage = Number(averageDailyHours);
  const dailyHours =
    Number.isFinite(parsedAverage) && parsedAverage > 0 ? Math.min(parsedAverage, 24) : 8;

  let cursor = startDate && startDate > currentDate ? startDate : currentDate;
  let remainingHours = remaining;
  let safetyCounter = 0;

  while (remainingHours > 0 && safetyCounter < 1500) {
    if (isWorkingDay(cursor, activeDays)) {
      remainingHours -= dailyHours;
      if (remainingHours <= 0) {
        return cursor;
      }
    }

    cursor = addDays(cursor, 1);
    safetyCounter++;
  }

  return null;
}

function getMetrics(userId) {
  const profile = queryOne('SELECT * FROM ojt_profiles WHERE user_id = ?', [userId]);

  if (!profile) {
    return {
      profile_configured: false,
      required_hours: 0,
      rendered_hours: 0,
      remaining_hours: 0,
      completion_percentage: 0,
      estimated_completion_date: null,
      completed_days: 0,
      average_daily_hours: 0
    };
  }

  const totals = queryOne(
    `SELECT COALESCE(SUM(rendered_minutes), 0) AS minutes,
            COUNT(*) AS completed_days
     FROM daily_time_logs
     WHERE user_id = ? AND status = 'completed'`,
    [userId]
  );

  const renderedMinutes = Number(totals?.minutes || 0);
  const completedDays = Number(totals?.completed_days || 0);
  const renderedHours = minutesToHours(renderedMinutes);
  const requiredHours = Number(profile.required_hours) || 0;
  const remainingHours = Math.max(0, Number((requiredHours - renderedHours).toFixed(2)));
  const completionPercentage =
    requiredHours > 0
      ? Math.min(100, Number(((renderedHours / requiredHours) * 100).toFixed(1)))
      : 0;
  const averageDailyHours =
    completedDays > 0 ? Number((renderedHours / completedDays).toFixed(2)) : 8;
  const workingDays = normalizeWorkingDays(profile.working_days);
  const today = getDateInTimeZone(new Date(), APP_TIMEZONE);
  const estimatedCompletionDate = computeEstimatedCompletionDate({
    startDate: profile.start_date,
    requiredHours,
    renderedHours,
    averageDailyHours,
    workingDays,
    today
  });

  return {
    profile_configured: true,
    required_hours: requiredHours,
    rendered_hours: renderedHours,
    remaining_hours: remainingHours,
    completion_percentage: completionPercentage,
    estimated_completion_date: estimatedCompletionDate,
    completed_days: completedDays,
    average_daily_hours: averageDailyHours
  };
}

function recalculateProfileCache(userId) {
  const profile = queryOne('SELECT * FROM ojt_profiles WHERE user_id = ?', [userId]);
  if (!profile) return null;

  const metrics = getMetrics(userId);
  const now = new Date().toISOString();

  execute(
    `UPDATE ojt_profiles
     SET rendered_hours = ?, estimated_completion_date = ?, updated_at = ?
     WHERE user_id = ?`,
    [metrics.rendered_hours, metrics.estimated_completion_date, now, userId]
  );

  return metrics;
}

module.exports = {
  computeEstimatedCompletionDate,
  normalizeWorkingDays,
  isWorkingDay,
  getMetrics,
  recalculateProfileCache
};
