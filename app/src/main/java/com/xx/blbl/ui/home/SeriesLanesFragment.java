package com.xx.blbl.ui.home;

import android.os.Bundle;

import androidx.recyclerview.widget.LinearLayoutManager;

import com.xx.blbl.AppController;
import com.xx.blbl.model.lane.LaneInfoModel;
import com.xx.blbl.network.NetworkManager;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.network.response.GetLaneWrapper;
import com.xx.blbl.ui.adapter.PagedListAdapter;
import com.xx.blbl.ui.adapter.SeriesLaneAdapter;
import com.xx.blbl.ui.screen.ScreenResult;

import kotlin.Lazy;
import kotlin.LazyKt;

import java.util.ArrayList;
import java.util.List;

public final class SeriesLanesFragment extends HomeFeedFragment<LaneInfoModel> {
    public SeriesLaneAdapter O0;
    public final Lazy<NetworkManager> f9605P0 = LazyKt.lazy(AppController::network);
    public final int f9606Q0 = 20;
    public long f9607R0;
    public int f9608S0 = 1;

    @Override
    public String cacheKey() {
        return "laneCacheList" + f9608S0;
    }

    @Override
    public void renderCachedData(Object value) {
        if (value instanceof List && O0 != null && O0.items.isEmpty()) O0.replaceItems((List) value);
    }

    @Override
    public PagedListAdapter createAdapter() {
        return O0 = new SeriesLaneAdapter();
    }

    @Override
    public LinearLayoutManager createLayoutManager() {
        return new LinearLayoutManager(requireContext());
    }

    @Override
    void requestPage(int page) {
        final int request = beginPageRequest(page);
        if (page == 1 && !keepContent()) loadCachedData();
        this.loadingPage = true;
        f9605P0.getValue()
                .getLane(
                        f9608S0,
                        page == 1 ? 0 : 1,
                        page == 1 ? 0 : f9607R0,
                        ScreenResult.bind(
                                this,
                                (BaseResponse<GetLaneWrapper> response) -> {
                                    if (!isCurrentPageRequest(request)) return;
                                    setLoading(false);
                                    this.loadingPage = false;
                                    GetLaneWrapper data =
                                            response == null ? null : response.getData();
                                    List<LaneInfoModel> modules =
                                            data == null ? null : data.getModules();
                                    if (modules == null) {
                                        pageFailed(null);
                                        return;
                                    }
                                    ArrayList<LaneInfoModel> valid = new ArrayList<>();
                                    for (LaneInfoModel module : modules)
                                        if (module.getItems() != null
                                                && !module.getItems().isEmpty()) valid.add(module);
                                    if (valid.isEmpty()) {
                                        emptyPage(page);
                                        return;
                                    }
                                    f9607R0 = data.getNext_cursor();
                                    showContent();
                                    if (page == 1) {
                                        setHasMore(true);
                                        O0.resetPositionOnNextUpdate();
                                        O0.replaceItems(valid);
                                        if (!keepContent()) cacheData(valid);
                                    } else O0.appendItems(valid);
                                    if (modules.size() < f9606Q0) setHasMore(false);
                                    rememberPage(page);
                                    if (page == 1 && f9608S0 == 1) loadTimeline(request);
                                },
                                error -> {
                                    if (isCurrentPageRequest(request)) pageFailed(error);
                                }));
    }

    private void loadTimeline(int request) {
        f9605P0.getValue()
                .getSeriesTimeLine(
                        ScreenResult.bind(
                                this,
                                response -> {
                                    java.util.List<
                                                    com.xx.blbl.model.series.timeline
                                                            .TimeLineADayModel>
                                            days = response == null ? null : response.getResult();
                                    if (days == null || days.size() < 10 || O0 == null) return;
                                    int today = 6;
                                    for (int index = 0; index < days.size(); index++) {
                                        com.xx.blbl.model.series.timeline.TimeLineADayModel day =
                                                days.get(index);
                                        if (day.getEpisodes() != null)
                                            for (com.xx.blbl.model.series.timeline
                                                            .SeriesTimeLineModel
                                                    episode : day.getEpisodes())
                                                episode.setDayOfWeek(day.getDay_of_week());
                                        if (day.is_today() == 1) today = index;
                                    }
                                    ArrayList<com.xx.blbl.model.series.timeline.SeriesTimeLineModel>
                                            recent = new ArrayList<>();
                                    for (int index = today;
                                            index >= Math.max(0, today - 3);
                                            index--)
                                        if (days.get(index).getEpisodes() != null)
                                            recent.addAll(days.get(index).getEpisodes());
                                    com.xx.blbl.model.series.timeline.TimeLineADayModel aggregate =
                                            new com.xx.blbl.model.series.timeline
                                                    .TimeLineADayModel();
                                    aggregate.setEpisodes(recent);
                                    ArrayList<com.xx.blbl.model.series.timeline.TimeLineADayModel>
                                            timeline = new ArrayList<>();
                                    timeline.add(aggregate);
                                    timeline.addAll(days);
                                    LaneInfoModel lane = new LaneInfoModel();
                                    lane.setTimelineDay(timeline);
                                    if (isCurrentPageRequest(request) && O0.items.size() >= 1) {
                                        O0.items.add(1, lane);
                                        O0.notifyItemInserted(1);
                                        timelineInserted();
                                    }
                                },
                                error -> {}));
    }

    @Override int homeTab() { return f9608S0 == 1 ? 2 : 3; }
    @Override long cursor() { return f9607R0; }
    @Override void restoreCursor(long value) { f9607R0 = value; }

    @Override
    public void initializeScreen(Bundle state) {
        super.initializeScreen(state);
        if (getArguments() != null) f9608S0 = getArguments().getInt("type");
    }
}
