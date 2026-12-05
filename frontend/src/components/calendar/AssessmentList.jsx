import { formatShort, timeRange } from './calendarDates.js'
import { colorClass } from './eventStyle.js'

// A compact list of assessments (upcoming ones or the history). Each one opens its details.
export default function AssessmentList({ events, emptyText, onOpen }) {
  if (events.length === 0) {
    return <p className="muted small">{emptyText}</p>
  }
  return (
    <ul className="cal-list">
      {events.map((event) => (
        <li key={event.id}>
          <button type="button" className={`cal-list-item${event.past ? ' past' : ''}`} onClick={() => onOpen(event)}>
            <span className={`cal-swatch ${colorClass(event.courseUnit.id)}`} aria-hidden="true" />
            <span className="cal-list-text">
              <span className="cal-list-when">
                {formatShort(event.date)} · {timeRange(event)}
              </span>
              <span>
                <strong>{event.courseUnit.code}</strong> {event.title}
              </span>
            </span>
          </button>
        </li>
      ))}
    </ul>
  )
}
