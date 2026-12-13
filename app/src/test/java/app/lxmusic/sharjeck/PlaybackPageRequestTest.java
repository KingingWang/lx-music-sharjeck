package app.lxmusic.sharjeck;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PlaybackPageRequestTest {
    @Test
    public void requestIsOneShot() {
        PlaybackPageRequest request = new PlaybackPageRequest(1_000L);

        request.requestAt(0L);
        assertTrue(request.isPendingAt(1L));
        request.complete();

        assertFalse(request.isPendingAt(2L));
    }

    @Test
    public void requestExpires() {
        PlaybackPageRequest request = new PlaybackPageRequest(1_000L);

        request.requestAt(0L);

        assertFalse(request.isPendingAt(1_000L));
        assertFalse(request.isPendingAt(999L));
    }

    @Test
    public void newRequestReplacesExpiredRequest() {
        PlaybackPageRequest request = new PlaybackPageRequest(1_000L);

        request.requestAt(0L);
        request.complete();
        request.requestAt(0L);

        assertTrue(request.isPendingAt(999L));
        assertFalse(request.isPendingAt(1_000L));
    }
}
