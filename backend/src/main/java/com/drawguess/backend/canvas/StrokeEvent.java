package com.drawguess.backend.canvas;

/**
 * One vector drawing event, as sent by the drawer's client and relayed
 * verbatim to everyone else in the room. x/y are normalized to [0, 1] --
 * fractions of the drawer's canvas width/height, not raw pixels -- so every
 * client can replay the same stroke correctly regardless of its own canvas
 * size or device pixel ratio.
 *
 * This is intentionally a thin vector event, not a bitmap frame: at ~30ms
 * throttle it's a handful of bytes per message instead of a full image, and
 * it's also exactly what gets appended to RoomState's stroke history (added
 * in Phase 4) to replay a room's canvas for a client that reconnects mid-round.
 */
public record StrokeEvent(
        double x,
        double y,
        StrokeType type,
        String color,
        double width
) {
    public enum StrokeType {
        START, DRAW, END
    }
}
