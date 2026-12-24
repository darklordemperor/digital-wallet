package com.example.wallet.config;

import com.example.wallet.shared.adapter.out.crypto.AesGcm;
import com.example.wallet.shared.application.port.out.PersonalDataCipher;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;
import java.util.function.UnaryOperator;
import org.flywaydb.core.api.MigrationVersion;
import org.flywaydb.core.api.migration.Context;
import org.flywaydb.core.api.migration.JavaMigration;
import org.springframework.stereotype.Component;

/**
 * V19: encrypts the phone and account numbers that earlier versions stored as plain text. It is Java and not SQL
 * because the key is in the application, never in the database. One transaction: either every row is encrypted or none.
 *
 * <p>Do not change it after it has run anywhere; add a new migration instead.
 */
@Component
public class EncryptRecipientNumbersMigration implements JavaMigration {

    private static final int BATCH_SIZE = 1000;

    private final PersonalDataCipher cipher;

    public EncryptRecipientNumbersMigration(PersonalDataCipher cipher) {
        this.cipher = cipher;
    }

    /** The format of that time, without a key id: V19 only allows that one, and V24 allows both. */
    private String encrypt(String value) {
        String sealed = cipher.encrypt(value);
        return AesGcm.LEGACY_PREFIX + sealed.substring(sealed.lastIndexOf(':') + 1);
    }

    @Override
    public MigrationVersion getVersion() {
        return MigrationVersion.fromVersion("19");
    }

    @Override
    public String getDescription() {
        return "encrypt recipient numbers";
    }

    @Override
    public Integer getChecksum() {
        return null;
    }

    @Override
    public boolean canExecuteInTransaction() {
        return true;
    }

    @Override
    public void migrate(Context context) throws SQLException {
        Connection connection = context.getConnection();
        try (Statement ddl = connection.createStatement()) {
            // The pool's 30 s limit is meant for requests; building the constraints on a large table can take longer.
            ddl.execute("SET LOCAL statement_timeout = '15min'");
            // Encrypted text is longer than the number, and the same number never looks the same twice. The unique
            // constraints therefore move to a keyed hash of the number.
            ddl.execute("""
                    ALTER TABLE payment_aliases
                        DROP CONSTRAINT payment_aliases_unique,
                        DROP CONSTRAINT payment_aliases_value_digits_check,
                        ALTER COLUMN alias_value TYPE TEXT,
                        ADD COLUMN alias_value_index CHAR(64);
                    ALTER TABLE saved_recipients
                        DROP CONSTRAINT saved_recipients_unique,
                        ALTER COLUMN recipient_value TYPE TEXT,
                        ADD COLUMN recipient_value_index CHAR(64);
                    ALTER TABLE favorite_transfers ALTER COLUMN recipient_value TYPE TEXT;
                    ALTER TABLE scheduled_transfers ALTER COLUMN recipient_value TYPE TEXT;
                    ALTER TABLE transfers ALTER COLUMN recipient_value TYPE TEXT;
                    """);
        }

        rewrite(connection, "payment_aliases", "alias_value", "alias_value_index", cipher::index);
        rewrite(connection, "saved_recipients", "recipient_value", "recipient_value_index", cipher::index);
        rewrite(connection, "payment_aliases", "alias_value", "alias_value", this::encrypt);
        rewrite(connection, "saved_recipients", "recipient_value", "recipient_value", this::encrypt);
        rewrite(connection, "favorite_transfers", "recipient_value", "recipient_value", this::encrypt);
        rewrite(connection, "scheduled_transfers", "recipient_value", "recipient_value", this::encrypt);
        rewrite(connection, "transfers", "recipient_value", "recipient_value", this::encrypt);
        // These hashes cover the recipient's number next to an amount and a note that are readable in the same row, so
        // trying every phone number would reveal it. Hashing them again with the key keeps old requests replayable.
        rewrite(connection, "transfers", "request_hash", "request_hash", cipher::index);
        rewrite(connection, "transfer_otp_challenges", "fingerprint", "fingerprint", cipher::index);

        try (Statement ddl = connection.createStatement()) {
            ddl.execute("""
                    ALTER TABLE payment_aliases
                        ALTER COLUMN alias_value_index SET NOT NULL,
                        ADD CONSTRAINT payment_aliases_encrypted_check CHECK (alias_value LIKE 'v1:%'),
                        ADD CONSTRAINT payment_aliases_unique
                            UNIQUE NULLS NOT DISTINCT (alias_type, bank_code, alias_value_index);
                    ALTER TABLE saved_recipients
                        ALTER COLUMN recipient_value_index SET NOT NULL,
                        ADD CONSTRAINT saved_recipients_encrypted_check CHECK (recipient_value LIKE 'v1:%'),
                        ADD CONSTRAINT saved_recipients_unique UNIQUE NULLS NOT DISTINCT
                            (owner_user_id, recipient_type, bank_code, recipient_value_index);
                    ALTER TABLE favorite_transfers
                        ADD CONSTRAINT favorite_transfers_encrypted_check CHECK (recipient_value LIKE 'v1:%');
                    ALTER TABLE scheduled_transfers
                        ADD CONSTRAINT scheduled_transfers_encrypted_check CHECK (recipient_value LIKE 'v1:%');
                    ALTER TABLE transfers
                        ADD CONSTRAINT transfers_encrypted_check CHECK (recipient_value LIKE 'v1:%');
                    """);
        }
    }

    /** Table and column names are constants of this class, never input. */
    @SuppressWarnings("java:S2077")
    private static void rewrite(
            Connection connection, String table, String source, String target, UnaryOperator<String> change)
            throws SQLException {
        String select = "SELECT id, " + source + " FROM " + table + " WHERE " + source + " IS NOT NULL";
        String update = "UPDATE " + table + " SET " + target + " = ? WHERE id = ?";
        try (Statement read = connection.createStatement();
                PreparedStatement write = connection.prepareStatement(update)) {
            // Reads in pages instead of loading the whole table. The cursor does not see this loop's own updates.
            read.setFetchSize(BATCH_SIZE);
            try (ResultSet rows = read.executeQuery(select)) {
                int pending = 0;
                while (rows.next()) {
                    write.setString(1, change.apply(rows.getString(2)));
                    write.setObject(2, rows.getObject(1, UUID.class));
                    write.addBatch();
                    if (++pending % BATCH_SIZE == 0) {
                        write.executeBatch();
                    }
                }
                write.executeBatch();
            }
        }
    }
}
