const { queryOne } = require('../config/db');
const { GeminiError, checkRateLimit } = require('../services/geminiService');
const {
  ReportError,
  listReportWeeks,
  getWeeklyReportDetail,
  summarizeWeeklyReport,
  saveWeeklyReport,
  updateWeeklyReport,
  getReportForPdf
} = require('../services/reportService');
const { renderWeeklyReportPdf } = require('../services/pdfService');
const { getDateInTimeZone } = require('../utils/dateTime');
const { parsePagination } = require('../utils/pagination');

const APP_TIMEZONE = process.env.APP_TIMEZONE || 'Asia/Manila';

function todayString() {
  return getDateInTimeZone(new Date(), APP_TIMEZONE);
}

function handleError(error, res, logLabel) {
  if (error instanceof ReportError) {
    return res.status(error.statusCode).json({
      success: false,
      message: error.message
    });
  }

  if (error instanceof GeminiError) {
    if (error.retryAfterSeconds) {
      res.set('Retry-After', String(error.retryAfterSeconds));
    }
    return res.status(error.statusCode).json({
      success: false,
      message: error.message
    });
  }

  console.error(`${logLabel}:`, error);
  return res.status(500).json({
    success: false,
    message: 'An unexpected error occurred while processing the weekly report.'
  });
}

function listWeeks(req, res) {
  try {
    let pagination;
    try {
      pagination = parsePagination(req.query, { defaultLimit: 100 });
    } catch (error) {
      if (error instanceof RangeError) {
        return res.status(400).json({ success: false, message: error.message });
      }
      throw error;
    }

    const data = listReportWeeks(req.user.user_id, todayString(), pagination);
    return res.status(200).json({ success: true, data });
  } catch (error) {
    return handleError(error, res, 'List report weeks error');
  }
}

function getWeeklyDetail(req, res) {
  try {
    const weekStart = req.query.week_start ? String(req.query.week_start).trim() : '';
    if (!weekStart) {
      return res.status(400).json({
        success: false,
        message: 'week_start is required in YYYY-MM-DD format.'
      });
    }

    const detail = getWeeklyReportDetail(req.user.user_id, weekStart, todayString());
    return res.status(200).json({ success: true, data: detail });
  } catch (error) {
    return handleError(error, res, 'Get weekly report detail error');
  }
}

async function summarizeWeek(req, res) {
  try {
    const userId = req.user.user_id;
    const weekStart =
      req.body && req.body.week_start ? String(req.body.week_start).trim() : '';

    if (!weekStart) {
      return res.status(400).json({
        success: false,
        message: 'week_start is required in YYYY-MM-DD format.'
      });
    }

    const detail = getWeeklyReportDetail(userId, weekStart, todayString());
    if (detail.daily_rows.length === 0 && detail.journal_excerpts.length === 0) {
      return res.status(400).json({
        success: false,
        message: 'No completed time logs or journal entries were found for this week.'
      });
    }

    checkRateLimit(userId);
    const result = await summarizeWeeklyReport(userId, weekStart, todayString());

    return res.status(200).json({
      success: true,
      message: 'AI weekly summary draft generated. Review and edit it before saving.',
      data: {
        draft: result.draft,
        model: result.model,
        persisted: false,
        week_start: result.week_start,
        week_end: result.week_end
      }
    });
  } catch (error) {
    return handleError(error, res, 'AI weekly summary error');
  }
}

function saveWeeklyReportHandler(req, res) {
  try {
    const userId = req.user.user_id;
    const body = req.body || {};
    const weekStart = body.week_start ? String(body.week_start).trim() : '';

    if (!weekStart) {
      return res.status(400).json({
        success: false,
        message: 'week_start is required in YYYY-MM-DD format.'
      });
    }

    const { report, created } = saveWeeklyReport(userId, weekStart, body.summary, todayString());

    return res.status(created ? 201 : 200).json({
      success: true,
      message: created
        ? 'Weekly report saved successfully.'
        : 'Weekly report updated successfully.',
      data: { report }
    });
  } catch (error) {
    return handleError(error, res, 'Save weekly report error');
  }
}

function updateWeeklyReportHandler(req, res) {
  try {
    const userId = req.user.user_id;
    const reportId = req.params.reportId;
    const body = req.body || {};

    const existing = queryOne(
      'SELECT report_id, week_start FROM weekly_reports WHERE report_id = ? AND user_id = ?',
      [reportId, userId]
    );

    if (!existing) {
      return res.status(404).json({
        success: false,
        message: 'Weekly report not found.'
      });
    }

    if (
      body.week_start !== undefined &&
      body.week_start !== null &&
      String(body.week_start).trim() !== existing.week_start
    ) {
      return res.status(400).json({
        success: false,
        message: 'The report week cannot be changed.'
      });
    }

    const report = updateWeeklyReport(userId, reportId, body.summary, todayString());

    return res.status(200).json({
      success: true,
      message: 'Weekly report updated successfully.',
      data: { report }
    });
  } catch (error) {
    return handleError(error, res, 'Update weekly report error');
  }
}

async function downloadWeeklyReportPdf(req, res) {
  try {
    const userId = req.user.user_id;
    const { detail } = getReportForPdf(userId, req.params.reportId, todayString());
    const buffer = await renderWeeklyReportPdf(detail);

    res.set({
      'Content-Type': 'application/pdf',
      'Content-Disposition': `attachment; filename="InternLog-Weekly-Report-${detail.week_start}.pdf"`,
      'Content-Length': buffer.length
    });
    return res.status(200).send(buffer);
  } catch (error) {
    return handleError(error, res, 'Weekly report PDF error');
  }
}

module.exports = {
  listWeeks,
  getWeeklyDetail,
  summarizeWeek,
  saveWeeklyReportHandler,
  updateWeeklyReportHandler,
  downloadWeeklyReportPdf
};
