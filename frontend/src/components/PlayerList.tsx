import type { PlayerDto } from '../api/types';
import './PlayerList.css';

interface PlayerListProps {
  players: PlayerDto[];
  selfUserId: number;
}

export function PlayerList({ players, selfUserId }: PlayerListProps) {
  return (
    <ul className="player-list">
      {players.map((player) => (
        <li key={player.userId} className="player-list-item">
          <span className="player-list-name">
            {player.username}
            {player.host && <span className="player-list-badge">host</span>}
            {player.userId === selfUserId && <span className="player-list-badge">you</span>}
          </span>
          <span className="player-list-score">{player.score}</span>
        </li>
      ))}
    </ul>
  );
}
