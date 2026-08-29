import { api } from './client';
import type { RoomResponse, RoundHistoryEntry } from './types';

export const roomApi = {
  createRoom: (token: string): Promise<RoomResponse> => api.post<RoomResponse>('/api/rooms', undefined, token),

  listRooms: (token: string): Promise<RoomResponse[]> => api.get<RoomResponse[]>('/api/rooms', token),

  joinRoom: (roomId: number, token: string): Promise<RoomResponse> =>
    api.post<RoomResponse>(`/api/rooms/${roomId}/join`, undefined, token),

  // Bootstraps GamePage when there's no router state to fall back on (a
  // hard refresh mid-game) -- returns the current roster/status plus the
  // in-progress stroke history to replay onto the canvas.
  getRoom: (roomId: number, token: string): Promise<RoomResponse> =>
    api.get<RoomResponse>(`/api/rooms/${roomId}`, token),

  getHistory: (roomId: number, token: string): Promise<RoundHistoryEntry[]> =>
    api.get<RoundHistoryEntry[]>(`/api/rooms/${roomId}/history`, token),
};
