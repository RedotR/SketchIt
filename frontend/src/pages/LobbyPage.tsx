import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import { roomApi } from '../api/roomApi';
import { ApiError } from '../api/client';
import type { RoomResponse } from '../api/types';
import './LobbyPage.css';

// The join endpoint (POST /api/rooms/{id}/join) takes a numeric room id, but
// players think in terms of the short code a friend gave them. Resolving
// code -> id is done client-side against the same public "waiting rooms"
// list the lobby already shows, rather than adding a lookup-by-code endpoint
// to the REST API for a purely cosmetic identifier.
function findRoomByCode(rooms: RoomResponse[], code: string): RoomResponse | undefined {
  const normalized = code.trim().toUpperCase();
  return rooms.find((room) => room.code === normalized);
}

export function LobbyPage() {
  const { auth, logout } = useAuth();
  const navigate = useNavigate();
  const token = auth!.token;

  const [rooms, setRooms] = useState<RoomResponse[]>([]);
  const [joinCode, setJoinCode] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const refreshRooms = useCallback(async () => {
    try {
      setRooms(await roomApi.listRooms(token));
    } catch {
      // A failed background poll shouldn't blank out a list the player is
      // already looking at -- just leave the last known-good list in place.
    }
  }, [token]);

  useEffect(() => {
    refreshRooms();
    // Simple polling for now. Phase 3 introduces per-room live state
    // broadcasts (/topic/room/{id}/state); a lobby-wide "rooms changed" feed
    // is a reasonable follow-up but isn't needed for Phase 2's scope.
    const interval = setInterval(refreshRooms, 3000);
    return () => clearInterval(interval);
  }, [refreshRooms]);

  const enterRoom = (room: RoomResponse) => {
    navigate(`/rooms/${room.id}`, { state: { room } });
  };

  const withBusyGuard = async (action: () => Promise<void>) => {
    setBusy(true);
    setError(null);
    try {
      await action();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Something went wrong. Please try again.');
    } finally {
      setBusy(false);
    }
  };

  const handleCreate = () =>
    withBusyGuard(async () => {
      enterRoom(await roomApi.createRoom(token));
    });

  const handleJoinByCode = (e: FormEvent) => {
    e.preventDefault();
    withBusyGuard(async () => {
      const latest = await roomApi.listRooms(token);
      const match = findRoomByCode(latest, joinCode);
      if (!match) {
        throw new ApiError(404, `No open room with code "${joinCode.trim().toUpperCase()}"`);
      }
      enterRoom(await roomApi.joinRoom(match.id, token));
    });
  };

  const handleJoinFromList = (room: RoomResponse) =>
    withBusyGuard(async () => {
      enterRoom(await roomApi.joinRoom(room.id, token));
    });

  return (
    <div className="lobby-page">
      <header className="lobby-header">
        <h1>DrawGuess</h1>
        <div className="lobby-user">
          <span>{auth!.username}</span>
          <button type="button" onClick={logout}>
            Log out
          </button>
        </div>
      </header>

      <div className="lobby-actions">
        <button type="button" className="lobby-create" onClick={handleCreate} disabled={busy}>
          Create room
        </button>

        <form className="lobby-join-form" onSubmit={handleJoinByCode}>
          <input
            value={joinCode}
            onChange={(e) => setJoinCode(e.target.value)}
            placeholder="Room code"
            maxLength={6}
          />
          <button type="submit" disabled={busy || joinCode.trim().length === 0}>
            Join by code
          </button>
        </form>
      </div>

      {error && <p className="lobby-error">{error}</p>}

      <section>
        <h2>Open rooms</h2>
        {rooms.length === 0 ? (
          <p className="lobby-empty">No open rooms right now -- create one to get started.</p>
        ) : (
          <ul className="lobby-room-list">
            {rooms.map((room) => (
              <li key={room.id} className="lobby-room-item">
                <span className="lobby-room-code">{room.code}</span>
                <span className="lobby-room-count">
                  {room.playerCount}/{room.maxPlayers} players
                </span>
                <button
                  type="button"
                  onClick={() => handleJoinFromList(room)}
                  disabled={busy || room.playerCount >= room.maxPlayers}
                >
                  Join
                </button>
              </li>
            ))}
          </ul>
        )}
      </section>
    </div>
  );
}
