const express = require('express');
const router = express.Router();
const {
  listJournals,
  getJournal,
  createJournal,
  updateJournal,
  deleteJournal,
  aiPolish
} = require('../controllers/journalController');
const { authenticateToken, requireRole } = require('../middleware/auth');

// All journal routes require authentication and the student role.
router.use(authenticateToken);
router.use(requireRole('student'));

router.get('/', listJournals);
router.post('/ai-polish', aiPolish);
router.post('/', createJournal);
router.get('/:journalId', getJournal);
router.put('/:journalId', updateJournal);
router.delete('/:journalId', deleteJournal);

module.exports = router;
