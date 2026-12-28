package com.xx.blbl.ui.playback;

public final class PlaybackExitGuardTest {
    public static void main(String[] args) {
        PlaybackExitGuard guard = new PlaybackExitGuard();
        if (guard.press(0)) throw new AssertionError("first press");
        if (!guard.press(2000)) throw new AssertionError("inclusive timeout");
        if (guard.press(2100)) throw new AssertionError("previous pair consumed");
        if (guard.press(4101)) throw new AssertionError("expired");
        guard.reset();
        if (guard.press(4150)) throw new AssertionError("intervening action");
        if (!guard.press(4200)) throw new AssertionError("second press");
    }
}
