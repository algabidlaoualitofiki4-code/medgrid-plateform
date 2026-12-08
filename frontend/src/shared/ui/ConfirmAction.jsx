import { useEffect, useRef, useState } from 'react';

export function ConfirmAction({
  children,
  title = 'Confirmer cette action',
  detail,
  confirmLabel = 'Confirmer',
  busy = false,
  disabled = false,
  onConfirm,
  buttonClassName = 'ui-button ui-button-secondary',
  triggerLabel,
  triggerTitle,
}) {
  const [open, setOpen] = useState(false);
  const dialogRef = useRef(null);

  useEffect(() => {
    if (!open || !dialogRef.current || dialogRef.current.open) return;
    dialogRef.current.showModal();
  }, [open]);

  const confirm = async () => {
    await onConfirm();
    setOpen(false);
  };

  return (
    <>
      <button
        className={buttonClassName}
        type="button"
        aria-label={triggerLabel}
        title={triggerTitle}
        disabled={disabled || busy}
        onClick={() => setOpen(true)}
      >
        {children}
      </button>
      {open && (
        <dialog
          ref={dialogRef}
          className="confirm-dialog"
          aria-labelledby="confirm-title"
          onCancel={(event) => {
            event.preventDefault();
            if (!busy) setOpen(false);
          }}
          onClose={() => setOpen(false)}
        >
          <h2 id="confirm-title">{title}</h2>
          {detail && <p>{detail}</p>}
          <div className="clinical-actions">
            <button
              className="ui-button ui-button-secondary"
              type="button"
              disabled={busy}
              onClick={() => setOpen(false)}
            >
              Annuler
            </button>
            <button
              className="ui-button ui-button-primary"
              type="button"
              disabled={busy}
              onClick={() => void confirm()}
            >
              {busy ? 'En cours…' : confirmLabel}
            </button>
          </div>
        </dialog>
      )}
    </>
  );
}
