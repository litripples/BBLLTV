package com.xx.blbl.ui.home;

import android.content.SharedPreferences;
import android.util.AtomicFile;

import com.xx.blbl.AppController;
import com.xx.blbl.model.lane.LaneInfoModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.ui.screen.ScreenEvents;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Four private snapshots. Ordinary image/cache eviction must not refresh the home screen. */
public final class HomeFeedStore {
    static final ExecutorService DISK = Executors.newSingleThreadExecutor();
    private static final String ENABLED = "keepHomeContent";
    private static final String LAST_TAB = "lastHomeTab:";
    private static final String POSITION = "home.v1:";

    private HomeFeedStore() {}

    static SharedPreferences preferences() {
        return AppController.instance().getSharedPreferences("BLBL", 0);
    }

    static long account() { return preferences().getLong("user_mid", 0); }
    public static boolean enabled() { return preferences().getBoolean(ENABLED, false); }
    static String tabKey() { return LAST_TAB + account(); }
    static String positionKey(int tab) { return POSITION + account() + ":" + tab; }

    public static int savedTab() {
        int tab = enabled() ? preferences().getInt(tabKey(), -1) : -1;
        return tab >= 0 && tab < 4 ? tab : -1;
    }

    public static void setEnabled(boolean enabled) {
        SharedPreferences.Editor edit = preferences().edit().putBoolean(ENABLED, enabled);
        if (!enabled) {
            for (String key : preferences().getAll().keySet())
                if (key.startsWith(LAST_TAB) || key.startsWith(POSITION)) edit.remove(key);
            DISK.execute(() -> {
                for (int tab = 0; tab < 4; tab++) file(tab).delete();
            });
        }
        edit.apply();
        ScreenEvents.post("homeRetentionChanged");
    }

    private static AtomicFile file(int tab) {
        File directory = AppController.instance().getNoBackupFilesDir();
        return new AtomicFile(new File(directory, "home-feed-" + tab));
    }

    static Snapshot read(int tab) {
        try (ObjectInputStream in = new ObjectInputStream(new BufferedInputStream(file(tab).openRead()))) {
            Object data = in.readObject();
            if (data instanceof Snapshot && ((Snapshot) data).valid(account(), tab))
                return (Snapshot) data;
        } catch (IOException | ClassNotFoundException | RuntimeException ignored) {
            // First visit, interrupted storage or a model changed across versions.
        }
        return null;
    }

    static void write(Snapshot snapshot) {
        if (!enabled() || account() != snapshot.owner) return;
        AtomicFile file = file(snapshot.tab);
        FileOutputStream output = null;
        try {
            output = file.startWrite();
            ObjectOutputStream objects = new ObjectOutputStream(new BufferedOutputStream(output));
            objects.writeObject(snapshot);
            objects.flush();
            file.finishWrite(output);
        } catch (IOException | RuntimeException error) {
            file.failWrite(output);
            android.util.Log.w("HomeFeed", "Unable to save home feed");
        }
    }

    static final class Snapshot implements Serializable {
        private static final long serialVersionUID = 1L;
        final long owner, cursor;
        final int tab, page;
        final boolean hasMore;
        final ArrayList<?> items;

        Snapshot(long owner, int tab, int page, long cursor, boolean hasMore, List<?> items) {
            this.owner = owner;
            this.tab = tab;
            this.page = page;
            this.cursor = cursor;
            this.hasMore = hasMore;
            this.items = new ArrayList<>(items);
        }

        boolean valid(long user, int section) {
            if (user != owner || section < 0 || section >= 4 || tab != section
                    || page < 1 || items == null || items.isEmpty()) return false;
            for (Object item : items) {
                if (section < 2 ? !(item instanceof VideoModel) : !(item instanceof LaneInfoModel))
                    return false;
            }
            return true;
        }
    }
}
