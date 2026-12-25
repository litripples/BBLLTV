package com.xx.blbl.model.video;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Ordered, duplicate-free comments for one preview, discussion or thread. */
public final class CommentList {
    public static final int PREVIEW_LIMIT = 10;
    public static final int PAGE_SIZE = 20;

    private final List<VideoComment> items = new ArrayList<>();
    private final Set<Long> ids = new HashSet<>();
    private final boolean preview;
    private final VideoComment root;
    private int nextPage = 1;
    private boolean hasMore;
    private boolean limited;
    private VideoComment pinned;

    public CommentList(boolean preview, VideoComment root) {
        this.preview = preview;
        this.root = root;
        hasMore = root == null || root.replyCount() > 0;
        add(root);
    }

    public int size() { return items.size(); }
    public VideoComment get(int index) { return items.get(index); }
    public boolean isPinned(VideoComment item) { return pinned == item; }
    public boolean hasMore() { return hasMore; }
    public boolean limited() { return limited; }
    public int nextPage() { return nextPage; }
    public int pageSize() { return preview ? PREVIEW_LIMIT : PAGE_SIZE; }

    private void add(VideoComment item) {
        if (item != null && item.rpid > 0 && (!preview || size() < PREVIEW_LIMIT)
                && ids.add(item.rpid)) items.add(item);
    }

    public void append(CommentPage page) {
        int before = size();
        if (root == null && nextPage == 1) {
            pinned = page.pinned();
            add(pinned);
        }
        if (page.replies != null) {
            for (VideoComment item : page.replies) add(item);
        }
        // Some anonymous requests return a short first page, then an empty page numbered zero.
        limited = nextPage > 1 && size() == before && page.page != null && page.page.num == 0;
        hasMore = !preview && (nextPage == 1 || size() > before)
                && page.hasNext(nextPage, pageSize());
        nextPage++;
    }

    /** Embedded replies are a fallback, not a substitute for the paginated thread. */
    public void useEmbeddedReplies() {
        if (root != null && nextPage == 1 && root.replies != null) {
            for (VideoComment reply : root.replies) add(reply);
        }
    }
}
