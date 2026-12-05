import { formatLong, timeRange } from './calendarDates.js'
import { eventClasses } from './eventStyle.js'

// The assessments of the period as a list, day by day: an alternative to the grids, also for small
// screens and screen readers.
export default function AgendaView({ events, today, onOpen }) {
  if (events.length === 0) {
    return <p className="muted">No assessments in this period.</p>
  }
  const days = [...new Set(events.map((event) => event.date))]
  return (
    <div className="cal-agenda">
      {days.map((day) => (
        <div key={day} className={`cal-agenda-day${day === today ? ' today' : ''}`}>
          <h3>{formatLong(day)}</h3>
          <ul className="cal-list">
            {events
              .filter((event) => event.date === day)
              .map((event) => (
                <li key={event.id}>
                  <button type="button" className={eventClasses(event, 'cal-agenda-item')} onClick={() => onOpen(event)}>
                    <span className="cal-agenda-time">{timeRange(event)}</span>
                    <span>
                      <strong>{event.courseUnit.code}</strong> {event.title}
                      <span className="muted small"> · {event.degree.code}</span>
                      {event.past && <span className="badge cal-past-badge">Past</span>}
                    </span>
                  </button>
                </li>
              ))}
          </ul>
        </div>
      ))}
    </div>
  )
}
