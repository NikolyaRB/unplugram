package org.telegram.messenger.focus;

import java.util.TimeZone;

/** Foreground-only session. Caller must stop it on pause; elapsed time uses a monotonic clock. */
public final class FocusUsage {
    public interface Sink { void add(String day, long millis); }

    private final Sink sink;
    private boolean running;
    private long lastElapsed;
    private long lastWall;

    public FocusUsage(Sink sink) { this.sink = sink; }

    public void start(long elapsed, long wall) {
        if (running) return;
        running = true;
        lastElapsed = elapsed;
        lastWall = wall;
    }

    public void checkpoint(long elapsed, long wall, TimeZone zone) {
        if (!running) return;
        long duration = Math.max(0, elapsed - lastElapsed);
        // A wall-clock change must neither create hours of usage nor erase elapsed usage.
        long start = Math.abs((wall - lastWall) - duration) > 2_000 ? wall - duration : lastWall;
        long end = start + duration;
        while (start < end) {
            long boundary = Math.min(end, FocusPolicy.nextMidnight(start, zone));
            sink.add(FocusPolicy.dayKey(start, zone), boundary - start);
            start = boundary;
        }
        lastElapsed = elapsed;
        lastWall = wall;
    }

    public void stop(long elapsed, long wall, TimeZone zone) {
        checkpoint(elapsed, wall, zone);
        running = false;
    }
}
