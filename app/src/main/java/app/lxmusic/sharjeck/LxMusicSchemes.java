package app.lxmusic.sharjeck;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;

/** Builds only documented LX Music Scheme URLs; no arbitrary external URI is accepted. */
public final class LxMusicSchemes {
    public static final String LX_MUSIC_PACKAGE = "cn.toside.music.mobile";
    /** ZL-Music 1.9.36 (build 281) is the first release exposing lxmusic://singer/radio. */
    public static final long SINGER_RADIO_MIN_VERSION_CODE = 281_001L;

    private LxMusicSchemes() {
    }

    public static String forCommand(MusicCommand command) {
        switch (command.getType()) {
            case SEARCH:
                return searchPlay(command.getSongName(), command.getSingerName(), command.getKeyword());
            case PLAY:
                return "lxmusic://player/play";
            case PAUSE:
                return "lxmusic://player/pause";
            case NEXT:
                return "lxmusic://player/skipNext";
            case PREVIOUS:
                return "lxmusic://player/skipPrev";
            case TOGGLE_PLAY:
                return "lxmusic://player/togglePlay";
            case COLLECT:
                return "lxmusic://player/collect";
            default:
                throw new IllegalArgumentException("Unsupported music command");
        }
    }

    static String searchPlay(String songName, String singerName, String keyword) {
        String cleanSong = clean(songName);
        String cleanSinger = clean(singerName);
        String cleanKeyword = clean(keyword);
        boolean singerOnly = cleanSong.isEmpty()
                && cleanKeyword.isEmpty()
                && !cleanSinger.isEmpty();
        // ZL-Music requires a non-empty song name. A single space is trimmed from
        // the search query, leaving its structured singer filter to choose a song.
        String name = singerOnly ? " " : (!cleanSong.isEmpty() ? cleanSong : cleanKeyword);
        if (name.isEmpty()) {
            throw new IllegalArgumentException("A song or keyword is required");
        }

        StringBuilder json = new StringBuilder();
        json.append('{').append(jsonString("name")).append(':').append(jsonString(name));
        if (!cleanSinger.isEmpty()) {
            json.append(',').append(jsonString("singer")).append(':').append(jsonString(cleanSinger));
        }
        json.append('}');
        return "lxmusic://music/searchPlay?data=" + percentEncode(json.toString());
    }

    /** Singer radio: ZL-Music resolves the singer, shuffles their hot songs and opens its player page. */
    static String singerRadio(String singerName) {
        String cleanSinger = clean(singerName);
        if (cleanSinger.isEmpty()) {
            throw new IllegalArgumentException("A singer name is required");
        }
        String json = "{" + jsonString("name") + ":" + jsonString(cleanSinger)
                + "," + jsonString("openPlayer") + ":true}";
        return "lxmusic://singer/radio?data=" + percentEncode(json);
    }

    /** Older LX Music builds silently ignore the singer/radio route, so they keep searchPlay. */
    static boolean supportsSingerRadio(long lxMusicVersionCode) {
        return lxMusicVersionCode >= SINGER_RADIO_MIN_VERSION_CODE;
    }

    private static String percentEncode(String value) {
        try {
            // LX Music uses decodeURIComponent, where '+' is literal rather than a space.
            return URLEncoder.encode(value, "UTF-8").replace("+", "%20");
        } catch (UnsupportedEncodingException impossible) {
            throw new AssertionError(impossible);
        }
    }

    private static String jsonString(String value) {
        StringBuilder result = new StringBuilder(value.length() + 2).append('"');
        for (int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);
            switch (character) {
                case '"':
                    result.append("\\\"");
                    break;
                case '\\':
                    result.append("\\\\");
                    break;
                case '\b':
                    result.append("\\b");
                    break;
                case '\f':
                    result.append("\\f");
                    break;
                case '\n':
                    result.append("\\n");
                    break;
                case '\r':
                    result.append("\\r");
                    break;
                case '\t':
                    result.append("\\t");
                    break;
                default:
                    if (character < 0x20) {
                        result.append(String.format("\\u%04x", (int) character));
                    } else {
                        result.append(character);
                    }
            }
        }
        return result.append('"').toString();
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }
}
