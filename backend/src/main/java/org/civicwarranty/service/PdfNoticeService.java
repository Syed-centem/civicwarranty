package org.civicwarranty.service;

import org.civicwarranty.controller.ApiException;
import org.civicwarranty.domain.Asset;
import org.civicwarranty.domain.DefectTicket;
import org.civicwarranty.domain.WorkspaceScope;
import org.civicwarranty.repository.AssetRepository;
import org.civicwarranty.repository.DefectTicketRepository;
import org.openpdf.text.*;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfWriter;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;

@Service
public class PdfNoticeService {

    private final DefectTicketRepository ticketRepository;
    private final AssetRepository assetRepository;
    private final GeometryUtils geometryUtils;

    public PdfNoticeService(DefectTicketRepository ticketRepository,
                            AssetRepository assetRepository,
                            GeometryUtils geometryUtils) {
        this.ticketRepository = ticketRepository;
        this.assetRepository = assetRepository;
        this.geometryUtils = geometryUtils;
    }

    public byte[] generateDefectNoticePdf(WorkspaceScope scope, String sessionId, Long ticketId) {
        DefectTicket ticket = ticketRepository.findByIdInScope(ticketId, scope, sessionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Defect ticket not found: " + ticketId));
        Asset asset = assetRepository.findByIdInScope(ticket.getAssetId(), scope, sessionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Asset not found for ticket"));

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 42, 42, 46, 46);
            PdfWriter.getInstance(doc, baos);
            doc.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, new Color(15, 23, 42));
            Font subFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, new Color(180, 83, 9));
            Font labelFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, new Color(51, 65, 85));
            Font valueFont = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.BLACK);

            if (scope == WorkspaceScope.SANDBOX) {
                Paragraph banner = new Paragraph("INTERACTIVE SANDBOX NOTICE — NOT A PRODUCTION RECORD", subFont);
                banner.setSpacingAfter(8f);
                doc.add(banner);
            }

            Paragraph header = new Paragraph("FORMAL DEFECTS LIABILITY PERIOD (DLP) RECTIFICATION NOTICE", titleFont);
            header.setSpacingAfter(12f);
            doc.add(header);

            PdfPTable table = new PdfPTable(2);
            table.setWidthPercentage(100);
            table.setWidths(new float[]{34f, 66f});

            addRow(table, "Notice / Ticket Code", ticket.getTicketCode(), labelFont, valueFont);
            addRow(table, "Asset Code & Name", asset.getAssetCode() + " — " + asset.getName(), labelFont, valueFont);
            addRow(table, "Contract Rule Template", asset.getContractTemplateCode(), labelFont, valueFont);
            addRow(table, "Contractor Entity", asset.getContractorName() + " (" + asset.getContractorRegNo() + ")", labelFont, valueFont);
            addRow(table, "Current Lifecycle State", ticket.getState().name(), labelFont, valueFont);
            addRow(table, "Liability Attribution", ticket.getAttribution().name(), labelFont, valueFont);
            addRow(table, "Citizen Confirmations", String.valueOf(ticket.getConfirmationCount()), labelFont, valueFont);
            addRow(table, "Defect Coordinates (WGS84)",
                    String.format("%.6f, %.6f",
                            geometryUtils.extractLat(ticket.getLocation()),
                            geometryUtils.extractLng(ticket.getLocation())),
                    labelFont, valueFont);
            addRow(table, "Notice Window", ticket.getNoticeWindowDays() + " days", labelFont, valueFont);
            addRow(table, "Notice Issued At", String.valueOf(ticket.getNoticeIssuedAt()), labelFont, valueFont);
            addRow(table, "Rectification Due At", String.valueOf(ticket.getNoticeDueAt()), labelFont, valueFont);
            addRow(table, "Locked Retention Held", "INR " + asset.getLockedRetentionInr(), labelFont, valueFont);

            doc.add(table);

            Paragraph descTitle = new Paragraph("\nDefect Particulars & Statutory Directive", labelFont);
            descTitle.setSpacingBefore(12f);
            descTitle.setSpacingAfter(4f);
            doc.add(descTitle);

            Paragraph descBody = new Paragraph(
                    ticket.getTitle() + "\n" + ticket.getDescription()
                            + "\n\nPursuant to the governing " + asset.getContractTemplateCode()
                            + " Defects Liability clause, the contractor is hereby directed to execute permanent rectification "
                            + "within the stipulated notice window and submit geo-tagged photographic proof within 100 meters of "
                            + "the recorded defect coordinates. Failure to comply shall trigger ESCALATED_PENALTY and third-party "
                            + "rectification recovery from locked retention / performance bank guarantee.",
                    valueFont);
            doc.add(descBody);
            doc.close();
            return baos.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to generate OpenPDF defect notice", e);
        }
    }

    private void addRow(PdfPTable table, String label, String value, Font labelFont, Font valueFont) {
        PdfPCell c1 = new PdfPCell(new Phrase(label, labelFont));
        c1.setBackgroundColor(new Color(241, 245, 249));
        c1.setPadding(6f);
        PdfPCell c2 = new PdfPCell(new Phrase(value != null ? value : "-", valueFont));
        c2.setPadding(6f);
        table.addCell(c1);
        table.addCell(c2);
    }
}
