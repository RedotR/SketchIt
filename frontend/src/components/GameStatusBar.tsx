import type { RoomStateMessage } from '../api/types';
import './GameStatusBar.css';

interface GameStatusBarProps {
  roundState: RoomStateMessage;
  isDrawer: boolean;
  /** The word the drawer themself picked -- the server's state broadcast
   *  only ever carries the masked hint, even back to the drawer, so the
   *  client has to remember its own choice to show it unmasked. */
  ownChosenWord: string | null;
}

export function GameStatusBar({ roundState, isDrawer, ownChosenWord }: GameStatusBarProps) {
  const { status, roundNumber, totalRounds, drawerUsername, maskedWord, revealedWord, secondsRemaining } = roundState;

  let headline: string;
  if (status === 'CHOOSING_WORD') {
    headline = isDrawer ? 'Pick a word to draw' : `${drawerUsername} is choosing a word...`;
  } else if (status === 'DRAWING') {
    headline = isDrawer && drawerUsername ? `You're drawing: ${(ownChosenWord ?? '').toUpperCase()}` : "Guess the word!";
  } else if (status === 'ROUND_END') {
    headline = `The word was: ${revealedWord ?? ''}`;
  } else {
    headline = '';
  }

  return (
    <div className="game-status-bar">
      <div className="game-status-round">
        {roundNumber && totalRounds ? `Round ${roundNumber} / ${totalRounds}` : null}
      </div>
      <div className="game-status-headline">{headline}</div>
      {status === 'DRAWING' && !isDrawer && <div className="game-status-hint">{maskedWord}</div>}
      {secondsRemaining !== null && <div className="game-status-timer">{secondsRemaining}s</div>}
    </div>
  );
}
