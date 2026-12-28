package com.xx.blbl.ui.home;

import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.RadioGroup;
import android.widget.Toast;

import androidx.core.view.OneShotPreDrawListener;
import androidx.recyclerview.widget.RecyclerView;

import com.xx.blbl.R;
import com.xx.blbl.platform.RecyclerFocus;
import com.xx.blbl.ui.adapter.VideoGridAdapter;
import com.xx.blbl.ui.home.HomeFeedStore.Snapshot;
import com.xx.blbl.ui.screen.PagedListFragment;

import java.util.List;

import static com.xx.blbl.ui.home.HomeFeedStore.account;
import static com.xx.blbl.ui.home.HomeFeedStore.preferences;

/** Remembers one independent home feed per account, including its pagination state. */
abstract class HomeFeedFragment<T> extends PagedListFragment<T> {
    private boolean firstLoad;
    private boolean restored;
    private long owner;
    private int committedPage;
    private int focused = -1, nestedFocus = -1;
    private int control = View.NO_ID, selectedDay = View.NO_ID;
    private boolean restoreFocusOnLaunch;

    static boolean keepContent() { return HomeFeedStore.enabled(); }
    private String key() { return HomeFeedStore.positionKey(homeTab()); }

    abstract int homeTab();
    abstract void requestPage(int page);
    long cursor() { return 0; }
    void restoreCursor(long value) {}

    @Override public void bindScreen(View view) {
        owner = account();
        firstLoad = true;
        loadingPage = false;
        restored = false;
        committedPage = 0;
        focused = nestedFocus = -1;
        control = selectedDay = View.NO_ID;
        super.bindScreen(view);
        // Remember the last card even when Back first returns focus to the top tabs.
        recyclerView.getViewTreeObserver().addOnGlobalFocusChangeListener(focusChanged);
    }

    private final Runnable persistFocus = this::rememberPosition;
    private final ViewTreeObserver.OnGlobalFocusChangeListener focusChanged =
            (old, next) -> {
                if (recyclerView == null || next == null || !recyclerView.hasFocus()) return;
                RecyclerView.ViewHolder row = recyclerView.findContainingViewHolder(next);
                if (row == null) return;
                int position = row.getBindingAdapterPosition();
                if (position < 0 || position >= listAdapter.items.size()) return;
                focused = position;
                nestedFocus = -1;
                control = View.NO_ID;
                RecyclerView nested = row.itemView.findViewById(R.id.recyclerView);
                if (nested != null) {
                    RecyclerView.ViewHolder item = nested.findContainingViewHolder(next);
                    if (item != null) nestedFocus = item.getBindingAdapterPosition();
                    else control = next.getId();
                }
                if (keepContent()) {
                    recyclerView.removeCallbacks(persistFocus);
                    recyclerView.postDelayed(persistFocus, 250);
                }
            };

    @Override public void screenResumed() {
        restoreFocusOnLaunch = HomeFeedStore.savedTab() == homeTab();
        super.screenResumed();
        rememberTab();
    }

    private void rememberTab() {
        if (isResumed() && keepContent() && owner == account())
            preferences().edit().putInt(HomeFeedStore.tabKey(), homeTab()).apply();
    }

    @Override public void screenPaused() {
        rememberPosition();
        super.screenPaused();
    }

    @Override public void releaseScreenView() {
        if (recyclerView != null) {
            recyclerView.removeCallbacks(persistFocus);
            if (recyclerView.getViewTreeObserver().isAlive())
                recyclerView.getViewTreeObserver().removeOnGlobalFocusChangeListener(focusChanged);
        }
        super.releaseScreenView();
    }

    @Override protected boolean allowPrefetch(int dy) {
        return isResumed() && !firstLoad && (!restored || dy > 0);
    }

    @Override public final void loadPage(int page) {
        boolean resume = firstLoad && page == 1 && keepContent();
        firstLoad = false;
        if (!resume) {
            if (page == 1) restored = false;
            requestPage(page);
            return;
        }
        int token = beginPageRequest(1);
        loadingPage = true;
        int tab = homeTab();
        String cacheKey = key();
        HomeFeedStore.DISK.execute(() -> {
            Snapshot saved = HomeFeedStore.read(tab);
            runOnMain(() -> {
                if (!isCurrentPageRequest(token) || listAdapter == null) return;
                loadingPage = false;
                if (owner != account() || !keepContent() || saved == null || saved.owner != owner) {
                    owner = account();
                    requestPage(1);
                    return;
                }
                committedPage = pageNumber = saved.page;
                restoreCursor(saved.cursor);
                restored = true;
                setLoading(false);
                showContent();
                setHasMore(saved.hasMore);
                listAdapter.replaceItems(saved.items);
                int row = preferences().getInt(cacheKey + ".row", -1);
                int child = preferences().getInt(cacheKey + ".child", -1);
                if (row < 0 || row >= saved.items.size()) return;
                focused = row;
                nestedFocus = child;
                control = preferences().getInt(cacheKey + ".control", View.NO_ID);
                selectedDay = preferences().getInt(cacheKey + ".day", View.NO_ID);
                listLayout.scrollToPositionWithOffset(row, 0);
                RecyclerView grid = recyclerView;
                // The first animation callback can precede RecyclerView layout.
                // Wait for bound rows, then also handle a cold boot in touch mode.
                OneShotPreDrawListener.add(grid, () -> restoreCard(grid, token, row, child));
            });
        });
    }

    private void restoreCard(RecyclerView grid, int token, int row, int child) {
        if (grid != recyclerView || !isCurrentPageRequest(token) || !isResumed()
                || !grid.isShown() || !restoreFocusOnLaunch || grid.hasFocus()
                || getParentFragment() == null || getParentFragment().isHidden()) return;
        View item = listLayout.findViewByPosition(row);
        if (item != null) {
            // Restore the episode list for the selected weekday before resolving a card index.
            RadioGroup days = item.findViewById(R.id.radio_group);
            if (days != null && selectedDay != View.NO_ID && selectedDay != days.getCheckedRadioButtonId()
                    && days.findViewById(selectedDay) != null) {
                days.check(selectedDay);
                OneShotPreDrawListener.add(grid, () -> restoreCard(grid, token, row, child));
                return;
            }
            View target = control == View.NO_ID ? null : item.findViewById(control);
            if (target != null && target.isShown() && target.requestFocusFromTouch()) return;
            RecyclerView inner = item.findViewById(R.id.recyclerView);
            if (inner != null && child >= 0 && inner.getAdapter() != null
                    && child < inner.getAdapter().getItemCount()) {
                requestCard(inner, child);
                return;
            }
        }
        requestCard(grid, row);
    }

    private static void requestCard(RecyclerView grid, int position) {
        RecyclerView.ViewHolder holder = grid.findViewHolderForAdapterPosition(position);
        if (holder == null) {
            RecyclerFocus.request(grid, position);
            return;
        }
        View card = holder.itemView.findViewById(R.id.click_view);
        (card == null ? holder.itemView : card).requestFocusFromTouch();
    }

    private void rememberPosition() {
        if (committedPage > 0 && keepContent() && owner == account()) {
            View row = focused < 0 ? null : listLayout.findViewByPosition(focused);
            RadioGroup days = row == null ? null : row.findViewById(R.id.radio_group);
            if (days != null) selectedDay = days.getCheckedRadioButtonId();
            String key = key();
            preferences().edit().putInt(key + ".row", focused).putInt(key + ".child", nestedFocus)
                    .putInt(key + ".control", control).putInt(key + ".day", selectedDay).apply();
        }
    }

    // A failed refresh must leave both the visible feed and its next page intact.
    final void pageFailed(Throwable error) {
        loadingPage = false;
        pageNumber = Math.max(1, committedPage);
        restored = committedPage > 0 && keepContent();
        setLoading(false);
        if (listAdapter.items.isEmpty()) showNetworkError();
        else if (!(error instanceof com.xx.blbl.network.ApiFailure))
            showError(getString(R.string.home_load_failed));
    }

    @Override public void showError(String message) {
        if (listAdapter == null || listAdapter.items.isEmpty()) super.showError(message);
        else if (isResumed() && isVisible())
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
    }

    final void emptyPage(int page) {
        if (page == 1 && !listAdapter.items.isEmpty() && keepContent()) {
            pageFailed(null);
            return;
        }
        setHasMore(false);
        if (page == 1) {
            committedPage = 0;
            listAdapter.replaceItems(java.util.Collections.emptyList());
            showEmptyState();
        } else {
            pageNumber = committedPage;
            saveFeed();
        }
    }

    /** Only store successful pages. Capture the adapter's pending data before async diff commits. */
    final void rememberPage(int page) {
        committedPage = page;
        if (page == 1) {
            focused = nestedFocus = -1;
            control = selectedDay = View.NO_ID;
        }
        rememberPosition();
        saveFeed();
    }

    final void timelineInserted() {
        if (focused >= 1) {
            focused++;
            rememberPosition();
        }
        saveFeed();
    }

    final void saveFeed() {
        if (!keepContent() || owner != account() || listAdapter == null || committedPage <= 0) return;
        List<?> items = listAdapter instanceof VideoGridAdapter
                ? ((VideoGridAdapter) listAdapter).homeItems() : listAdapter.items;
        if (items.isEmpty()) return;
        Snapshot saved = new Snapshot(owner, homeTab(), committedPage, cursor(), hasMorePages, items);
        HomeFeedStore.DISK.execute(() -> HomeFeedStore.write(saved));
    }

    @Override public final void onMessageEvent(String event) {
        if (listAdapter == null) return;
        if ("homeRetentionChanged".equals(event)) {
            rememberTab();
            if (keepContent()) {
                saveFeed();
                rememberPosition();
            }
            return;
        }
        // A sign-in event precedes resolution of the new user ID. Wait for updateUserInfo
        // before requesting anything that could otherwise be stored under the guest key.
        if (owner != account()) {
            beginPageRequest(1);
            owner = account();
            firstLoad = false;
            committedPage = 0;
            loadingPage = false;
            focused = nestedFocus = -1;
            control = selectedDay = View.NO_ID;
            listAdapter.replaceItems(java.util.Collections.emptyList());
            rememberTab();
            refresh();
            return;
        }
        if (!isResumed() || (getParentFragment() != null && getParentFragment().isHidden())) return;
        if ("homeDown".equals(event)) {
            // A restored last row may have no more scroll range to trigger onScrolled.
            if (restored && hasMorePages && !loadingPage && recyclerView.hasFocus()
                    && listLayout.findLastVisibleItemPosition() >= listAdapter.items.size() - 1)
                loadPage(++pageNumber);
            return;
        }
        if (keepContent() && "clickTab0".equals(event)) return;
        if ("keyMenuPress".equals(event) || "clickTab0".equals(event)
                || ("clickTopTab" + homeTab()).equals(event)) refresh();
        else if ("backPressed".equals(event)) scrollToTop();
        else if ("updateUserInfo".equals(event) && !loadingPage && committedPage == 0
                && listAdapter.items.isEmpty() && this instanceof RecommendedVideosFragment) refresh();
    }
}
