package com.example.wallet.ledger.adapter.in.web;

import com.example.wallet.ledger.domain.model.TransactionItem;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.util.function.Consumer;

/** Writes {@link TransactionItem}s as RFC 4180 CSV, guarding text cells against spreadsheet formula injection. */
final class TransactionCsvWriter implements Consumer<TransactionItem> {

    static final String HEADER =
            "created_at,type,direction,amount,balance_after,counterparty_email,note,reference_id,entry_id";

    private final Writer writer;

    TransactionCsvWriter(Writer writer) {
        this.writer = writer;
    }

    void writeHeader() {
        writeLine(HEADER);
    }

    @Override
    public void accept(TransactionItem item) {
        writeLine(String.join(
                ",",
                item.createdAt().toString(),
                item.entryType(),
                item.direction(),
                item.amount().toPlainString(),
                item.balanceAfter().toPlainString(),
                text(item.counterpartyEmail()),
                text(item.note()),
                item.referenceId().toString(),
                item.id().toString()));
    }

    /** Quotes when needed and neutralizes cells that a spreadsheet would evaluate as a formula. */
    static String text(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        String safe = value;
        char first = safe.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
            safe = "'" + safe;
        }
        if (safe.indexOf(',') >= 0 || safe.indexOf('"') >= 0 || safe.indexOf('\n') >= 0 || safe.indexOf('\r') >= 0) {
            safe = '"' + safe.replace("\"", "\"\"") + '"';
        }
        return safe;
    }

    private void writeLine(String line) {
        try {
            writer.write(line);
            writer.write("\r\n");
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}
