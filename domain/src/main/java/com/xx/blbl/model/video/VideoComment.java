package com.xx.blbl.model.video;

import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Locale;

/** Only the public fields needed for rendering a video discussion. */
public final class VideoComment {
    public long rpid;
    public long ctime;
    public long like;
    public int rcount;
    public int count;
    public Member member;
    public Content content;
    public List<VideoComment> replies;

    public static final class Member {
        public String uname;
        public String avatar;
    }

    public static final class Content {
        public String message;
        public List<Picture> pictures;
        public Map<String, Emote> emote;
    }

    public static final class Picture {
        public String img_src;
    }

    public static final class Emote {
        public String url;
    }

    public int replyCount() {
        return Math.max(Math.max(count, rcount), replies == null ? 0 : replies.size());
    }

    // Do not pass arbitrary user-provided URIs to an image loader.
    public static String imageUrl(String raw) {
        if (raw == null) return null;
        try {
            URI uri = URI.create(raw);
            String scheme = uri.getScheme();
            if (scheme != null && !"https".equalsIgnoreCase(scheme)
                    && !"http".equalsIgnoreCase(scheme)) return null;
            if (uri.getHost() == null || uri.getUserInfo() != null || uri.getPort() != -1
                    || uri.getRawPath().length() <= 1) return null;
            String host = uri.getHost().toLowerCase(Locale.ROOT);
            if (!host.endsWith(".hdslb.com") && !host.endsWith(".biliimg.com")) return null;
            return "https://" + host + uri.getRawPath()
                    + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery());
        } catch (IllegalArgumentException malformed) {
            return null;
        }
    }

    public List<String> pictures() {
        if (content == null || content.pictures == null) return Collections.emptyList();
        List<String> urls = new ArrayList<>();
        for (Picture picture : content.pictures) {
            String url = picture == null ? null : imageUrl(picture.img_src);
            if (url != null) urls.add(url);
        }
        return urls;
    }
}
