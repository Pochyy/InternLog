const crypto = require('crypto');
const { queryOne, queryAll, execute } = require('../config/db');
const { getDateInTimeZone, isValidDateString } = require('../utils/dateTime');
const { escapeLike } = require('../utils/validation');
const { parsePagination, buildPagination } = require('../utils/pagination');
const { GeminiError, checkRateLimit, polishJournal } = require('../services/geminiService');

const APP_TIMEZONE = process.env.APP_TIMEZONE || 'Asia/Manila';

function serializeJournal(row) {
  if (!row) return null;
  return {
    ...row,
    ai_assisted: Boolean(row.ai_assisted)
  };
}

function normalizeOptionalText(value) {
  if (value === null || value === undefined) return null;
  const text = String(value).trim();
  return text === '' ? null : text;
}

function parseAiAssisted(value, fallback = false) {
  if (value === undefined) return fallback;
  return value === true || value === 1 || value === '1' || value === 'true';
}

function validateJournalPayload(body, { partial = false } = {}) {
  const errors = [];
  const output = {};

  const has = (key) => Object.prototype.hasOwnProperty.call(body, key);

  if (!partial || has('entry_date')) {
    if (!isValidDateString(body.entry_date)) {
      errors.push('Journal date must be a valid calendar date in YYYY-MM-DD format.');
    } else {
      const today = getDateInTimeZone(new Date(), APP_TIMEZONE);
      if (body.entry_date > today) {
        errors.push('Journal entries cannot be dated in the future.');
      } else {
        output.entry_date = body.entry_date;
      }
    }
  }

  if (!partial || has('raw_notes')) {
    const rawNotes = typeof body.raw_notes === 'string' ? body.raw_notes.trim() : '';
    if (rawNotes.length < 10 || rawNotes.length > 10000) {
      errors.push('Raw notes must be between 10 and 10,000 characters long.');
    } else {
      output.raw_notes = rawNotes;
    }
  }

  const optionalFields = [
    ['polished_content', 15000, 'Polished content'],
    ['skills_learned', 3000, 'Skills learned'],
    ['challenges_encountered', 3000, 'Challenges encountered']
  ];

  for (const [field, maxLength, label] of optionalFields) {
    if (has(field)) {
      const normalized = normalizeOptionalText(body[field]);
      if (normalized && normalized.length > maxLength) {
        errors.push(`${label} must be ${maxLength} characters or fewer.`);
      } else {
        output[field] = normalized;
      }
    }
  }

  if (has('ai_assisted')) {
    output.ai_assisted = parseAiAssisted(body.ai_assisted) ? 1 : 0;
  }

  return { errors, output };
}

function listJournals(req, res) {
  try {
    const userId = req.user.user_id;
    const from = req.query.from ? String(req.query.from).trim() : null;
    const to = req.query.to ? String(req.query.to).trim() : null;
    const query = req.query.q ? String(req.query.q).trim() : '';

    if (from && !isValidDateString(from)) {
      return res.status(400).json({
        success: false,
        message: 'The from filter must be a valid date in YYYY-MM-DD format.'
      });
    }

    if (to && !isValidDateString(to)) {
      return res.status(400).json({
        success: false,
        message: 'The to filter must be a valid date in YYYY-MM-DD format.'
      });
    }

    if (from && to && from > to) {
      return res.status(400).json({
        success: false,
        message: 'The from date cannot be later than the to date.'
      });
    }

    if (query.length > 100) {
      return res.status(400).json({
        success: false,
        message: 'Journal search keywords must be 100 characters or fewer.'
      });
    }

    let pagination;
    try {
      pagination = parsePagination(req.query);
    } catch (error) {
      if (error instanceof RangeError) {
        return res.status(400).json({ success: false, message: error.message });
      }
      throw error;
    }

    let where = 'WHERE user_id = ?';
    const params = [userId];

    if (from) {
      where += ' AND entry_date >= ?';
      params.push(from);
    }

    if (to) {
      where += ' AND entry_date <= ?';
      params.push(to);
    }

    if (query) {
      const like = `%${escapeLike(query)}%`;
      where += ` AND (
        raw_notes LIKE ? ESCAPE '\\'
        OR polished_content LIKE ? ESCAPE '\\'
        OR skills_learned LIKE ? ESCAPE '\\'
        OR challenges_encountered LIKE ? ESCAPE '\\'
      )`;
      params.push(like, like, like, like);
    }

    const totalRow = queryOne(`SELECT COUNT(*) AS count FROM journal_entries ${where}`, params);
    const rows = queryAll(
      `SELECT * FROM journal_entries ${where}
       ORDER BY entry_date DESC, updated_at DESC
       LIMIT ? OFFSET ?`,
      [...params, pagination.limit, pagination.offset]
    );
    const total = Number(totalRow?.count || 0);

    return res.status(200).json({
      success: true,
      data: {
        journals: rows.map(serializeJournal),
        pagination: buildPagination(pagination.page, pagination.limit, total)
      }
    });
  } catch (error) {
    console.error('List journals error:', error);
    return res.status(500).json({
      success: false,
      message: 'Failed to retrieve journal entries.'
    });
  }
}

function getJournal(req, res) {
  try {
    const userId = req.user.user_id;
    const journal = queryOne('SELECT * FROM journal_entries WHERE journal_id = ? AND user_id = ?', [
      req.params.journalId,
      userId
    ]);

    if (!journal) {
      return res.status(404).json({
        success: false,
        message: 'Journal entry not found.'
      });
    }

    return res.status(200).json({
      success: true,
      data: {
        journal: serializeJournal(journal)
      }
    });
  } catch (error) {
    console.error('Get journal error:', error);
    return res.status(500).json({
      success: false,
      message: 'Failed to retrieve the journal entry.'
    });
  }
}

function createJournal(req, res) {
  try {
    const userId = req.user.user_id;
    const body = req.body || {};
    const { errors, output } = validateJournalPayload(body);

    if (errors.length > 0) {
      return res.status(400).json({
        success: false,
        message: errors[0]
      });
    }

    const existing = queryOne(
      'SELECT * FROM journal_entries WHERE user_id = ? AND entry_date = ?',
      [userId, output.entry_date]
    );

    if (existing) {
      return res.status(409).json({
        success: false,
        message: 'A journal entry already exists for this date. Edit the existing entry instead.',
        data: {
          existing_journal: serializeJournal(existing)
        }
      });
    }

    const now = new Date().toISOString();
    const journalId = crypto.randomUUID();

    execute(
      `INSERT INTO journal_entries (
         journal_id, user_id, entry_date, raw_notes, polished_content,
         skills_learned, challenges_encountered, ai_assisted, created_at, updated_at
       ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
      [
        journalId,
        userId,
        output.entry_date,
        output.raw_notes,
        output.polished_content || null,
        output.skills_learned || null,
        output.challenges_encountered || null,
        output.ai_assisted || 0,
        now,
        now
      ]
    );

    const created = queryOne(
      'SELECT * FROM journal_entries WHERE journal_id = ? AND user_id = ?',
      [journalId, userId]
    );

    return res.status(201).json({
      success: true,
      message: 'Journal entry created successfully.',
      data: {
        journal: serializeJournal(created)
      }
    });
  } catch (error) {
    if (/UNIQUE constraint failed/i.test(String(error.message))) {
      return res.status(409).json({
        success: false,
        message: 'A journal entry already exists for this date. Edit the existing entry instead.'
      });
    }

    console.error('Create journal error:', error);
    return res.status(500).json({
      success: false,
      message: 'An error occurred while creating the journal entry.'
    });
  }
}

function updateJournal(req, res) {
  try {
    const userId = req.user.user_id;
    const journalId = req.params.journalId;
    const body = req.body || {};
    const existing = queryOne(
      'SELECT * FROM journal_entries WHERE journal_id = ? AND user_id = ?',
      [journalId, userId]
    );

    if (!existing) {
      return res.status(404).json({
        success: false,
        message: 'Journal entry not found.'
      });
    }

    const { errors, output } = validateJournalPayload(body, { partial: true });
    if (errors.length > 0) {
      return res.status(400).json({
        success: false,
        message: errors[0]
      });
    }

    const nextEntryDate = output.entry_date || existing.entry_date;
    if (nextEntryDate !== existing.entry_date) {
      const duplicate = queryOne(
        'SELECT journal_id FROM journal_entries WHERE user_id = ? AND entry_date = ? AND journal_id != ?',
        [userId, nextEntryDate, journalId]
      );
      if (duplicate) {
        return res.status(409).json({
          success: false,
          message: 'A journal entry already exists for this date. Edit the existing entry instead.'
        });
      }
    }

    const now = new Date().toISOString();
    const next = {
      entry_date: nextEntryDate,
      raw_notes: output.raw_notes !== undefined ? output.raw_notes : existing.raw_notes,
      polished_content:
        output.polished_content !== undefined ? output.polished_content : existing.polished_content,
      skills_learned:
        output.skills_learned !== undefined ? output.skills_learned : existing.skills_learned,
      challenges_encountered:
        output.challenges_encountered !== undefined
          ? output.challenges_encountered
          : existing.challenges_encountered,
      ai_assisted:
        output.ai_assisted !== undefined ? output.ai_assisted : existing.ai_assisted
    };

    execute(
      `UPDATE journal_entries
       SET entry_date = ?, raw_notes = ?, polished_content = ?, skills_learned = ?,
           challenges_encountered = ?, ai_assisted = ?, updated_at = ?
       WHERE journal_id = ? AND user_id = ?`,
      [
        next.entry_date,
        next.raw_notes,
        next.polished_content,
        next.skills_learned,
        next.challenges_encountered,
        next.ai_assisted,
        now,
        journalId,
        userId
      ]
    );

    const updated = queryOne(
      'SELECT * FROM journal_entries WHERE journal_id = ? AND user_id = ?',
      [journalId, userId]
    );

    return res.status(200).json({
      success: true,
      message: 'Journal entry updated successfully.',
      data: {
        journal: serializeJournal(updated)
      }
    });
  } catch (error) {
    if (/UNIQUE constraint failed/i.test(String(error.message))) {
      return res.status(409).json({
        success: false,
        message: 'A journal entry already exists for this date. Edit the existing entry instead.'
      });
    }

    console.error('Update journal error:', error);
    return res.status(500).json({
      success: false,
      message: 'An error occurred while updating the journal entry.'
    });
  }
}

async function aiPolish(req, res) {
  try {
    const userId = req.user.user_id;
    const body = req.body || {};
    const rawNotes = typeof body.raw_notes === 'string' ? body.raw_notes.trim() : '';

    if (rawNotes.length < 10 || rawNotes.length > 10000) {
      return res.status(400).json({
        success: false,
        message: 'Raw notes must be between 10 and 10,000 characters long.'
      });
    }

    const skillsLearned =
      body.skills_learned === undefined || body.skills_learned === null
        ? ''
        : String(body.skills_learned).trim();
    const challengesEncountered =
      body.challenges_encountered === undefined || body.challenges_encountered === null
        ? ''
        : String(body.challenges_encountered).trim();

    if (skillsLearned.length > 3000) {
      return res.status(400).json({
        success: false,
        message: 'Skills learned must be 3,000 characters or fewer.'
      });
    }

    if (challengesEncountered.length > 3000) {
      return res.status(400).json({
        success: false,
        message: 'Challenges encountered must be 3,000 characters or fewer.'
      });
    }

    let entryDate = null;
    if (body.entry_date !== undefined && body.entry_date !== null && body.entry_date !== '') {
      if (!isValidDateString(body.entry_date)) {
        return res.status(400).json({
          success: false,
          message: 'Journal date must be a valid calendar date in YYYY-MM-DD format.'
        });
      }

      const today = getDateInTimeZone(new Date(), APP_TIMEZONE);
      if (body.entry_date > today) {
        return res.status(400).json({
          success: false,
          message: 'Journal entries cannot be dated in the future.'
        });
      }

      entryDate = body.entry_date;
    }

    checkRateLimit(userId);

    const result = await polishJournal({
      rawNotes,
      skillsLearned,
      challengesEncountered,
      entryDate
    });

    return res.status(200).json({
      success: true,
      message: 'AI draft generated. Review and edit it before saving.',
      data: {
        draft: result.draft,
        model: result.model,
        persisted: false
      }
    });
  } catch (error) {
    if (error instanceof GeminiError) {
      if (error.retryAfterSeconds) {
        res.set('Retry-After', String(error.retryAfterSeconds));
      }
      return res.status(error.statusCode).json({
        success: false,
        message: error.message
      });
    }

    console.error('AI polish error:', error);
    return res.status(500).json({
      success: false,
      message: 'An error occurred while generating the AI journal draft.'
    });
  }
}

function deleteJournal(req, res) {
  try {
    const userId = req.user.user_id;
    const journalId = req.params.journalId;
    const existing = queryOne(
      'SELECT journal_id FROM journal_entries WHERE journal_id = ? AND user_id = ?',
      [journalId, userId]
    );

    if (!existing) {
      return res.status(404).json({
        success: false,
        message: 'Journal entry not found.'
      });
    }

    execute('DELETE FROM journal_entries WHERE journal_id = ? AND user_id = ?', [
      journalId,
      userId
    ]);

    return res.status(200).json({
      success: true,
      message: 'Journal entry deleted successfully.',
      data: {
        journal_id: journalId
      }
    });
  } catch (error) {
    console.error('Delete journal error:', error);
    return res.status(500).json({
      success: false,
      message: 'An error occurred while deleting the journal entry.'
    });
  }
}

module.exports = {
  listJournals,
  getJournal,
  createJournal,
  updateJournal,
  deleteJournal,
  aiPolish
};
