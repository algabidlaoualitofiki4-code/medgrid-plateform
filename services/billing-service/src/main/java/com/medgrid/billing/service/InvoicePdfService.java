package com.medgrid.billing.service;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.medgrid.billing.domain.Invoice;
import com.medgrid.billing.domain.InvoiceLine;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import org.springframework.stereotype.Service;

@Service
public class InvoicePdfService {

    private static final Font TITLE = new Font(Font.HELVETICA, 18, Font.BOLD);
    private static final Font BOLD = new Font(Font.HELVETICA, 10, Font.BOLD);
    private static final Font NORMAL = new Font(Font.HELVETICA, 10, Font.NORMAL);

    public byte[] render(Invoice invoice) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 40, 40, 50, 50);
            PdfWriter.getInstance(doc, out);
            doc.open();

            doc.add(new Paragraph("MedGrid - Facture " + invoice.getInvoiceNumber(), TITLE));
            doc.add(new Paragraph(" "));
            doc.add(new Paragraph("Statut : " + invoice.getStatus(), NORMAL));
            doc.add(new Paragraph("Patient : " + invoice.getPatientId(), NORMAL));
            if (invoice.getInsuredNumber() != null) {
                doc.add(new Paragraph("N° assuré : " + invoice.getInsuredNumber(), NORMAL));
            }
            doc.add(new Paragraph("Admission : " + invoice.getAdmissionId(), NORMAL));
            doc.add(new Paragraph("Créée le : " + invoice.getCreatedAt(), NORMAL));
            if (invoice.getIssuedAt() != null) {
                doc.add(new Paragraph("Émise le : " + invoice.getIssuedAt(), NORMAL));
            }
            doc.add(new Paragraph(" "));

            PdfPTable table = new PdfPTable(new float[] {5, 1.5f, 2.5f, 2.5f});
            table.setWidthPercentage(100);
            header(table, "Acte");
            header(table, "Qté");
            header(table, "Prix unitaire");
            header(table, "Total");
            for (InvoiceLine line : invoice.getLines()) {
                cell(table, line.actCode() + " - " + line.label(), Element.ALIGN_LEFT, NORMAL);
                cell(table, String.valueOf(line.quantity()), Element.ALIGN_RIGHT, NORMAL);
                cell(table, money(line.unitPrice()), Element.ALIGN_RIGHT, NORMAL);
                cell(table, money(line.total()), Element.ALIGN_RIGHT, NORMAL);
            }
            doc.add(table);
            doc.add(new Paragraph(" "));

            PdfPTable totals = new PdfPTable(new float[] {7, 3});
            totals.setWidthPercentage(60);
            totals.setHorizontalAlignment(Element.ALIGN_RIGHT);
            totalRow(totals, "Total", invoice.getTotalAmount(), true);
            totalRow(totals, "Part mutuelle", invoice.getInsuranceShare(), false);
            totalRow(totals, "Reste à charge", invoice.getPatientShare(), false);
            totalRow(totals, "Déjà payé", invoice.getPaidAmount(), false);
            totalRow(totals, "Solde restant", invoice.balanceDue(), true);
            doc.add(totals);

            doc.close();
            return out.toByteArray();
        } catch (DocumentException | IOException e) {
            throw new IllegalStateException("PDF generation failed", e);
        }
    }

    private static void header(PdfPTable table, String text) {
        PdfPCell cell = new PdfPCell(new Phrase(text, BOLD));
        cell.setBackgroundColor(java.awt.Color.LIGHT_GRAY);
        cell.setPadding(5);
        table.addCell(cell);
    }

    private static void cell(PdfPTable table, String text, int align, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setHorizontalAlignment(align);
        cell.setPadding(5);
        table.addCell(cell);
    }

    private static void totalRow(PdfPTable table, String label, BigDecimal value, boolean bold) {
        Font font = bold ? BOLD : NORMAL;
        cell(table, label, Element.ALIGN_LEFT, font);
        cell(table, money(value), Element.ALIGN_RIGHT, font);
    }

    private static String money(BigDecimal value) {
        return value.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
    }
}