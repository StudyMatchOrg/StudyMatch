import { shortTime, timeRange } from './calendarDates.js'
import { eventClasses } from './eventStyle.js'

// An assessment inside a day of the month view or the all-day row. It can be dragged to another
// day when the user may change it; the form is always there as an alternative.
export default function EventChip({ event, onOpen }) {
  function handleDragStart(dragEvent) {
    dragEvent.dataTransfer.setData('text/plain', String(event.id))
    dragEvent.dataTransfer.effectAllowed = 'move'
  }

  return (
    <button
      type="button"
      className={eventClasses(event, 'cal-event')}
      draggable={event.canEdit}
      onDragStart={handleDragStart}
      onClick={(clickEvent) => {
        clickEvent.stopPropagation()
        onOpen(event)
      }}
      title={`${event.courseUnit.code} · ${event.title} · ${timeRange(event)}`}
      aria-label={`${event.title}, ${event.courseUnit.code}, ${timeRange(event)}${event.past ? ', past' : ''}`}
    >
      {!event.allDay && <span className="cal-event-time">{shortTime(event.startTime)}</span>}
      <span className="cal-event-code">{event.courseUnit.code}</span>
      <span className="cal-event-title">{event.title}</span>
    </button>
  )
}
