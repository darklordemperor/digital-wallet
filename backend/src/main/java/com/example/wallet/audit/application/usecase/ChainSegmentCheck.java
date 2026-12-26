package com.example.wallet.audit.application.usecase;

import com.example.wallet.audit.application.port.out.AuditChainHasher;
import com.example.wallet.audit.domain.model.AuditChainRow;
import com.example.wallet.audit.domain.model.ChainRange;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/** Checks rows in chain order and notes their positions. Used before a file is written and when it is read. */
class ChainSegmentCheck {

    private final AuditChainHasher hasher;
    private final List<ChainRange> finished = new ArrayList<>();
    private long rows;
    private Long first;
    private AuditChainRow last;

    ChainSegmentCheck(AuditChainHasher hasher) {
        this.hasher = hasher;
    }

    /** Returns false if the row was changed or does not follow the one before it. */
    boolean accept(AuditChainRow row) {
        if (last != null && row.chainSeq() <= last.chainSeq()) {
            return false;
        }
        boolean follows = last != null && row.chainSeq() == last.chainSeq() + 1;
        if (follows && !MessageDigest.isEqual(last.rowHash(), row.prevHash())) {
            return false;
        }
        if (!MessageDigest.isEqual(hasher.hash(row.prevHash(), row.canonical(row.chainSeq())), row.rowHash())) {
            return false;
        }
        if (!follows) {
            finishRange();
            first = row.chainSeq();
        }
        last = row;
        rows++;
        return true;
    }

    long rows() {
        return rows;
    }

    List<ChainRange> ranges() {
        finishRange();
        last = null;
        return List.copyOf(finished);
    }

    private void finishRange() {
        if (last != null) {
            finished.add(new ChainRange(first, last.chainSeq(), HexFormat.of().formatHex(last.rowHash())));
        }
    }
}
