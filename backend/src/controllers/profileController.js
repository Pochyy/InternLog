const crypto = require('crypto');
const { queryOne, execute, transaction } = require('../config/db');
const { DAY_NAMES, isValidDateString } = require('../utils/dateTime');
const { getMetrics, recalculateProfileCache } = require('../services/metricsService');

function withLiveMetrics(profile, metrics) {
  if (!profile) return null;
  return {
    ...profile,
    rendered_hours: metrics.rendered_hours,
    estimated_completion_date: metrics.estimated_completion_date
  };
}

/**
 * GET /api/profile
 * Retrieves the student's OJT profile and computed dashboard metrics
 * (SRS FR-1.4, FR-1.5, FR-2.4, FR-2.5).
 */
function getProfile(req, res) {
  try {
    const userId = req.user.user_id;
    const profile = queryOne('SELECT * FROM ojt_profiles WHERE user_id = ?', [userId]);
    const metrics = getMetrics(userId);

    return res.status(200).json({
      success: true,
      data: {
        ojt_profile: withLiveMetrics(profile, metrics),
        metrics
      }
    });
  } catch (error) {
    console.error('Get profile error:', error);
    return res.status(500).json({
      success: false,
      message: 'Failed to retrieve OJT profile.'
    });
  }
}

/**
 * PUT /api/profile
 * Configures or updates the student's OJT parameters (Host Company Name,
 * Total Required Hours, Official Start Date, Working Days).
 * Aligned with SRS FR-1.4 and FR-1.5.
 */
function upsertProfile(req, res) {
  try {
    const userId = req.user.user_id;
    const { company_name, required_hours, start_date, working_days } = req.body || {};

    if (!company_name || !required_hours || !start_date || !working_days) {
      return res.status(400).json({
        success: false,
        message:
          'Company Name, Total Required Hours, Official Start Date, and Working Days are all required.'
      });
    }

    const trimmedCompany = String(company_name).trim();
    if (trimmedCompany.length < 2) {
      return res.status(400).json({
        success: false,
        message: 'Host Company Name must be at least 2 characters long.'
      });
    }

    const parsedHours = Number(required_hours);
    if (isNaN(parsedHours) || parsedHours <= 0 || parsedHours > 2000) {
      return res.status(400).json({
        success: false,
        message: 'Total Required Hours must be a positive number between 1 and 2000.'
      });
    }

    if (!isValidDateString(start_date)) {
      return res.status(400).json({
        success: false,
        message: 'Official Start Date must be a valid calendar date in YYYY-MM-DD format.'
      });
    }

    const rawDays = Array.isArray(working_days)
      ? working_days
      : String(working_days).split(',');
    const normalizedDays = rawDays.map((day) => String(day).trim()).filter(Boolean);

    if (normalizedDays.length === 0) {
      return res.status(400).json({
        success: false,
        message: 'Please select at least one working day.'
      });
    }

    const invalidDay = normalizedDays.find((day) => !DAY_NAMES.includes(day));
    if (invalidDay) {
      return res.status(400).json({
        success: false,
        message: `Invalid working day: ${invalidDay}. Use full day names such as Monday or Friday.`
      });
    }

    const workingDaysStr = normalizedDays.join(',');
    const existing = queryOne('SELECT * FROM ojt_profiles WHERE user_id = ?', [userId]);
    const now = new Date().toISOString();

    transaction(() => {
      if (existing) {
        execute(
          `UPDATE ojt_profiles
           SET company_name = ?, required_hours = ?, start_date = ?, working_days = ?, updated_at = ?
           WHERE user_id = ?`,
          [trimmedCompany, parsedHours, start_date, workingDaysStr, now, userId]
        );
      } else {
        execute(
          `INSERT INTO ojt_profiles (
             profile_id, user_id, company_name, required_hours, rendered_hours,
             start_date, working_days, estimated_completion_date, updated_at
           ) VALUES (?, ?, ?, ?, 0, ?, ?, NULL, ?)`,
          [
            crypto.randomUUID(),
            userId,
            trimmedCompany,
            parsedHours,
            start_date,
            workingDaysStr,
            now
          ]
        );
      }

      recalculateProfileCache(userId);
    });

    const updatedProfile = queryOne('SELECT * FROM ojt_profiles WHERE user_id = ?', [userId]);
    const metrics = getMetrics(userId);

    return res.status(200).json({
      success: true,
      message: 'OJT Profile configuration saved successfully.',
      data: {
        ojt_profile: withLiveMetrics(updatedProfile, metrics),
        metrics
      }
    });
  } catch (error) {
    console.error('Upsert profile error:', error);
    return res.status(500).json({
      success: false,
      message: 'Failed to save OJT profile configuration.'
    });
  }
}

module.exports = {
  getProfile,
  upsertProfile
};
