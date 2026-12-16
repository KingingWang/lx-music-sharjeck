package app.lxmusic.sharjeck;

import java.net.URLDecoder;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class LxMusicSchemesTest {
    @Test
    public void buildsDocumentedPlayerSchemes() {
        assertEquals("lxmusic://player/play", schemeForControl("Play"));
        assertEquals("lxmusic://player/pause", schemeForControl("Pause"));
        assertEquals("lxmusic://player/skipNext", schemeForControl("ToNext"));
        assertEquals("lxmusic://player/skipPrev", schemeForControl("ToPrevious"));
        assertEquals("lxmusic://player/togglePlay", schemeForControl("play_pause"));
        assertEquals("lxmusic://player/collect", schemeForControl("AddToFavorites"));
    }

    @Test
    public void buildsStructuredSearchWithoutLeakingRawCharacters() throws Exception {
        MusicCommand command = MusicCommandParser.parse("search", null, "周杰伦", "晴天", null);
        String scheme = LxMusicSchemes.forCommand(command);

        assertEquals("{\"name\":\"晴天\",\"singer\":\"周杰伦\"}", decodePayload(scheme));
        assertFalse(scheme.contains("晴天"));
        assertFalse(scheme.contains("周杰伦"));
    }

    @Test
    public void usesKeywordFallback() throws Exception {
        assertEquals("{\"name\":\"周杰伦 晴天\"}", decodePayload(LxMusicSchemes.forCommand(
                MusicCommandParser.parse("search", "周杰伦 晴天", null, null, null))));
    }

    @Test
    public void keepsSongAndSingerSemanticsDistinct() throws Exception {
        assertEquals("{\"name\":\"晴天\"}", decodePayload(LxMusicSchemes.forCommand(
                MusicCommandParser.parse("search", null, null, "晴天", null))));
        assertEquals("{\"name\":\" \",\"singer\":\"刀郎\"}", decodePayload(LxMusicSchemes.forCommand(
                MusicCommandParser.parse("search", null, "刀郎", null, null))));
    }

    @Test
    public void encodesSpacesAsPercent20InsteadOfPlus() throws Exception {
        MusicCommand command = MusicCommandParser.parse("search", "hello world", null, null, null);
        String scheme = LxMusicSchemes.forCommand(command);

        assertFalse(scheme.contains("+"));
        assertEquals("{\"name\":\"hello world\"}", decodePayload(scheme));
    }

    @Test
    public void escapesJsonAndUrlDelimiters() throws Exception {
        MusicCommand command = MusicCommandParser.parse("search", null, "C\\D", "A/\"B\"\nC", null);
        String scheme = LxMusicSchemes.forCommand(command);

        assertEquals("{\"name\":\"A/\\\"B\\\"\\nC\",\"singer\":\"C\\\\D\"}", decodePayload(scheme));
    }

    @Test(expected = IllegalArgumentException.class)
    public void refusesUnsupportedCommands() {
        LxMusicSchemes.forCommand(MusicCommand.unsupported());
    }

    @Test
    public void buildsSingerRadioScheme() throws Exception {
        String scheme = LxMusicSchemes.singerRadio(" 刀郎 ");

        assertTrue(scheme.startsWith("lxmusic://singer/radio?data="));
        assertEquals("{\"name\":\"刀郎\",\"openPlayer\":true}", decodeSingerRadioPayload(scheme));
        assertFalse(scheme.contains("刀郎"));
    }

    @Test
    public void escapesSingerRadioPayload() throws Exception {
        assertEquals("{\"name\":\"A/\\\"B\\\"\",\"openPlayer\":true}",
                decodeSingerRadioPayload(LxMusicSchemes.singerRadio("A/\"B\"")));
    }

    @Test(expected = IllegalArgumentException.class)
    public void refusesSingerRadioWithoutSinger() {
        LxMusicSchemes.singerRadio("   ");
    }

    @Test
    public void gatesSingerRadioOnInstalledLxMusicVersion() {
        assertFalse(LxMusicSchemes.supportsSingerRadio(0L));
        assertFalse(LxMusicSchemes.supportsSingerRadio(278_001L));
        assertTrue(LxMusicSchemes.supportsSingerRadio(281_001L));
        assertTrue(LxMusicSchemes.supportsSingerRadio(300_001L));
    }

    private static String schemeForControl(String action) {
        return LxMusicSchemes.forCommand(MusicCommandParser.parse("control", null, null, null, action));
    }

    private static String decodePayload(String scheme) throws Exception {
        String prefix = "lxmusic://music/searchPlay?data=";
        assertEquals(true, scheme.startsWith(prefix));
        return URLDecoder.decode(scheme.substring(prefix.length()), "UTF-8");
    }

    private static String decodeSingerRadioPayload(String scheme) throws Exception {
        String prefix = "lxmusic://singer/radio?data=";
        assertEquals(true, scheme.startsWith(prefix));
        return URLDecoder.decode(scheme.substring(prefix.length()), "UTF-8");
    }
}
