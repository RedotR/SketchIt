import { forwardRef, useImperativeHandle, useRef, type PointerEvent } from 'react';
import { CANVAS_HEIGHT, CANVAS_WIDTH } from '../constants';
import type { StrokeEvent, StrokeType } from '../api/types';
import './DrawCanvas.css';

export interface DrawCanvasHandle {
  /** Renders one stroke event -- local or remote -- onto this canvas. */
  applyStroke: (event: StrokeEvent) => void;
  /** Wipes the canvas -- called when a new round starts (see GamePage). */
  clear: () => void;
}

interface DrawCanvasProps {
  color: string;
  brushWidth: number;
  /** Fired for every local pointer-driven stroke event, unthrottled -- the
   *  caller (useCanvasSocket) decides what actually goes over the wire. */
  onLocalStroke: (event: StrokeEvent) => void;
  disabled?: boolean;
}

export const DrawCanvas = forwardRef<DrawCanvasHandle, DrawCanvasProps>(function DrawCanvas(
  { color, brushWidth, onLocalStroke, disabled = false },
  ref,
) {
  const canvasRef = useRef<HTMLCanvasElement>(null);
  const isDrawingRef = useRef(false);

  const applyStroke = (event: StrokeEvent) => {
    const canvas = canvasRef.current;
    const ctx = canvas?.getContext('2d');
    if (!canvas || !ctx) return;

    // Coordinates arrive normalized to [0, 1] -- scale to this canvas's own
    // backing resolution so every client renders the same picture regardless
    // of who drew it or how big their canvas is.
    const x = event.x * canvas.width;
    const y = event.y * canvas.height;

    if (event.type === 'START') {
      ctx.beginPath();
      ctx.strokeStyle = event.color;
      ctx.lineWidth = event.width;
      ctx.lineCap = 'round';
      ctx.lineJoin = 'round';
      ctx.moveTo(x, y);
    } else if (event.type === 'DRAW') {
      ctx.lineTo(x, y);
      ctx.stroke();
    }
    // END carries no drawing work -- it only closes the logical stroke on
    // the sender's side (see handlePointerUp).
  };

  useImperativeHandle(ref, () => ({
    applyStroke,
    clear: () => {
      const canvas = canvasRef.current;
      const ctx = canvas?.getContext('2d');
      if (canvas && ctx) ctx.clearRect(0, 0, canvas.width, canvas.height);
    },
  }));

  const emit = (type: StrokeType, e: PointerEvent<HTMLCanvasElement>) => {
    const canvas = canvasRef.current;
    if (!canvas) return;

    const rect = canvas.getBoundingClientRect();
    const event: StrokeEvent = {
      x: (e.clientX - rect.left) / rect.width,
      y: (e.clientY - rect.top) / rect.height,
      type,
      color,
      width: brushWidth,
    };

    applyStroke(event); // render locally immediately -- never throttled
    onLocalStroke(event); // hand off for (possibly throttled) network send
  };

  const handlePointerDown = (e: PointerEvent<HTMLCanvasElement>) => {
    if (disabled) return;
    e.currentTarget.setPointerCapture(e.pointerId);
    isDrawingRef.current = true;
    emit('START', e);
  };

  const handlePointerMove = (e: PointerEvent<HTMLCanvasElement>) => {
    if (!isDrawingRef.current) return;
    emit('DRAW', e);
  };

  const handlePointerUp = (e: PointerEvent<HTMLCanvasElement>) => {
    if (!isDrawingRef.current) return;
    isDrawingRef.current = false;
    emit('END', e);
  };

  return (
    <canvas
      ref={canvasRef}
      width={CANVAS_WIDTH}
      height={CANVAS_HEIGHT}
      className="draw-canvas"
      style={{ cursor: disabled ? 'default' : 'crosshair' }}
      onPointerDown={handlePointerDown}
      onPointerMove={handlePointerMove}
      onPointerUp={handlePointerUp}
      onPointerLeave={handlePointerUp}
      onPointerCancel={handlePointerUp}
    />
  );
});
