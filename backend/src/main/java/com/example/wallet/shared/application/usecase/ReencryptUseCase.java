package com.example.wallet.shared.application.usecase;

import com.example.wallet.shared.application.port.out.EncryptedColumnRepository;
import com.example.wallet.shared.application.port.out.EncryptedColumns;
import com.example.wallet.shared.application.port.out.EncryptedColumns.EncryptedColumn;
import com.example.wallet.shared.application.port.out.KeyRotation;
import com.example.wallet.shared.application.port.out.WalletMetrics;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Moves stored values to the current encryption key while another key is configured, in small transactions beside the
 * normal traffic. The old key can be removed when nothing uses it any more; the log and the metric
 * {@code wallet.encryption.old.values} say when.
 */
@Service
public class ReencryptUseCase {

    private static final Logger log = LoggerFactory.getLogger(ReencryptUseCase.class);
    private static final int BATCH_SIZE = 500;
    private static final UUID FIRST = new UUID(0, 0);

    private final List<EncryptedColumns> modules;
    private final EncryptedColumnRepository repository;
    private final WalletMetrics walletMetrics;

    public ReencryptUseCase(
            List<EncryptedColumns> modules, EncryptedColumnRepository repository, WalletMetrics walletMetrics) {
        this.modules = modules;
        this.repository = repository;
        this.walletMetrics = walletMetrics;
    }

    /** One pass over every column whose cipher has a second key. Returns how many values still use an old key. */
    public long run() {
        long old = 0;
        for (EncryptedColumns module : modules) {
            if (module.cipher().hasOtherKeys()) {
                for (EncryptedColumn column : module.columns()) {
                    old += reencrypt(column, module.cipher());
                }
            }
        }
        return old;
    }

    private long reencrypt(EncryptedColumn column, KeyRotation cipher) {
        String name = column.table() + "." + column.column();
        long before = repository.countOld(column, cipher);
        if (before > 0) {
            Optional<UUID> last = Optional.of(FIRST);
            while (last.isPresent()) {
                last = repository.reencryptAfter(last.get(), column, cipher, BATCH_SIZE);
            }
        }
        long after = before == 0 ? 0 : repository.countOld(column, cipher);
        walletMetrics.oldEncryptedValues(name, after);
        if (before > 0) {
            log.info("Encrypted {} values of {} with the current key, {} left", before - after, name, after);
        }
        return after;
    }
}
