package app.lxmusic.sharjeck;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class MusicCommandParserTest {
    @Test
    public void parsesStructuredSearch() {
        MusicCommand command = MusicCommandParser.parse("search", null, " 周杰伦 ", " 晴天 ", null);

        assertEquals(MusicCommand.Type.SEARCH, command.getType());
        assertEquals("晴天", command.getSongName());
        assertEquals("周杰伦", command.getSingerName());
        assertEquals("", command.getKeyword());
    }

    @Test
    public void parsesKeywordAndSingerOnlySearches() {
        assertEquals("周杰伦 晴天", MusicCommandParser.parse("search", "周杰伦 晴天", null, null, null).getKeyword());
        assertEquals("周杰伦", MusicCommandParser.parse("search", null, "周杰伦", null, null).getSingerName());
    }

    @Test
    public void rejectsEmptySearch() {
        assertEquals(MusicCommand.Type.UNSUPPORTED,
                MusicCommandParser.parse("search", " ", null, null, null).getType());
    }

    @Test
    public void detectsSingerOnlyRequests() {
        assertTrue(MusicCommandParser.parse("search", null, "刀郎", null, null).isSingerOnly());
        assertFalse(MusicCommandParser.parse("search", null, "周杰伦", "晴天", null).isSingerOnly());
        assertFalse(MusicCommandParser.parse("search", "刀郎", null, null, null).isSingerOnly());
        assertFalse(MusicCommandParser.parse("search", null, null, "晴天", null).isSingerOnly());
        assertFalse(MusicCommandParser.parse("control", null, null, null, "Play").isSingerOnly());
    }

    @Test
    public void mapsDocumentedControls() {
        assertControl("Play", MusicCommand.Type.PLAY);
        assertControl("Pause", MusicCommand.Type.PAUSE);
        assertControl("ToNext", MusicCommand.Type.NEXT);
        assertControl("AddToFavorites", MusicCommand.Type.COLLECT);
    }

    @Test
    public void normalizesCompatibleAliases() {
        assertControl(" skip_next ", MusicCommand.Type.NEXT);
        assertControl("ToPrevious", MusicCommand.Type.PREVIOUS);
        assertControl("play-pause", MusicCommand.Type.TOGGLE_PLAY);
        assertControl("收藏", MusicCommand.Type.COLLECT);
    }

    @Test
    public void rejectsControlsWithoutAnLxSchemeEquivalent() {
        assertControl("PlaySongIndex", MusicCommand.Type.UNSUPPORTED);
        assertControl("Leaderboard", MusicCommand.Type.UNSUPPORTED);
        assertControl("Replay", MusicCommand.Type.UNSUPPORTED);
        assertControl("OriginTrack", MusicCommand.Type.UNSUPPORTED);
        assertControl("MyFavorites", MusicCommand.Type.UNSUPPORTED);
        assertControl("", MusicCommand.Type.UNSUPPORTED);
    }

    @Test
    public void rejectsUnknownCommandGroups() {
        assertEquals(MusicCommand.Type.UNSUPPORTED,
                MusicCommandParser.parse("other", "晴天", null, null, null).getType());
        assertEquals(MusicCommand.Type.UNSUPPORTED,
                MusicCommandParser.parse(null, null, null, null, "Play").getType());
    }

    private static void assertControl(String action, MusicCommand.Type type) {
        assertEquals(type, MusicCommandParser.parse("control", null, null, null, action).getType());
    }
}
