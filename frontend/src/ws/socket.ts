import { Client } from '@stomp/stompjs';
import SockJS from 'sockjs-client';

const WS_BASE_URL: string = import.meta.env.VITE_WS_BASE_URL ?? 'http://localhost:8080';

/**
 * Creates a not-yet-activated STOMP client for one room session.
 *
 * The JWT rides along as a `?token=` query param on the SockJS handshake URL
 * rather than an Authorization header -- SockJS's handshake is a plain HTTP
 * request the browser controls, so custom headers aren't an option. The
 * backend's JwtHandshakeInterceptor reads it from there and rejects the
 * upgrade outright (401) if it's missing or invalid, before any STOMP frame
 * is ever processed.
 */
export function createStompClient(token: string): Client {
  return new Client({
    webSocketFactory: () => new SockJS(`${WS_BASE_URL}/ws?token=${encodeURIComponent(token)}`),
    reconnectDelay: 3000,
    heartbeatIncoming: 10000,
    heartbeatOutgoing: 10000,
  });
}
