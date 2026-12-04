import { useEffect, useRef } from 'react'

// A confirmation shown inside the page (see useConfirm.js). Escape or Cancel answer "no"; the
// Cancel button has the focus, so pressing Enter by mistake does not delete anything.
export default function ConfirmDialog({ request, onAnswer }) {
  const dialogRef = useRef(null)

  useEffect(() => {
    const dialog = dialogRef.current
    if (request && !dialog.open) {
      dialog.showModal()
    } else if (!request && dialog.open) {
      dialog.close()
    }
  }, [request])

  function handleCancel(event) {
    event.preventDefault()
    onAnswer(false)
  }

  return (
    <dialog
      ref={dialogRef}
      className="modal"
      aria-labelledby="confirm-title"
      aria-describedby="confirm-message"
      onCancel={handleCancel}
    >
      {request && (
        <>
          <h2 id="confirm-title">{request.title}</h2>
          <p id="confirm-message">{request.message}</p>
          <div className="actions modal-actions">
            <button type="button" className="btn-secondary" onClick={() => onAnswer(false)} autoFocus>
              Cancel
            </button>
            <button type="button" className={request.danger === false ? '' : 'btn-danger'} onClick={() => onAnswer(true)}>
              {request.confirmLabel ?? 'Delete'}
            </button>
          </div>
        </>
      )}
    </dialog>
  )
}
