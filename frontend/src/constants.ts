// Fixed internal drawing resolution. Stroke coordinates are normalized to
// [0, 1] over this size before being sent (see StrokeEvent / DrawCanvas), so
// every client replays the same picture regardless of its own screen size.
export const CANVAS_WIDTH = 800;
export const CANVAS_HEIGHT = 600;

// Minimum time between outgoing 'DRAW' stroke messages. Pointer devices can
// fire pointermove far faster than any player needs to see (100+ Hz on some
// trackpads) -- sending every event would multiply network/broker load for
// no visible benefit. START/END always send immediately regardless of this.
export const STROKE_THROTTLE_MS = 30;

export const COLOR_PALETTE = [
  '#1f2430', '#dc2626', '#ea580c', '#eab308',
  '#16a34a', '#0891b2', '#4f46e5', '#a855f7',
  '#ec4899', '#ffffff',
];

export const BRUSH_WIDTHS = [2, 4, 8, 16];

// Mirrors the backend's app.room.min-players default (application.yml).
// There's no REST endpoint exposing server config, so this just needs to
// stay in sync by hand -- worth a shared /api/config endpoint if it ever
// needs to be configurable per-deployment.
export const MIN_PLAYERS_TO_START = 3;
