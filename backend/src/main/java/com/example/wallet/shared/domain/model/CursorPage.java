package com.example.wallet.shared.domain.model;

import java.util.List;

/** One keyset page; {@code nextCursor} is {@code null} on the last page. */
public record CursorPage<T>(List<T> items, String nextCursor) {

    public boolean hasMore() {
        return nextCursor != null;
    }
}
