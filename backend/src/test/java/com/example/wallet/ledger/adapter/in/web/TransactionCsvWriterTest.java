package com.example.wallet.ledger.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.wallet.ledger.domain.model.TransactionItem;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TransactionCsvWriterTest {

    @Test
    void textShouldQuoteSeparatorsAndEscapeQuotes() {
        assertThat(TransactionCsvWriter.text("plain")).isEqualTo("plain");
        assertThat(TransactionCsvWriter.text("a,b")).isEqualTo("\"a,b\"");
        assertThat(TransactionCsvWriter.text("say \"hi\"")).isEqualTo("\"say \"\"hi\"\"\"");
        assertThat(TransactionCsvWriter.text("line1\nline2")).isEqualTo("\"line1\nline2\"");
        assertThat(TransactionCsvWriter.text(null)).isEmpty();
    }

    @Test
    void textShouldNeutralizeFormulaPrefixes() {
        assertThat(TransactionCsvWriter.text("=1+1")).isEqualTo("'=1+1");
        assertThat(TransactionCsvWriter.text("+66")).isEqualTo("'+66");
        assertThat(TransactionCsvWriter.text("-2")).isEqualTo("'-2");
        assertThat(TransactionCsvWriter.text("@SUM(A1)")).isEqualTo("'@SUM(A1)");
    }

    @Test
    void acceptShouldWriteOneCrlfTerminatedRow() {
        StringWriter out = new StringWriter();
        UUID id = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID ref = UUID.fromString("00000000-0000-0000-0000-000000000002");

        new TransactionCsvWriter(out)
                .accept(new TransactionItem(
                        id,
                        "TOPUP",
                        "CREDIT",
                        new BigDecimal("1000.00"),
                        new BigDecimal("1000.00"),
                        null,
                        ref,
                        null,
                        Instant.parse("2026-12-18T01:02:03Z")));

        assertThat(out.toString())
                .isEqualTo("2026-12-18T01:02:03Z,TOPUP,CREDIT,1000.00,1000.00,,," + ref + "," + id + "\r\n");
    }
}
