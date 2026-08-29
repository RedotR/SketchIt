import { useEffect, useRef, useState, type FormEvent } from 'react';
import type { ChatMessage } from '../api/types';
import './ChatPanel.css';

interface ChatPanelProps {
  messages: ChatMessage[];
  onSend: (text: string) => void;
  disabled: boolean;
  disabledPlaceholder: string;
}

export function ChatPanel({ messages, onSend, disabled, disabledPlaceholder }: ChatPanelProps) {
  const [draft, setDraft] = useState('');
  const logRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    logRef.current?.scrollTo({ top: logRef.current.scrollHeight });
  }, [messages]);

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    const trimmed = draft.trim();
    if (!trimmed) return;
    onSend(trimmed);
    setDraft('');
  };

  return (
    <div className="chat-panel">
      <div className="chat-log" ref={logRef}>
        {messages.map((msg, i) => (
          <p key={i} className={`chat-line chat-line-${msg.type.toLowerCase()}`}>
            {msg.type === 'CHAT' && (
              <>
                <span className="chat-username">{msg.username}:</span> {msg.text}
              </>
            )}
            {msg.type === 'CORRECT' && <>{msg.username} guessed the word!</>}
            {msg.type === 'SYSTEM' && <>{msg.text}</>}
          </p>
        ))}
      </div>
      <form className="chat-input-form" onSubmit={handleSubmit}>
        <input
          value={draft}
          onChange={(e) => setDraft(e.target.value)}
          placeholder={disabled ? disabledPlaceholder : 'Type your guess...'}
          disabled={disabled}
          maxLength={100}
        />
        <button type="submit" disabled={disabled || draft.trim().length === 0}>
          Send
        </button>
      </form>
    </div>
  );
}
