package com.xx.blbl.ui.playback;

/** One confirmation per pair of Back actions. Times use the monotonic elapsed clock. */
final class PlaybackExitGuard {
    private long previous = -1;

    boolean press(long now) {
        if (previous >= 0 && now >= previous && now - previous <= 2000) {
            reset();
            return true;
        }
        previous = now;
        return false;
    }

    void reset() { previous = -1; }
}
