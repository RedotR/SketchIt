import { BRUSH_WIDTHS, COLOR_PALETTE } from '../constants';
import './Toolbar.css';

interface ToolbarProps {
  color: string;
  onColorChange: (color: string) => void;
  brushWidth: number;
  onBrushWidthChange: (width: number) => void;
  disabled?: boolean;
}

// No manual "Clear" button: the canvas already clears itself automatically
// at the start of every round (see GamePage's round-change effect), driven
// by the server's round-number broadcast rather than a client-only action --
// a manual per-client clear would desync from everyone else's canvas, since
// there's no broadcast message for "someone cleared the canvas."
export function Toolbar({ color, onColorChange, brushWidth, onBrushWidthChange, disabled }: ToolbarProps) {
  return (
    <div className="toolbar" aria-disabled={disabled}>
      <div className="toolbar-swatches">
        {COLOR_PALETTE.map((swatch) => (
          <button
            key={swatch}
            type="button"
            className={`toolbar-swatch${swatch === color ? ' selected' : ''}`}
            style={{ background: swatch }}
            aria-label={`Color ${swatch}`}
            disabled={disabled}
            onClick={() => onColorChange(swatch)}
          />
        ))}
      </div>
      <div className="toolbar-widths">
        {BRUSH_WIDTHS.map((width) => (
          <button
            key={width}
            type="button"
            className={`toolbar-width${width === brushWidth ? ' selected' : ''}`}
            disabled={disabled}
            onClick={() => onBrushWidthChange(width)}
          >
            <span style={{ width, height: width }} />
          </button>
        ))}
      </div>
    </div>
  );
}
