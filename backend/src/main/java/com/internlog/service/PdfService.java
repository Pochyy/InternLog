package com.internlog.service;

import com.internlog.common.TextUtils;
import com.internlog.dto.Dtos;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.PdfStamper;
import com.lowagie.text.pdf.PdfWriter;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import org.springframework.stereotype.Service;

@Service
public class PdfService {
    private static final Font BODY = new Font(Font.HELVETICA, 9);
    private static final Font BODY_SMALL = new Font(Font.HELVETICA, 8);
    private static final Font BOLD = new Font(Font.HELVETICA, 9, Font.BOLD);
    private static final Color HEADER = new Color(230, 244, 241);
    private static final Color GRID = new Color(153, 246, 228);

    public byte[] render(Dtos.WeeklyDetailDto detail) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Document document = new Document(PageSize.A4, 50, 50, 50, 50);
            PdfWriter.getInstance(document, out);
            document.open();

            document.add(new Paragraph("InternLog Weekly OJT Report",
                    new Font(Font.HELVETICA, 20, Font.BOLD)));
            document.add(new Paragraph("Week " + detail.weekNumber() + " - "
                    + detail.weekStart() + " to " + detail.weekEnd(),
                    new Font(Font.HELVETICA, 11)));
            document.add(new Paragraph(" "));

            PdfPTable meta = new PdfPTable(new float[]{1.5f, 4.5f});
            meta.setWidthPercentage(100);
            addMeta(meta, "Full Name", detail.student() == null ? "" : detail.student().fullName());
            addMeta(meta, "Student ID", detail.student() == null ? "" : detail.student().studentIdNumber());
            addMeta(meta, "Program", detail.student() == null ? "" : detail.student().academicProgram());
            addMeta(meta, "Email", detail.student() == null ? "" : detail.student().email());
            addMeta(meta, "Host Company", detail.ojtProfile() == null ? "" : detail.ojtProfile().companyName());
            addMeta(meta, "Required Hours", detail.ojtProfile() == null ? "" : String.valueOf(detail.ojtProfile().requiredHours()));
            addMeta(meta, "Week Rendered Hours", String.valueOf(detail.totalHours()));
            addMeta(meta, "Generated Date", java.time.LocalDate.now().toString());
            document.add(meta);
            document.add(new Paragraph(" "));

            PdfPTable table = new PdfPTable(new float[]{1.2f, 1.2f, 0.9f, 0.9f, 0.8f, 0.8f, 3.5f});
            table.setWidthPercentage(100);
            table.setHeaderRows(1);
            for (String label : new String[]{"Date", "Day", "Time In", "Time Out", "Break", "Hours", "Journal Notes"}) {
                PdfPCell cell = new PdfPCell(new Phrase(label, BOLD));
                cell.setBackgroundColor(HEADER);
                cell.setBorderColor(GRID);
                cell.setPadding(3);
                table.addCell(cell);
            }
            if (detail.dailyRows() == null || detail.dailyRows().isEmpty()) {
                PdfPCell cell = new PdfPCell(new Phrase("No completed time logs for this week.", BODY_SMALL));
                cell.setColspan(7);
                cell.setBorderColor(GRID);
                table.addCell(cell);
            } else {
                for (Dtos.DailyRowDto row : detail.dailyRows()) {
                    addCell(table, row.date());
                    addCell(table, row.day());
                    addCell(table, row.timeIn());
                    addCell(table, row.timeOut());
                    addCell(table, row.breakMinutes() == null ? "" : row.breakMinutes() + " min");
                    addCell(table, row.hours() == null ? "" : String.valueOf(row.hours()));
                    addCell(table, row.journalExcerpt());
                }
            }
            document.add(table);
            document.add(new Paragraph("Total Rendered Hours: " + detail.totalHours(), BOLD));
            document.add(new Paragraph(" "));

            document.add(new Paragraph("Journal Excerpts", new Font(Font.HELVETICA, 12, Font.BOLD)));
            if (detail.journalExcerpts() == null || detail.journalExcerpts().isEmpty()) {
                document.add(new Paragraph("No journal entries for this week.", BODY));
            } else {
                for (Dtos.JournalExcerptDto entry : detail.journalExcerpts()) {
                    document.add(new Paragraph(TextUtils.pdfSafe(entry.entryDate()), BOLD));
                    document.add(new Paragraph(TextUtils.pdfSafe(entry.excerpt()), BODY));
                    document.add(new Paragraph(" "));
                }
            }

            document.add(new Paragraph("Weekly Summary", new Font(Font.HELVETICA, 12, Font.BOLD)));
            document.add(new Paragraph(TextUtils.pdfSafe(
                    detail.savedReport() == null ? "No saved summary." : detail.savedReport().summary()),
                    new Font(Font.HELVETICA, 10)));
            document.close();

            byte[] content = out.toByteArray();
            return addFooters(content);
        } catch (Exception error) {
            throw new IllegalStateException("Unable to render weekly report PDF", error);
        }
    }

    private byte[] addFooters(byte[] content) throws Exception {
        PdfReader reader = new PdfReader(content);
        ByteArrayOutputStream stamped = new ByteArrayOutputStream();
        PdfStamper stamper = new PdfStamper(reader, stamped);
        BaseFont font = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.WINANSI, BaseFont.EMBEDDED);
        int pages = reader.getNumberOfPages();
        for (int page = 1; page <= pages; page++) {
            PdfContentByte canvas = stamper.getOverContent(page);
            canvas.beginText();
            canvas.setFontAndSize(font, 8);
            canvas.showTextAligned(Element.ALIGN_CENTER,
                    "Page " + page + " of " + pages,
                    reader.getPageSize(page).getWidth() / 2, 30, 0);
            canvas.endText();
        }
        stamper.close();
        reader.close();
        return stamped.toByteArray();
    }

    private void addMeta(PdfPTable table, String label, String value) {
        PdfPCell key = new PdfPCell(new Phrase(label + ":", BOLD));
        key.setBorder(0);
        key.setPadding(2);
        PdfPCell val = new PdfPCell(new Phrase(TextUtils.pdfSafe(value), BODY));
        val.setBorder(0);
        val.setPadding(2);
        table.addCell(key);
        table.addCell(val);
    }

    private void addCell(PdfPTable table, String value) {
        PdfPCell cell = new PdfPCell(new Phrase(TextUtils.pdfSafe(value), BODY_SMALL));
        cell.setBorderColor(GRID);
        cell.setPadding(3);
        table.addCell(cell);
    }
}
