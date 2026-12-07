const express = require('express');
const router = express.Router();
const {
  listWeeks,
  getWeeklyDetail,
  summarizeWeek,
  saveWeeklyReportHandler,
  updateWeeklyReportHandler,
  downloadWeeklyReportPdf
} = require('../controllers/reportController');
const { authenticateToken, requireRole } = require('../middleware/auth');

// All weekly report routes require authentication and the student role.
router.use(authenticateToken);
router.use(requireRole('student'));

router.get('/weeks', listWeeks);
router.get('/weekly', getWeeklyDetail);
router.post('/weekly/summarize', summarizeWeek);
router.post('/weekly', saveWeeklyReportHandler);
router.put('/weekly/:reportId', updateWeeklyReportHandler);
router.get('/weekly/:reportId/pdf', downloadWeeklyReportPdf);

module.exports = router;
