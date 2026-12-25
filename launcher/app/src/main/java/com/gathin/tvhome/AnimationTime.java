package com.gathin.tvhome;

/** A frame clock which stops when Home is covered. Accessed on the UI thread
 * except for the worker reading elapsed while its single frame is in flight. */
final class AnimationTime {
    long elapsed;
    private long last = -1;

    void advance(long now) {
        if (last >= 0) elapsed += now - last;
        last = now;
    }

    void pause() {
        last = -1;
    }
}
