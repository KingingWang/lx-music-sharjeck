package app.lxmusic.sharjeck;

/** A sanitized music request, independent of Android and both vendors' SDKs. */
public final class MusicCommand {
    public enum Type {
        SEARCH,
        PLAY,
        PAUSE,
        NEXT,
        PREVIOUS,
        TOGGLE_PLAY,
        COLLECT,
        UNSUPPORTED
    }

    private final Type type;
    private final String songName;
    private final String singerName;
    private final String keyword;

    private MusicCommand(Type type, String songName, String singerName, String keyword) {
        this.type = type;
        this.songName = songName;
        this.singerName = singerName;
        this.keyword = keyword;
    }

    static MusicCommand search(String songName, String singerName, String keyword) {
        return new MusicCommand(Type.SEARCH, songName, singerName, keyword);
    }

    static MusicCommand control(Type type) {
        return new MusicCommand(type, "", "", "");
    }

    static MusicCommand unsupported() {
        return control(Type.UNSUPPORTED);
    }

    public Type getType() {
        return type;
    }

    public String getSongName() {
        return songName;
    }

    public String getSingerName() {
        return singerName;
    }

    public String getKeyword() {
        return keyword;
    }

    /** True when the request only names a singer, which is the singer-radio case. */
    public boolean isSingerOnly() {
        return type == Type.SEARCH
                && songName.isEmpty()
                && keyword.isEmpty()
                && !singerName.isEmpty();
    }
}
