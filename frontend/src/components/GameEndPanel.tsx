import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { roomApi } from '../api/roomApi';
import type { PlayerDto, RoundHistoryEntry } from '../api/types';
import './GameEndPanel.css';

interface GameEndPanelProps {
  roomId: number;
  token: string;
  players: PlayerDto[];
}

export function GameEndPanel({ roomId, token, players }: GameEndPanelProps) {
  const navigate = useNavigate();
  const ranked = [...players].sort((a, b) => b.score - a.score);

  // The match-history recap is read straight from Postgres (see
  // MatchHistoryQueryService) rather than reconstructed from anything held
  // in memory during the game -- it's what proves the persistence actually
  // happened, not just live state that would look the same either way.
  const [history, setHistory] = useState<RoundHistoryEntry[] | null>(null);

  useEffect(() => {
    roomApi.getHistory(roomId, token).then(setHistory).catch(() => setHistory([]));
  }, [roomId, token]);

  return (
    <div className="game-end-panel">
      <h2>Game over!</h2>
      <ol className="game-end-ranking">
        {ranked.map((player, i) => (
          <li key={player.userId} className={i === 0 ? 'game-end-winner' : undefined}>
            <span className="game-end-rank">{i + 1}</span>
            <span className="game-end-name">{player.username}</span>
            <span className="game-end-score">{player.score} pts</span>
          </li>
        ))}
      </ol>

      {history && history.length > 0 && (
        <div className="game-end-history">
          <h3>Recap</h3>
          <ul>
            {history.map((round, i) => {
              const correctCount = round.guesses.filter((g) => g.wasCorrect).length;
              return (
                <li key={i}>
                  <span className="game-end-history-drawer">{round.drawerUsername}</span> drew{' '}
                  <span className="game-end-history-word">{round.word}</span>
                  {' -- '}
                  {correctCount} {correctCount === 1 ? 'guesser' : 'guessers'} got it
                </li>
              );
            })}
          </ul>
        </div>
      )}

      <button type="button" onClick={() => navigate('/lobby')}>
        Back to lobby
      </button>
    </div>
  );
}
