const express = require('express');
const router = express.Router();
const {
  getToday,
  getSummary,
  listLogs,
  timeIn,
  timeOut,
  updateLog,
  deleteLog
} = require('../controllers/logController');
const { authenticateToken, requireRole } = require('../middleware/auth');

// All time log routes require authentication and the student role.
router.use(authenticateToken);
router.use(requireRole('student'));

router.get('/', listLogs);
router.get('/today', getToday);
router.get('/summary', getSummary);
router.post('/time-in', timeIn);
router.put('/:logId/time-out', timeOut);
router.put('/:logId', updateLog);
router.delete('/:logId', deleteLog);

module.exports = router;
