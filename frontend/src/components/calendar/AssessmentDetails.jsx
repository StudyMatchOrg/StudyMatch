import { useEffect, useRef } from 'react'
import { formatLong, timeRange } from './calendarDates.js'
import { colorClass } from './eventStyle.js'

// The details of an assessment, with Edit and Delete when the user may change it.
export default function AssessmentDetails({ event, onEdit, onDelete, onClose }) {
  const dialogRef = useRef(null)

  useEffect(() => {
    dialogRef.current.showModal()
  }, [])

  return (
    <dialog
      ref={dialogRef}
      className="modal"
      aria-labelledby="assessment-details-title"
      onCancel={(cancelEvent) => {
        cancelEvent.preventDefault()
        onClose()
      }}
    >
      <h2 id="assessment-details-title">
        <span className={`cal-swatch ${colorClass(event.courseUnit.id)}`} aria-hidden="true" /> {event.title}
      </h2>
      <dl className="cal-details">
        <dt>Course unit</dt>
        <dd>
          {event.courseUnit.code} – {event.courseUnit.name}
        </dd>
        <dt>Degree</dt>
        <dd>
          {event.degree.code} – {event.degree.name}
        </dd>
        <dt>When</dt>
        <dd>
          {formatLong(event.date)}, {timeRange(event)} {event.past && <span className="badge">Past</span>}
        </dd>
        {event.description && (
          <>
            <dt>Description</dt>
            <dd className="cal-description">{event.description}</dd>
          </>
        )}
        {event.createdBy && (
          <>
            <dt>Scheduled by</dt>
            <dd>{event.createdBy}</dd>
          </>
        )}
      </dl>
      <div className="actions modal-actions">
        {event.canEdit && (
          <>
            <button type="button" className="btn-danger" onClick={() => onDelete(event)}>
              Delete
            </button>
            <button type="button" className="btn-secondary" onClick={() => onEdit(event)}>
              Edit
            </button>
          </>
        )}
        <button type="button" onClick={onClose} autoFocus>
          Close
        </button>
      </div>
    </dialog>
  )
}
