const express = require('express');
const router = express.Router();
const { runManualReminders } = require('../controllers/reminderController');
const { authenticateToken, requireRole } = require('../middleware/auth');

// Reminder checks require authentication and the student role.
router.use(authenticateToken);
router.use(requireRole('student'));

router.post('/run', runManualReminders);

module.exports = router;
