package com.xx.blbl.ui.home;

import com.xx.blbl.model.lane.LaneInfoModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.ui.home.HomeFeedStore.Snapshot;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.ArrayList;
import java.util.Collections;

/** Offline serialization and validation checks, runnable as a plain Java main. */
public final class HomeFeedStoreTest {
    private static Snapshot roundTrip(Snapshot input) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(input);
        }
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            return (Snapshot) in.readObject();
        }
    }

    public static void main(String[] args) throws Exception {
        ArrayList<VideoModel> rows = new ArrayList<>();
        for (int index = 0; index < 504; index++) {
            VideoModel video = new VideoModel();
            video.setAid(index + 1);
            rows.add(video);
        }
        Snapshot feed = new Snapshot(10, 0, 21, 0, true, rows);
        rows.clear();
        Snapshot saved = roundTrip(feed);
        if (!saved.valid(10, 0) || saved.page != 21 || !saved.hasMore || saved.items.size() != 504
                || ((VideoModel) saved.items.get(503)).getAid() != 504)
            throw new AssertionError("full feed and next page");
        if (saved.valid(11, 0) || saved.valid(10, 1)) throw new AssertionError("account or tab mismatch");
        Snapshot lanes = roundTrip(new Snapshot(10, 2, 3, 42, false,
                Collections.singletonList(new LaneInfoModel())));
        if (!lanes.valid(10, 2) || lanes.cursor != 42 || lanes.hasMore)
            throw new AssertionError("series cursor and end of feed");
        if (new Snapshot(10, 1, 1, 0, false, lanes.items).valid(10, 1)
                || new Snapshot(10, 3, 1, 0, false, saved.items).valid(10, 3)
                || new Snapshot(10, 0, 1, 0, false, rows).valid(10, 0)
                || new Snapshot(10, 0, 0, 0, false, saved.items).valid(10, 0))
            throw new AssertionError("incompatible or incomplete data");
    }
}
