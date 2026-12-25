package com.xx.blbl.model.video;

import java.util.List;

/** Both main comments and replies expose a page plus a list of replies. */
public final class CommentPage {
    public Page page;
    public List<VideoComment> replies;
    public Upper upper;
    public Top top;

    public static final class Page {
        public int num;
        public int size;
        public int count;
    }

    public static final class Upper {
        public VideoComment top;
    }

    public static final class Top {
        public VideoComment upper;
    }

    public VideoComment pinned() {
        return upper != null && upper.top != null ? upper.top : top == null ? null : top.upper;
    }

    public boolean hasNext(int requestedPage, int requestedSize) {
        if (replies == null || replies.isEmpty()) return false;
        if (page == null || page.size <= 0) return replies.size() >= requestedSize;
        return (long) requestedPage * page.size < page.count;
    }
}
