import './WordChoiceModal.css';

interface WordChoiceModalProps {
  options: string[];
  secondsRemaining: number | null;
  onChoose: (word: string) => void;
}

export function WordChoiceModal({ options, secondsRemaining, onChoose }: WordChoiceModalProps) {
  return (
    <div className="word-modal-backdrop">
      <div className="word-modal">
        <h3>Choose a word to draw</h3>
        {secondsRemaining !== null && <p className="word-modal-timer">{secondsRemaining}s to choose</p>}
        <div className="word-modal-options">
          {options.map((word) => (
            <button key={word} type="button" onClick={() => onChoose(word)}>
              {word}
            </button>
          ))}
        </div>
      </div>
    </div>
  );
}
