# DrawGuess

A multiplayer draw-and-guess game (skribbl.io-style), built as two separate
projects: a Spring Boot backend and a React frontend.

> **Status:** All four build phases are complete. Auth, rooms, real-time
> drawing, the full turn-based game loop, canvas replay on reconnect, and
> durable match history are all working end to end and covered by tests.

## Prerequisites

- Java 17+ (project targets 17; a Maven wrapper is included so you don't
  need Maven installed separately)
- Node.js 20+ and npm
- PostgreSQL 16 (via Docker, or a local install)
- Docker (optional, for the quickest Postgres setup)

## 1. Start PostgreSQL

**Option A -- Docker (recommended):**

```bash
docker compose up -d
```

This starts Postgres on `localhost:5432` with database `drawguess`,
user `drawguess`, password `drawguess` (see `docker-compose.yml`).

**Option B -- local install (e.g. via Homebrew):**

```bash
brew install postgresql@16
brew services start postgresql@16
createuser -s drawguess
psql -d postgres -c "ALTER USER drawguess WITH PASSWORD 'drawguess';"
createdb -O drawguess drawguess
```

## 2. Run the backend

```bash
cd backend
./mvnw spring-boot:run
```

The API starts on `http://localhost:8080`. On first run, Hibernate creates
the schema automatically (`spring.jpa.hibernate.ddl-auto=update`).

To run the test suite (uses an in-memory H2 database, no Postgres needed):

```bash
./mvnw test
```

### Configuration

All config lives in `backend/src/main/resources/application.yml`, with
sensible local defaults and env-var overrides for anything
environment-specific:

| Env var | Default | Purpose |
|---|---|---|
| `DB_USERNAME` / `DB_PASSWORD` / `DB_NAME` | `drawguess` | Postgres connection |
| `JWT_SECRET` | a dev-only placeholder | HMAC signing key for JWTs -- **override this in any real deployment** |
| `JWT_EXPIRATION_MS` | `86400000` (24h) | JWT lifetime |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173` | Allowed frontend origin(s), comma-separated |
| `ROUND_CHOOSING_SECONDS` | `15` | Time the drawer has to pick a word before it's auto-picked |
| `ROUND_DRAWING_SECONDS` | `80` | Time everyone else has to guess |
| `ROUND_END_SECONDS` | `5` | "The word was X" display before the next turn starts |

### Quick API smoke test

```bash
# Register
curl -X POST localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"alice","password":"password123"}'

# Login (grab the "token" from the response)
curl -X POST localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"alice","password":"password123"}'

# Create a room (authenticated)
curl -X POST localhost:8080/api/rooms -H "Authorization: Bearer <token>"

# List joinable rooms
curl localhost:8080/api/rooms -H "Authorization: Bearer <token>"

# Current snapshot of one room (status, roster, in-progress stroke history --
# what GamePage re-fetches on a hard refresh; see "Reconnect and replay" below)
curl localhost:8080/api/rooms/1 -H "Authorization: Bearer <token>"

# That room's completed rounds and guesses, straight from Postgres
curl localhost:8080/api/rooms/1/history -H "Authorization: Bearer <token>"
```

## 3. Run the frontend

```bash
cd frontend
npm install
npm run dev
```

Opens on `http://localhost:5173` (the backend's default CORS config expects
exactly this origin -- override `CORS_ALLOWED_ORIGINS` on the backend, or
`VITE_API_BASE_URL`/`VITE_WS_BASE_URL` on the frontend via a `.env.local`
copied from `.env.example`, if you need a different port).

Register three accounts in three browser windows (or profiles -- localStorage
is per-origin-per-browser-profile, not per-tab; 3 is the minimum room size).
Have one create a room and the other two join by its code, then have the
host click **Start game**. Each player takes a turn drawing: the drawer
privately gets 3 word options, everyone else sees a masked hint that fills
in a little as time runs low, and correct guesses (typos within one edit are
forgiven) score based on how fast they landed. After the third round, the
Game Over screen shows final scores plus a recap read back from Postgres.

To see reconnect/replay in action: mid-round, while a drawing is in
progress, hit refresh on a non-drawer's tab -- the canvas repopulates with
everything drawn so far instead of coming up blank.

## Architecture notes

- **Stateless JWT auth**: no server-side session store. Any instance can
  verify any token on its own, which is also what lets the WebSocket
  handshake authenticate the same way the REST API does (see
  `JwtHandshakeInterceptor`).
- **Two tiers of room state, on purpose**: who's currently in a room,
  scores, and the live round/word/timer/stroke-history state live in an
  in-memory `ConcurrentHashMap<roomId, RoomState>` (`RoomRegistry`) --
  that's the single piece that would move to Redis if this ever needed to
  run on more than one server instance (see the comment in `RoomRegistry`
  for why). `rounds`/`guesses` in Postgres hold the durable record of what
  actually happened, written by `MatchHistoryService` as a side effect of
  `GameService`'s state transitions, and readable independently of whether
  the in-memory room still exists (a server restart empties the lobby, but
  never touches history that's already been played).
- **STOMP over SockJS**: clients publish to `/app/**`, the server broadcasts
  on `/topic/**` via Spring's simple in-memory broker. `/queue/**` is also
  enabled on the broker -- easy to miss, but required for Spring's private
  per-user messaging (`convertAndSendToUser`, used for word options and
  action errors) to work at all; see the comment in `WebSocketConfig`. A
  multi-instance deployment would swap the simple broker for a STOMP relay
  (e.g. RabbitMQ) without any client-side changes.
- **Vector strokes, not bitmap frames**: a drawn stroke is a stream of
  `{x, y, type, color, width}` events (normalized to `[0, 1]` so any client's
  canvas size replays it correctly), not periodic image snapshots -- a few
  bytes per point instead of a full frame. The frontend throttles outgoing
  `DRAW` points to ~30ms apart (`STROKE_THROTTLE_MS`) since pointer devices
  fire far faster than that; `START`/`END` always send immediately so a
  remote client's canvas path never desyncs from the drawer's.
- **Drawer-gated strokes**: `CanvasController` only relays a stroke if the
  sender is both a room member and the room's current drawer while it's
  actually in `DRAWING` -- everyone else's strokes are silently dropped.
- **The server is the only clock**: `GameScheduler`'s `@Scheduled(fixedRate =
  1000)` tick drives every time-based transition (word-choice timeout,
  drawing timeout, round-end display) by comparing `Instant.now()` against a
  deadline stored on `RoundState`. The client never counts down on its own --
  it just renders the last `secondsRemaining` it was broadcast.
- **Word options are private, guesses are public**: the 3 word choices go
  only to the drawer via `/user/queue/wordOptions` (a per-session queue, not
  a `/topic/**` broadcast -- non-drawers must never see them). Guesses double
  as the room's chat: a wrong one shows up as a normal chat line so everyone
  can see what's been tried; a right one is announced without the guessed
  text, so players who haven't solved it yet can't read the answer off the
  chat log.
- **Typo tolerance, deliberately bounded**: guesses match case-insensitively
  and trimmed, plus edit-distance-1 fuzzy matching (`GuessMatcher`) -- but
  only for words 4+ letters long, since a 3-letter word like "cat" is one
  edit from several other real words ("cot", "car", "hat"); fuzzy-matching
  those would just accept wrong answers.
- **Reconnect and replay**: a hard refresh mid-round no longer loses the
  game. Browsers actually *persist* `history.state` across a same-tab
  reload, so React Router's router-state handoff from the lobby can still be
  present after a refresh -- just stale, frozen at join time before any
  strokes existed. GamePage always re-fetches the authoritative room
  snapshot (`GET /api/rooms/{id}`, including `RoomState`'s current stroke
  history) on mount and replaces that stale placeholder once it lands,
  rather than trusting "is there a `room` object at all" to mean "is it
  current." The router-state version is used only for an instant first
  paint while that fetch is in flight.
- **Persistence failures degrade, they don't cascade**: every
  `MatchHistoryService` call from `GameService` is wrapped in its own
  try/catch. A transient DB hiccup means that one round's history didn't get
  saved -- not a broken WebSocket message handler, not a stalled scheduler
  tick, not an interruption to the players actually in the room.

## Known limitations / next steps

Left out deliberately, to keep scope matched to a 4-phase build rather than
because they didn't come up:

- **No disconnect-aware turn handling.** A player who closes their tab
  mid-game stays in `RoomState.players` forever (nothing removes them), and
  if it's their turn to draw, the room just waits out the full choosing/
  drawing timers with no one there. Real handling needs a
  `SessionDisconnectEvent` listener, a policy for reassigning the host if
  they're the one who left, and a way to skip a drawer's turn without
  breaking the round-number bookkeeping.
- **In-memory room state doesn't survive a restart or scale past one
  instance.** `RoomRegistry` is a plain `ConcurrentHashMap`; every comment
  pointing at Redis in this codebase is the same underlying tradeoff.
- **`ddl-auto=update`, not migrations.** Convenient for a project this size;
  Flyway or Liquibase is the honest answer once schema changes need to be
  reviewed and rolled out like code.
- **JWT in `localStorage`, not an httpOnly cookie.** Simple, but readable by
  any script on the page. Closing that gap needs the backend to set/read
  the cookie and CSRF protection turned back on.
- **A fixed 60-word list**, not categories/difficulty tiers, and **no
  server-side rate limiting** on guesses or strokes beyond the drawer-only
  gate -- a client that ignores its own throttle can still spam the stroke
  endpoint (bounded only by `RoomState`'s defensive 20,000-event cap).

## Project layout

```
backend/    Spring Boot 3 API (Java 17, Maven)
frontend/   React + Vite + TypeScript client
```
