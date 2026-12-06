const PDFDocument = require('pdfkit');
const { getDateInTimeZone } = require('../utils/dateTime');

const APP_TIMEZONE = process.env.APP_TIMEZONE || 'Asia/Manila';
const PAGE_MARGIN = 50;
const BOTTOM_LIMIT = 730;
const HEADER_ROW_HEIGHT = 18;
const FONT_BODY = 'Helvetica';
const FONT_BOLD = 'Helvetica-Bold';

// Widths sum to the A4 content width (595.28 - 2 * 50) so the grid closes cleanly.
const TABLE_COLUMNS = [
  { key: 'date', label: 'Date', width: 62 },
  { key: 'day', label: 'Day', width: 62 },
  { key: 'time_in', label: 'Time In', width: 42 },
  { key: 'time_out', label: 'Time Out', width: 44 },
  { key: 'break_minutes', label: 'Break', width: 40 },
  { key: 'hours', label: 'Hours', width: 40 },
  { key: 'journal_excerpt', label: 'Journal Notes', width: 205 }
];

/**
 * PDFKit's built-in fonts use WinAnsi encoding, so non-ASCII typography is
 * normalized instead of throwing away the whole cell.
 */
function sanitizeText(value) {
  if (value === null || value === undefined) return '';
  return String(value)
    .replace(/[\u2018\u2019\u201A\u201B]/g, "'")
    .replace(/[\u201C\u201D\u201E\u201F]/g, '"')
    .replace(/[\u2013\u2014]/g, '-')
    .replace(/\u2026/g, '...')
    .replace(/[^\t\n\r\x20-\x7E]/g, '');
}

function formatCell(value, key) {
  if (value === null || value === undefined || value === '') {
    return '-';
  }
  if (key === 'break_minutes') {
    return `${value} min`;
  }
  return String(value);
}

function drawGridLines(doc, y, rowHeight, contentWidth) {
  doc.strokeColor('#99F6E4').lineWidth(0.5);

  let x = PAGE_MARGIN;
  for (const column of TABLE_COLUMNS) {
    doc.moveTo(x, y).lineTo(x, y + rowHeight).stroke();
    x += column.width;
  }
  doc.moveTo(x, y).lineTo(x, y + rowHeight).stroke();

  doc.moveTo(PAGE_MARGIN, y).lineTo(PAGE_MARGIN + contentWidth, y).stroke();
  doc.moveTo(PAGE_MARGIN, y + rowHeight).lineTo(PAGE_MARGIN + contentWidth, y + rowHeight).stroke();
}

function drawTableHeader(doc, y, contentWidth) {
  doc.fillColor('#E6F4F1').rect(PAGE_MARGIN, y, contentWidth, HEADER_ROW_HEIGHT).fill();

  doc.font(FONT_BOLD).fontSize(8).fillColor('#0F172A');
  let x = PAGE_MARGIN;
  for (const column of TABLE_COLUMNS) {
    doc.text(column.label, x + 3, y + 5, { width: column.width - 6, lineBreak: false });
    x += column.width;
  }

  drawGridLines(doc, y, HEADER_ROW_HEIGHT, contentWidth);
  return y + HEADER_ROW_HEIGHT;
}

function rowHeightFor(doc, cells, contentWidth) {
  doc.font(FONT_BODY).fontSize(8);
  let tallest = 0;
  for (let index = 0; index < TABLE_COLUMNS.length; index += 1) {
    const height = doc.heightOfString(cells[index] || '-', {
      width: TABLE_COLUMNS[index].width - 6
    });
    if (height > tallest) tallest = height;
  }
  return Math.max(16, Math.min(tallest + 6, contentWidth));
}

function drawRow(doc, cells, y, rowHeight, contentWidth) {
  let x = PAGE_MARGIN;
  doc.font(FONT_BODY).fontSize(8).fillColor('#0F172A');
  for (let index = 0; index < TABLE_COLUMNS.length; index += 1) {
    const column = TABLE_COLUMNS[index];
    doc.text(cells[index] || '-', x + 3, y + 3, {
      width: column.width - 6,
      height: rowHeight - 6
    });
    x += column.width;
  }
  drawGridLines(doc, y, rowHeight, contentWidth);
}

function formatMetadata(detail) {
  return [
    ['Full Name', detail.student?.full_name],
    ['Student ID', detail.student?.student_id_number],
    ['Program', detail.student?.academic_program],
    ['Email', detail.student?.email],
    ['Host Company', detail.ojt_profile?.company_name],
    ['Required Hours', detail.ojt_profile?.required_hours],
    ['Week Rendered Hours', detail.total_hours],
    ['Generated Date', getDateInTimeZone(new Date(), APP_TIMEZONE)]
  ];
}

async function renderWeeklyReportPdf(detail) {
  const doc = new PDFDocument({
    size: 'A4',
    margin: PAGE_MARGIN,
    bufferPages: true,
    info: { Title: `InternLog Weekly Report ${detail.week_start}` }
  });

  const chunks = [];
  const completed = new Promise((resolve, reject) => {
    doc.on('data', (chunk) => chunks.push(chunk));
    doc.on('end', () => resolve(Buffer.concat(chunks)));
    doc.on('error', reject);
  });

  const contentWidth = doc.page.width - PAGE_MARGIN * 2;
  let y = PAGE_MARGIN;

  doc
    .font(FONT_BOLD)
    .fontSize(20)
    .fillColor('#0F172A')
    .text('InternLog Weekly OJT Report', PAGE_MARGIN, y, { width: contentWidth });
  y = doc.y + 4;

  doc
    .font(FONT_BODY)
    .fontSize(11)
    .fillColor('#334155')
    .text(
      `Week ${detail.week_number} - ${detail.week_start} to ${detail.week_end}`,
      PAGE_MARGIN,
      y,
      { width: contentWidth }
    );
  y = doc.y + 14;

  for (const [label, value] of formatMetadata(detail)) {
    if (y + 14 > BOTTOM_LIMIT) {
      doc.addPage();
      y = PAGE_MARGIN;
    }

    doc.font(FONT_BOLD).fontSize(9).fillColor('#0F172A').text(`${label}:`, PAGE_MARGIN, y, {
      width: 150
    });
    doc
      .font(FONT_BODY)
      .fontSize(9)
      .fillColor('#334155')
      .text(sanitizeText(value) || '-', PAGE_MARGIN + 155, y, {
        width: contentWidth - 155
      });
    y = doc.y + 3;
  }

  y += 8;

  if (y + HEADER_ROW_HEIGHT + 40 > BOTTOM_LIMIT) {
    doc.addPage();
    y = PAGE_MARGIN;
  }

  y = drawTableHeader(doc, y, contentWidth);

  if (!detail.daily_rows || detail.daily_rows.length === 0) {
    const emptyText = 'No completed time logs for this week.';
    const rowHeight = Math.max(
      16,
      doc.font(FONT_BODY).fontSize(8).heightOfString(emptyText, { width: contentWidth - 6 }) + 6
    );
    doc.fillColor('#334155').text(emptyText, PAGE_MARGIN + 3, y + 3, {
      width: contentWidth - 6,
      height: rowHeight - 6
    });
    drawGridLines(doc, y, rowHeight, contentWidth);
    y += rowHeight;
  } else {
    for (const row of detail.daily_rows) {
      const cells = TABLE_COLUMNS.map((column) =>
        sanitizeText(formatCell(row[column.key], column.key))
      );
      const rowHeight = rowHeightFor(doc, cells, contentWidth);

      if (y + rowHeight > BOTTOM_LIMIT) {
        doc.addPage();
        y = PAGE_MARGIN;
        y = drawTableHeader(doc, y, contentWidth);
      }

      drawRow(doc, cells, y, rowHeight, contentWidth);
      y += rowHeight;
    }
  }

  y += 8;
  if (y + 24 > BOTTOM_LIMIT) {
    doc.addPage();
    y = PAGE_MARGIN;
  }

  doc
    .font(FONT_BOLD)
    .fontSize(10)
    .fillColor('#0F172A')
    .text(`Total Rendered Hours: ${detail.total_hours}`, PAGE_MARGIN, y, {
      width: contentWidth
    });
  y = doc.y + 16;

  if (y + 30 > BOTTOM_LIMIT) {
    doc.addPage();
    y = PAGE_MARGIN;
  }

  doc
    .font(FONT_BOLD)
    .fontSize(12)
    .fillColor('#0F172A')
    .text('Journal Excerpts', PAGE_MARGIN, y, { width: contentWidth });
  y = doc.y + 8;

  const excerpts = detail.journal_excerpts || [];
  if (excerpts.length === 0) {
    doc
      .font(FONT_BODY)
      .fontSize(9)
      .fillColor('#334155')
      .text('No journal entries for this week.', PAGE_MARGIN, y, { width: contentWidth });
    y = doc.y + 10;
  } else {
    for (const entry of excerpts) {
      const excerptText = sanitizeText(entry.excerpt) || '-';
      const bodyHeight = doc
        .font(FONT_BODY)
        .fontSize(9)
        .heightOfString(excerptText, { width: contentWidth });

      if (y + bodyHeight + 24 > BOTTOM_LIMIT) {
        doc.addPage();
        y = PAGE_MARGIN;
      }

      doc.font(FONT_BOLD).fontSize(9).fillColor('#0F172A').text(entry.entry_date, PAGE_MARGIN, y, {
        width: contentWidth
      });
      y = doc.y + 2;
      doc
        .font(FONT_BODY)
        .fontSize(9)
        .fillColor('#334155')
        .text(excerptText, PAGE_MARGIN, y, { width: contentWidth });
      y = doc.y + 8;
    }
  }

  const summary = sanitizeText(detail.saved_report?.summary) || 'No saved summary.';
  if (y + 30 > BOTTOM_LIMIT) {
    doc.addPage();
    y = PAGE_MARGIN;
  }

  doc
    .font(FONT_BOLD)
    .fontSize(12)
    .fillColor('#0F172A')
    .text('Weekly Summary', PAGE_MARGIN, y, { width: contentWidth });
  y = doc.y + 8;

  doc.font(FONT_BODY).fontSize(10).fillColor('#334155').text(summary, PAGE_MARGIN, y, {
    width: contentWidth
  });

  const pageRange = doc.bufferedPageRange();
  for (let index = 0; index < pageRange.count; index += 1) {
    doc.switchToPage(pageRange.start + index);
    const previousBottomMargin = doc.page.margins.bottom;
    doc.page.margins.bottom = 0;
    doc
      .font(FONT_BODY)
      .fontSize(8)
      .fillColor('#64748B')
      .text(`Page ${index + 1} of ${pageRange.count}`, PAGE_MARGIN, doc.page.height - 32, {
        width: contentWidth,
        align: 'center',
        lineBreak: false
      });
    doc.page.margins.bottom = previousBottomMargin;
  }

  doc.end();
  return completed;
}

module.exports = { renderWeeklyReportPdf };
