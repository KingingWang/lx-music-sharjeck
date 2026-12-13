package app.lxmusic.sharjeck;

import java.util.Locale;

/** Converts Sharjeck's music extras into the small set supported by LX Music. */
public final class MusicCommandParser {
    private MusicCommandParser() {
    }

    public static MusicCommand parse(
            String common,
            String keyword,
            String singerName,
            String songName,
            String controlAction
    ) {
        String normalizedCommon = normalize(common);
        if ("search".equals(normalizedCommon)) {
            String cleanSong = clean(songName);
            String cleanSinger = clean(singerName);
            String cleanKeyword = clean(keyword);
            if (cleanSong.isEmpty() && cleanSinger.isEmpty() && cleanKeyword.isEmpty()) {
                return MusicCommand.unsupported();
            }
            return MusicCommand.search(cleanSong, cleanSinger, cleanKeyword);
        }
        if (!"control".equals(normalizedCommon)) {
            return MusicCommand.unsupported();
        }

        switch (normalize(controlAction)) {
            case "play":
            case "播放":
                return MusicCommand.control(MusicCommand.Type.PLAY);
            case "pause":
            case "暂停":
                return MusicCommand.control(MusicCommand.Type.PAUSE);
            case "tonext":
            case "next":
            case "nextsong":
            case "skipnext":
            case "下一首":
                return MusicCommand.control(MusicCommand.Type.NEXT);
            case "toprevious":
            case "toprev":
            case "tolast":
            case "previous":
            case "previoussong":
            case "prev":
            case "skipprev":
            case "skipprevious":
            case "上一首":
                return MusicCommand.control(MusicCommand.Type.PREVIOUS);
            case "toggleplay":
            case "playpause":
            case "播放暂停":
                return MusicCommand.control(MusicCommand.Type.TOGGLE_PLAY);
            case "addtofavorites":
            case "addtofavourites":
            case "favorite":
            case "favourite":
            case "collect":
            case "收藏":
                return MusicCommand.control(MusicCommand.Type.COLLECT);
            default:
                return MusicCommand.unsupported();
        }
    }

    private static String normalize(String value) {
        return clean(value).toLowerCase(Locale.ROOT).replaceAll("[\\s_-]+", "");
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }
}
