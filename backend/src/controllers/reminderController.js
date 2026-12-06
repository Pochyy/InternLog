const { runReminders } = require('../services/reminderService');

/**
 * POST /api/reminders/run
 * Manual, self-scoped reminder check. The authenticated student can only trigger
 * checks for their own account; there is no user id, date, or type in the body.
 */
async function runManualReminders(req, res) {
  try {
    const result = await runReminders({ userId: req.user.user_id, force: true });
    const message = result.enabled
      ? 'Reminder check completed.'
      : 'Reminders are disabled by configuration.';

    return res.status(200).json({
      success: true,
      message,
      data: result
    });
  } catch (error) {
    console.error('Manual reminder trigger error:', error);
    return res.status(500).json({
      success: false,
      message: 'An error occurred while running the reminder check.'
    });
  }
}

module.exports = { runManualReminders };
