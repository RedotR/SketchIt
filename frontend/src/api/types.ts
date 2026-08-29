// Mirrors the backend's DTOs (com.drawguess.backend.auth.dto / room.dto)
// field-for-field, since they cross the wire as JSON with matching shapes.

export interface AuthResponse {
  token: string;
  userId: number;
  username: string;
}

export type RoomStatus = 'WAITING' | 'CHOOSING_WORD' | 'DRAWING' | 'ROUND_END' | 'GAME_END';

export interface PlayerDto {
  userId: number;
  username: string;
  score: number;
  host: boolean;
}

export interface RoomResponse {
  id: number;
  code: string;
  status: RoomStatus;
  playerCount: number;
  maxPlayers: number;
  players: PlayerDto[];
  // Empty outside an active round; non-empty when a room is fetched (see
  // roomApi.getRoom) mid-DRAWING, e.g. after a hard refresh -- replayed onto
  // the canvas instead of leaving it blank. See GamePage's replay effect.
  strokeHistory: StrokeEvent[];
}

// Mirrors com.drawguess.backend.canvas.StrokeEvent.
export type StrokeType = 'START' | 'DRAW' | 'END';

export interface StrokeEvent {
  x: number;
  y: number;
  type: StrokeType;
  color: string;
  width: number;
}

// Mirrors com.drawguess.backend.game.dto.RoomStateMessage. Fields are only
// meaningful for certain statuses -- see the backend record's doc comment.
export interface RoomStateMessage {
  status: RoomStatus;
  roundNumber: number | null;
  totalRounds: number | null;
  drawerUserId: number | null;
  drawerUsername: string | null;
  maskedWord: string | null;
  revealedWord: string | null;
  secondsRemaining: number | null;
}

// Mirrors com.drawguess.backend.game.dto.ChatMessage.
export type ChatMessageType = 'CHAT' | 'CORRECT' | 'SYSTEM';

export interface ChatMessage {
  type: ChatMessageType;
  username: string | null;
  text: string | null;
  sentAt: string; // ISO instant
}

// Mirrors com.drawguess.backend.round.dto.{Round,Guess}HistoryDto.
export interface GuessHistoryEntry {
  username: string;
  wasCorrect: boolean;
  pointsAwarded: number;
  guessedAt: string;
}

export interface RoundHistoryEntry {
  drawerUsername: string;
  word: string;
  startedAt: string;
  endedAt: string | null;
  guesses: GuessHistoryEntry[];
}
