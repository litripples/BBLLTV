package com.xx.blbl.ui.comments;

import android.content.Context;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.xx.blbl.AppController;
import com.xx.blbl.R;
import com.xx.blbl.model.video.CommentList;
import com.xx.blbl.model.video.CommentPage;
import com.xx.blbl.model.video.VideoComment;
import com.xx.blbl.network.ApiFailure;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.ui.screen.BaseScreenFragment;

import java.util.List;

import retrofit2.Call;

/** A feed lives as long as its screen view or thread dialog, never a recycled card. */
public final class CommentFeed extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    private static final int CARD = 0, STATUS = 1, MORE = 2;
    private final BaseScreenFragment owner;
    private final long aid;
    private final VideoComment root;
    private final View.OnClickListener openMore;
    private final CommentList items;
    private final CommentDialogs dialogs;
    private RecyclerView list;
    private Call<?> request;
    private boolean closed;
    private int failure;

    public CommentFeed(BaseScreenFragment owner, long aid, View.OnClickListener openMore) {
        this(owner, aid, openMore, null);
    }

    CommentFeed(BaseScreenFragment owner, long aid, View.OnClickListener openMore, VideoComment root) {
        this.owner = owner;
        this.aid = aid;
        this.root = root;
        this.openMore = openMore;
        items = new CommentList(openMore != null, root);
        dialogs = new CommentDialogs(owner, aid);
        if (items.hasMore()) load();
    }

    public void attach(RecyclerView target) {
        if (list == target) return;
        if (list != null) list.setAdapter(null);
        list = target;
        list.setItemAnimator(null);
        if (openMore != null) {
            int edge = target.getResources().getDimensionPixelSize(R.dimen.px50);
            target.setPaddingRelative(target.getPaddingStart(), 0, edge, 0);
        }
        list.setLayoutManager(new LinearLayoutManager(target.getContext(),
                openMore != null ? RecyclerView.HORIZONTAL : RecyclerView.VERTICAL, false));
        list.setAdapter(this);
        if (openMore == null && items.size() > 0) focus(0);
    }

    public static final class Lane extends RecyclerView.ViewHolder {
        public Lane(ViewGroup parent) {
            super(LayoutInflater.from(parent.getContext()).inflate(R.layout.cell_series_lane, parent, false));
            ((TextView) itemView.findViewById(R.id.top_title)).setText(R.string.comments_lane);
        }

        public void bind(CommentFeed feed) {
            feed.attach(itemView.findViewById(R.id.recyclerView));
        }
    }

    private void load() {
        if (closed || request != null || !items.hasMore()) return;
        failure = 0;
        request = AppController.network().loadComments(aid, root == null ? 0 : root.rpid,
                items.nextPage(), items.pageSize(), new NetResultCallback<BaseResponse<CommentPage>>() {
                    @Override public void onResponse(BaseResponse<CommentPage> response) {
                        ApiFailure error = ApiFailure.fromResponse(response);
                        owner.runOnMain(() -> finish(error == null ? response.getData() : null, error));
                    }

                    @Override public void onFailure(Throwable error) {
                        owner.runOnMain(() -> finish(null, error));
                    }
                });
        notifyItemChanged(items.size());
    }

    private void finish(CommentPage page, Throwable error) {
        if (closed) return;
        request = null;
        int before = items.size();
        boolean refocus = list != null && list.getFocusedChild() != null
                && list.getChildAdapterPosition(list.getFocusedChild()) == before;
        boolean keepMore = openMore != null && list != null && list.hasFocus() && !refocus;
        if (page == null) {
            int code = error instanceof ApiFailure ? ((ApiFailure) error).code : 0;
            if (code == 12002 || code == 12009) failure = R.string.comments_unavailable;
            else if (code == -101) failure = R.string.comments_limited;
            else failure = R.string.comments_retry;
            items.useEmbeddedReplies();
        } else {
            items.append(page);
        }
        int added = items.size() - before;
        if (added > 0) {
            if (openMore != null) notifyItemRemoved(0);
            notifyItemRangeInserted(before, added);
            // Do not anchor the first layout on the trailing button when the placeholder disappears.
            if (openMore != null && list != null && !keepMore) list.scrollToPosition(0);
        }
        if (openMore == null || items.size() == 0) notifyItemChanged(items.size());
        if (added > 0 && (refocus || (before == 0 && openMore == null))) focus(before);
    }

    private void focus(int position) {
        RecyclerView target = list;
        if (target == null) return;
        target.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override public void onLayoutChange(View view, int l, int t, int r, int b,
                    int oldL, int oldT, int oldR, int oldB) {
                target.removeOnLayoutChangeListener(this);
                if (closed || target != list || !target.isShown()) return;
                RecyclerView.ViewHolder row = target.findViewHolderForAdapterPosition(position);
                if (row != null) row.itemView.requestFocus();
            }
        });
        target.scrollToPosition(position);
    }

    @Override public int getItemCount() {
        if (openMore != null) return Math.max(1, items.size()) + 1;
        return items.size() + 1;
    }

    @Override public int getItemViewType(int position) {
        if (position < items.size()) return CARD;
        return openMore != null && position == getItemCount() - 1 ? MORE : STATUS;
    }

    @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int type) {
        if (type == CARD) return new CommentCard(parent, openMore != null, root != null);
        Context context = parent.getContext();
        TextView button = new TextView(context);
        int width = openMore == null ? ViewGroup.LayoutParams.MATCH_PARENT :
                context.getResources().getDimensionPixelSize(type == MORE ? R.dimen.px280 : R.dimen.px560);
        int height = context.getResources().getDimensionPixelSize(
                openMore == null ? R.dimen.px100 : R.dimen.comment_card_height);
        RecyclerView.LayoutParams params = new RecyclerView.LayoutParams(width, height);
        int gap = context.getResources().getDimensionPixelSize(R.dimen.px10);
        params.setMargins(gap, gap, gap, gap);
        button.setLayoutParams(params);
        button.setGravity(Gravity.CENTER);
        button.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,
                context.getResources().getDimension(R.dimen.px28));
        return new RecyclerView.ViewHolder(button) {};
    }

    @Override public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
        if (holder instanceof CommentCard) {
            VideoComment row = items.get(position);
            List<String> pictures = row.pictures();
            ((CommentCard) holder).bind(row, items.isPinned(row), root != null && position > 0, pictures, v -> {
                if (root == null) dialogs.thread(row, v);
                else if (!pictures.isEmpty()) dialogs.gallery(pictures, v);
            });
            return;
        }
        TextView button = (TextView) holder.itemView;
        boolean more = getItemViewType(position) == MORE;
        boolean active = more || (items.hasMore() && (failure == 0 || failure == R.string.comments_retry));
        button.setText(more ? R.string.comments_more : status());
        button.setOnClickListener(active ? v -> {
            if (more) openMore.onClick(v);
            else load();
        } : null);
        button.setClickable(active);
        button.setFocusable(active);
        button.setBackgroundResource(active ? R.drawable.comment_card : 0);
    }

    private int status() {
        if (failure != 0) return failure;
        if (request != null) return R.string.comments_loading;
        if (items.hasMore()) return R.string.comments_next;
        if (items.limited()) return R.string.comments_limited;
        if (root != null) return items.size() == 1
                ? R.string.comments_no_replies : R.string.comments_replies_end;
        return items.size() == 0 ? R.string.comments_empty : R.string.comments_end;
    }

    @Override public void onViewRecycled(RecyclerView.ViewHolder holder) {
        if (holder instanceof CommentCard) ((CommentCard) holder).clear();
    }

    public void close() {
        closed = true;
        if (request != null) request.cancel();
        dialogs.close();
        if (list != null) list.setAdapter(null);
        list = null;
    }
}
