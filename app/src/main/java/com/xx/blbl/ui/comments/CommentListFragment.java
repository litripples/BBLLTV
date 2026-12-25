package com.xx.blbl.ui.comments;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;

import androidx.recyclerview.widget.RecyclerView;

import com.xx.blbl.R;
import com.xx.blbl.ui.screen.BaseScreenFragment;

/** Separate back-stack entry for all visible comments for one video. */
public final class CommentListFragment extends BaseScreenFragment {
    private CommentFeed feed;

    public static CommentListFragment create(long aid, String title) {
        Bundle arguments = new Bundle();
        arguments.putLong("aid", aid);
        arguments.putString("title", title);
        CommentListFragment screen = new CommentListFragment();
        screen.setArguments(arguments);
        return screen;
    }

    @Override public int layoutResource() { return R.layout.fragment_base_list; }
    @Override public boolean hasToolbar() { return true; }

    @Override public void bindScreen(View view) {
        String title = requireArguments().getString("title");
        screenTitle.setSingleLine(true);
        screenTitle.setEllipsize(TextUtils.TruncateAt.END);
        setScreenTitle(TextUtils.isEmpty(title) ? getString(R.string.comments_title)
                : getString(R.string.comments_title_with_video, title));
        RecyclerView list = view.findViewById(R.id.recyclerView);
        int inset = resources().getDimensionPixelSize(R.dimen.px122);
        list.setPadding(inset, 0, inset, list.getPaddingBottom());
        feed = new CommentFeed(this, requireArguments().getLong("aid"), null);
        feed.attach(list);
    }

    @Override public void releaseScreenView() {
        if (feed != null) feed.close();
        feed = null;
        super.releaseScreenView();
    }
}
