package app.lxmusic.sharjeck;

import android.os.SystemClock;

/** Holds a short-lived request so ordinary LX Music navigation is never intercepted. */
final class PlaybackPageRequest {
    static final long DEFAULT_TIMEOUT_MS = 15_000L;

    private final long timeoutMs;
    private long expiresAt;

    PlaybackPageRequest() {
        this(DEFAULT_TIMEOUT_MS);
    }

    PlaybackPageRequest(long timeoutMs) {
        if (timeoutMs <= 0L) {
            throw new IllegalArgumentException("Timeout must be positive");
        }
        this.timeoutMs = timeoutMs;
    }

    synchronized void request() {
        requestAt(SystemClock.elapsedRealtime());
    }

    synchronized void requestAt(long nowMs) {
        expiresAt = nowMs + timeoutMs;
    }

    synchronized boolean isPending() {
        return isPendingAt(SystemClock.elapsedRealtime());
    }

    synchronized boolean isPendingAt(long nowMs) {
        if (expiresAt == 0L) {
            return false;
        }
        if (nowMs >= expiresAt) {
            expiresAt = 0L;
            return false;
        }
        return true;
    }

    synchronized void complete() {
        expiresAt = 0L;
    }
}
