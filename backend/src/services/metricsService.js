const { queryOne, execute } = require('../config/db');
const { minutesToHours } = require('../utils/dateTime');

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

  return {
    profile_configured: true,
    required_hours: requiredHours,
    rendered_hours: renderedHours,
    remaining_hours: remainingHours,
    completion_percentage: completionPercentage,
    estimated_completion_date: profile.estimated_completion_date || null,
    completed_days: completedDays,
    average_daily_hours: completedDays > 0 ? Number((renderedHours / completedDays).toFixed(2)) : 0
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
  getMetrics,
  recalculateProfileCache
};
