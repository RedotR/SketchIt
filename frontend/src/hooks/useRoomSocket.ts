import { useCallback, useEffect, useRef, useState } from 'react';
import type { IMessage } from '@stomp/stompjs';
import { createStompClient } from '../ws/socket';
import { STROKE_THROTTLE_MS } from '../constants';
import type { ChatMessage, PlayerDto, RoomStateMessage, StrokeEvent } from '../api/types';

export interface RoomSocketHandlers {
  onCanvasStroke: (event: StrokeEvent) => void;
  onRoomState: (state: RoomStateMessage) => void;
  onChat: (message: ChatMessage) => void;
  onScores: (players: PlayerDto[]) => void;
  onWordOptions: (options: string[]) => void;
  onError: (message: string) => void;
}

/**
 * Owns the single STOMP connection for one room and fans every inbound
 * channel out to the caller's handlers: the public /topic/room/{id}/*
 * broadcasts (canvas, state, chat, scores) plus this connection's own
 * private /user/queue/* channels (word options, action errors). One
 * connection per room rather than one per channel -- there's no reason to
 * pay for five WebSocket handshakes when one STOMP session multiplexes all
 * of it.
 */
export function useRoomSocket(roomId: number, token: string, handlers: RoomSocketHandlers) {
  const [connected, setConnected] = useState(false);
  const clientRef = useRef<ReturnType<typeof createStompClient> | null>(null);
  const lastStrokeSentAtRef = useRef(0);

  // See the equivalent comment in the Phase 2 version of this hook: keeping
  // the latest handlers in a ref means a parent re-render that recreates
  // the `handlers` object doesn't tear down and reopen the socket.
  const handlersRef = useRef(handlers);
  handlersRef.current = handlers;

  useEffect(() => {
    const client = createStompClient(token);
    clientRef.current = client;

    client.onConnect = () => {
      setConnected(true);

      client.subscribe(`/topic/room/${roomId}/canvas`, (message: IMessage) => {
        handlersRef.current.onCanvasStroke(JSON.parse(message.body) as StrokeEvent);
      });
      client.subscribe(`/topic/room/${roomId}/state`, (message: IMessage) => {
        handlersRef.current.onRoomState(JSON.parse(message.body) as RoomStateMessage);
      });
      client.subscribe(`/topic/room/${roomId}/chat`, (message: IMessage) => {
        handlersRef.current.onChat(JSON.parse(message.body) as ChatMessage);
      });
      client.subscribe(`/topic/room/${roomId}/scores`, (message: IMessage) => {
        handlersRef.current.onScores(JSON.parse(message.body) as PlayerDto[]);
      });
      // Private to this connection -- only the current drawer's session
      // ever receives a wordOptions message (see backend's GameService).
      client.subscribe('/user/queue/wordOptions', (message: IMessage) => {
        handlersRef.current.onWordOptions((JSON.parse(message.body) as { options: string[] }).options);
      });
      client.subscribe('/user/queue/errors', (message: IMessage) => {
        handlersRef.current.onError((JSON.parse(message.body) as { message: string }).message);
      });
    };

    client.onWebSocketClose = () => setConnected(false);

    client.activate();

    return () => {
      client.deactivate();
      clientRef.current = null;
      setConnected(false);
    };
  }, [roomId, token]);

  const sendStroke = useCallback(
    (event: StrokeEvent) => {
      const client = clientRef.current;
      if (!client?.connected) return;

      // START/END must never be dropped or a remote canvas's path desyncs
      // from the drawer's; only intermediate DRAW points are throttled.
      if (event.type === 'DRAW') {
        const now = Date.now();
        if (now - lastStrokeSentAtRef.current < STROKE_THROTTLE_MS) {
          return;
        }
        lastStrokeSentAtRef.current = now;
      }

      client.publish({ destination: `/app/room/${roomId}/stroke`, body: JSON.stringify(event) });
    },
    [roomId],
  );

  const sendStartGame = useCallback(() => {
    clientRef.current?.publish({ destination: `/app/room/${roomId}/start` });
  }, [roomId]);

  const sendChooseWord = useCallback(
    (word: string) => {
      clientRef.current?.publish({
        destination: `/app/room/${roomId}/chooseWord`,
        body: JSON.stringify({ word }),
      });
    },
    [roomId],
  );

  const sendGuess = useCallback(
    (text: string) => {
      clientRef.current?.publish({
        destination: `/app/room/${roomId}/guess`,
        body: JSON.stringify({ text }),
      });
    },
    [roomId],
  );

  return { connected, sendStroke, sendStartGame, sendChooseWord, sendGuess };
}
