import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, Navigate, useLocation, useParams } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import { useRoomSocket } from '../hooks/useRoomSocket';
import { roomApi } from '../api/roomApi';
import { ApiError } from '../api/client';
import { DrawCanvas, type DrawCanvasHandle } from '../components/DrawCanvas';
import { Toolbar } from '../components/Toolbar';
import { PlayerList } from '../components/PlayerList';
import { GameStatusBar } from '../components/GameStatusBar';
import { WordChoiceModal } from '../components/WordChoiceModal';
import { ChatPanel } from '../components/ChatPanel';
import { GameEndPanel } from '../components/GameEndPanel';
import { COLOR_PALETTE, MIN_PLAYERS_TO_START } from '../constants';
import type { ChatMessage, PlayerDto, RoomResponse, RoomStateMessage, RoomStatus, StrokeEvent } from '../api/types';
import './GamePage.css';

export function GamePage() {
  const { roomId } = useParams<{ roomId: string }>();
  const location = useLocation();
  const { auth } = useAuth();

  // Router state (handed off by whichever LobbyPage action navigated here)
  // is used only as an instant first-paint placeholder -- browsers persist
  // history.state across a same-tab reload, so it can still be *present*
  // after a hard refresh, just stale (frozen at join time, before any
  // strokes existed). The effect below always fetches the authoritative
  // current state from GET /api/rooms/{id} on mount and replaces it, so a
  // refresh mid-round gets the real in-progress stroke history to replay --
  // not an empty one that happens to still be sitting in history state.
  const routerStateRoom = (location.state as { room?: RoomResponse } | null)?.room ?? null;

  const [room, setRoom] = useState<RoomResponse | null>(routerStateRoom);
  // True once the authoritative fetch below has resolved (or failed) --
  // distinct from `room` being non-null, since a stale router-state
  // placeholder already makes `room` non-null before that happens.
  const [roomLoaded, setRoomLoaded] = useState(false);
  const [loadError, setLoadError] = useState<string | null>(null);

  const canvasRef = useRef<DrawCanvasHandle>(null);
  const [color, setColor] = useState<string>(COLOR_PALETTE[0]);
  const [brushWidth, setBrushWidth] = useState(4);

  const [roomStatus, setRoomStatus] = useState<RoomStatus>(routerStateRoom?.status ?? 'WAITING');
  const [players, setPlayers] = useState<PlayerDto[]>(routerStateRoom?.players ?? []);
  const [roundState, setRoundState] = useState<RoomStateMessage | null>(null);
  const [chatLog, setChatLog] = useState<ChatMessage[]>([]);
  const [wordOptions, setWordOptions] = useState<string[] | null>(null);
  // The server's state broadcast only ever carries the masked hint, even
  // back to the drawer -- the drawer's client has to remember which of the
  // 3 options it picked itself to display the real word to just them.
  const [ownChosenWord, setOwnChosenWord] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  useEffect(() => {
    if (!auth || !roomId) return;
    let cancelled = false;

    roomApi
      .getRoom(Number(roomId), auth.token)
      .then((fetched) => {
        if (cancelled) return;
        setRoom(fetched);
        setRoomStatus(fetched.status);
        setPlayers(fetched.players);
      })
      .catch((err) => {
        if (cancelled) return;
        // Only fatal if there's no placeholder to fall back on -- otherwise
        // keep showing what router state already gave us.
        if (!routerStateRoom) {
          setLoadError(err instanceof ApiError ? err.message : 'This room could not be found.');
        }
      })
      .finally(() => {
        if (!cancelled) setRoomLoaded(true);
      });

    return () => {
      cancelled = true;
    };
    // Intentionally runs once per room id, not on every render:
    // routerStateRoom is a one-time snapshot from navigation, not something
    // that should re-trigger this fetch if it were in the dependency array.
  }, [auth, roomId]);

  const handleRemoteStroke = useCallback((event: StrokeEvent) => {
    canvasRef.current?.applyStroke(event);
  }, []);

  const handleRoomState = useCallback((state: RoomStateMessage) => {
    setRoundState(state);
    setRoomStatus(state.status);
    if (state.status !== 'CHOOSING_WORD') {
      setWordOptions(null);
    }
  }, []);

  const handleChat = useCallback((message: ChatMessage) => {
    setChatLog((prev) => [...prev.slice(-49), message]);
  }, []);

  const handleScores = useCallback((updated: PlayerDto[]) => setPlayers(updated), []);
  const handleWordOptions = useCallback((options: string[]) => setWordOptions(options), []);
  const handleError = useCallback((message: string) => setActionError(message), []);

  const { connected, sendStroke, sendStartGame, sendChooseWord, sendGuess } = useRoomSocket(
    Number(roomId),
    auth?.token ?? '',
    {
      onCanvasStroke: handleRemoteStroke,
      onRoomState: handleRoomState,
      onChat: handleChat,
      onScores: handleScores,
      onWordOptions: handleWordOptions,
      onError: handleError,
    },
  );

  // A new round means a fresh canvas and a stale "word I picked" for the
  // previous drawer -- both reset exactly once per round change. The very
  // first time this fires for a mount (previousRoundNumberRef still null),
  // replay whatever stroke history came with the room instead of just
  // clearing -- non-empty only on a reconnect mid-round; a genuinely new
  // round has none, so replaying an empty list is the same as clearing.
  const previousRoundNumberRef = useRef<number | null>(null);
  const hasReplayedHistoryRef = useRef(false);
  useEffect(() => {
    const currentRoundNumber = roundState?.roundNumber ?? null;
    if (currentRoundNumber === null || currentRoundNumber === previousRoundNumberRef.current) {
      return;
    }
    // The WS state broadcast can win a race against the REST bootstrap
    // fetch -- wait for the fetch to actually resolve (not just for `room`
    // to be non-null, since a stale router-state placeholder already makes
    // it non-null) so the "replay once" flag below isn't consumed against
    // an empty/stale strokeHistory. previousRoundNumberRef stays untouched
    // while waiting, so this effect retries once the fetch completes.
    if (!roomLoaded) {
      return;
    }

    canvasRef.current?.clear();
    if (!hasReplayedHistoryRef.current) {
      hasReplayedHistoryRef.current = true;
      room?.strokeHistory.forEach((event) => canvasRef.current?.applyStroke(event));
    }
    setOwnChosenWord(null);
    previousRoundNumberRef.current = currentRoundNumber;
  }, [roundState?.roundNumber, roomLoaded, room]);

  useEffect(() => {
    if (!actionError) return;
    const timer = setTimeout(() => setActionError(null), 4000);
    return () => clearTimeout(timer);
  }, [actionError]);

  if (!auth) {
    return <Navigate to="/lobby" replace />;
  }

  if (loadError) {
    return (
      <div className="game-page-status">
        <p>{loadError}</p>
        <Link to="/lobby">Back to lobby</Link>
      </div>
    );
  }

  if (!room) {
    return <div className="game-page-status">Loading room...</div>;
  }

  const self = players.find((p) => p.userId === auth.userId);
  const isHost = self?.host ?? false;
  const isDrawer = roundState?.drawerUserId === auth.userId;

  const handleChooseWord = (word: string) => {
    sendChooseWord(word);
    setOwnChosenWord(word);
    setWordOptions(null);
  };

  return (
    <div className="game-page">
      <aside className="game-sidebar">
        <h2>Room {room.code}</h2>
        <p className="game-connection-status">{connected ? 'Connected' : 'Connecting...'}</p>
        <PlayerList players={players} selfUserId={auth.userId} />
        {roomStatus === 'WAITING' && isHost && (
          <button
            type="button"
            className="game-start-button"
            onClick={sendStartGame}
            disabled={players.length < MIN_PLAYERS_TO_START}
          >
            {players.length < MIN_PLAYERS_TO_START
              ? `Need ${MIN_PLAYERS_TO_START - players.length} more player${MIN_PLAYERS_TO_START - players.length === 1 ? '' : 's'}`
              : 'Start game'}
          </button>
        )}
      </aside>

      <main className="game-main">
        {roomStatus === 'WAITING' && (
          <div className="game-waiting-panel">
            <p>{isHost ? 'Start the game once enough players have joined.' : 'Waiting for the host to start the game...'}</p>
          </div>
        )}

        {roomStatus === 'GAME_END' && <GameEndPanel roomId={room.id} token={auth.token} players={players} />}

        {roomStatus !== 'WAITING' && roomStatus !== 'GAME_END' && roundState && (
          <>
            <GameStatusBar roundState={roundState} isDrawer={isDrawer} ownChosenWord={ownChosenWord} />
            <Toolbar
              color={color}
              onColorChange={setColor}
              brushWidth={brushWidth}
              onBrushWidthChange={setBrushWidth}
              disabled={!isDrawer}
            />
            <DrawCanvas ref={canvasRef} color={color} brushWidth={brushWidth} onLocalStroke={sendStroke} disabled={!isDrawer} />
            <ChatPanel
              messages={chatLog}
              onSend={sendGuess}
              disabled={isDrawer || roomStatus !== 'DRAWING'}
              disabledPlaceholder={isDrawer ? "You're drawing!" : 'Guessing opens once drawing starts'}
            />
          </>
        )}
      </main>

      {wordOptions && isDrawer && roomStatus === 'CHOOSING_WORD' && (
        <WordChoiceModal options={wordOptions} secondsRemaining={roundState?.secondsRemaining ?? null} onChoose={handleChooseWord} />
      )}

      {actionError && (
        <button type="button" className="game-action-error" onClick={() => setActionError(null)}>
          {actionError}
        </button>
      )}
    </div>
  );
}
