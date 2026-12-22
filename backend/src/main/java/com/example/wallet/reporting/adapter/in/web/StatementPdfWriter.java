package com.example.wallet.reporting.adapter.in.web;

import com.example.wallet.ledger.domain.model.TransactionItem;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Dependency-free PDF 1.4 monthly account statement generator (multi-page, Helvetica/Courier).
 */
public final class StatementPdfWriter {

    private static final ZoneId BANGKOK = ZoneId.of("Asia/Bangkok");
    private static final DateTimeFormatter TS_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(BANGKOK);
    private static final int ROWS_PER_PAGE = 38;

    private StatementPdfWriter() {}

    public static byte[] generate(String accountEmail, YearMonth month, List<TransactionItem> items) {
        BigDecimal totalCredit = BigDecimal.ZERO;
        BigDecimal totalDebit = BigDecimal.ZERO;
        for (TransactionItem item : items) {
            if ("CREDIT".equals(item.direction())) {
                totalCredit = totalCredit.add(item.amount());
            } else {
                totalDebit = totalDebit.add(item.amount());
            }
        }
        BigDecimal closingBalance =
                items.isEmpty() ? BigDecimal.ZERO : items.get(0).balanceAfter();

        List<String> lines = new ArrayList<>();
        lines.add("DIGITAL WALLET - MONTHLY ACCOUNT STATEMENT");
        lines.add("=========================================================================");
        lines.add("Account   : " + sanitizeAscii(accountEmail));
        lines.add("Period    : " + month + " (Asia/Bangkok)");
        lines.add("Entries   : " + items.size());
        lines.add("Total In  : +" + totalCredit.toPlainString() + " THB");
        lines.add("Total Out : -" + totalDebit.toPlainString() + " THB");
        lines.add("Closing   : " + closingBalance.toPlainString() + " THB");
        lines.add("-------------------------------------------------------------------------");
        lines.add(String.format("%-17s %-13s %-22s %12s %12s", "DATE", "TYPE", "COUNTERPARTY", "AMOUNT", "BALANCE"));
        lines.add("-------------------------------------------------------------------------");
        if (items.isEmpty()) {
            lines.add("No transactions recorded in this period.");
        } else {
            for (TransactionItem item : items) {
                String ts = TS_FMT.format(item.createdAt());
                String type = truncate(item.entryType(), 13);
                String cp = truncate(
                        sanitizeAscii(item.counterpartyEmail() != null ? item.counterpartyEmail() : "Wallet Top Up"),
                        22);
                String sign = "CREDIT".equals(item.direction()) ? "+" : "-";
                String amt = sign + item.amount().toPlainString();
                String bal = item.balanceAfter().toPlainString();
                lines.add(String.format("%-17s %-13s %-22s %12s %12s", ts, type, cp, amt, bal));
            }
        }

        List<List<String>> pages = new ArrayList<>();
        for (int i = 0; i < lines.size(); i += ROWS_PER_PAGE) {
            pages.add(lines.subList(i, Math.min(lines.size(), i + ROWS_PER_PAGE)));
        }
        return buildPdf(pages);
    }

    private static byte[] buildPdf(List<List<String>> pages) {
        // Object layout: 1=Catalog, 2=Pages, 3=Courier Font, then per page: (PageObj, StreamObj)
        int pageCount = pages.size();
        int totalObjects = 3 + (pageCount * 2);
        List<byte[]> objects = new ArrayList<>(totalObjects);

        objects.add("<< /Type /Catalog /Pages 2 0 R >>".getBytes(StandardCharsets.US_ASCII));

        StringBuilder kids = new StringBuilder("[ ");
        for (int p = 0; p < pageCount; p++) {
            int pageObjNum = 4 + (p * 2);
            kids.append(pageObjNum).append(" 0 R ");
        }
        kids.append("]");
        objects.add(
                ("<< /Type /Pages /Kids " + kids + " /Count " + pageCount + " >>").getBytes(StandardCharsets.US_ASCII));

        objects.add("<< /Type /Font /Subtype /Type1 /BaseFont /Courier >>".getBytes(StandardCharsets.US_ASCII));

        for (int p = 0; p < pageCount; p++) {
            int streamObjNum = 5 + (p * 2);
            String pageDict = "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] "
                    + "/Resources << /Font << /F1 3 0 R >> >> /Contents " + streamObjNum + " 0 R >>";
            objects.add(pageDict.getBytes(StandardCharsets.US_ASCII));

            StringBuilder stream = new StringBuilder("BT\n/F1 9 Tf\n36 756 Td\n16 TL\n");
            for (String line : pages.get(p)) {
                stream.append("(").append(escapePdfText(line)).append(") Tj\nT*\n");
            }
            stream.append("ET\n");
            byte[] streamBytes = stream.toString().getBytes(StandardCharsets.US_ASCII);
            String streamObj = "<< /Length " + streamBytes.length + " >>\nstream\n" + stream + "endstream";
            objects.add(streamObj.getBytes(StandardCharsets.US_ASCII));
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        writeAscii(out, "%PDF-1.4\n");
        List<Integer> offsets = new ArrayList<>(totalObjects + 1);
        offsets.add(0);
        for (int i = 0; i < objects.size(); i++) {
            offsets.add(out.size());
            writeAscii(out, (i + 1) + " 0 obj\n");
            out.writeBytes(objects.get(i));
            writeAscii(out, "\nendobj\n");
        }
        int xrefOffset = out.size();
        writeAscii(out, "xref\n0 " + (totalObjects + 1) + "\n");
        writeAscii(out, "0000000000 65535 f \n");
        for (int i = 1; i <= totalObjects; i++) {
            writeAscii(out, String.format("%010d 00000 n \n", offsets.get(i)));
        }
        writeAscii(out, "trailer\n<< /Size " + (totalObjects + 1) + " /Root 1 0 R >>\n");
        writeAscii(out, "startxref\n" + xrefOffset + "\n%%EOF\n");
        return out.toByteArray();
    }

    private static void writeAscii(ByteArrayOutputStream out, String text) {
        out.writeBytes(text.getBytes(StandardCharsets.US_ASCII));
    }

    private static String escapePdfText(String s) {
        return s.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)");
    }

    private static String sanitizeAscii(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            sb.append((c >= 32 && c <= 126) ? c : '?');
        }
        return sb.toString();
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + ".";
    }
}
