import { useEffect, useRef, useState } from 'react'
import { formatLong, fromMinutes, shortTime, timeRange, toMinutes, weekdayShort } from './calendarDates.js'
import EventChip from './EventChip.jsx'
import { eventClasses } from './eventStyle.js'

const HOUR_HEIGHT = 44
const SNAP_MINUTES = 15
const MIN_DURATION = 15
const LAST_MINUTE = 23 * 60 + 59
const HOURS = Array.from({ length: 24 }, (_, hour) => hour)

function snap(minutes) {
  return Math.round(minutes / SNAP_MINUTES) * SNAP_MINUTES
}

function minutesAt(pointerY, column) {
  return ((pointerY - column.getBoundingClientRect().top) / HOUR_HEIGHT) * 60
}

// Places overlapping assessments of a day side by side: each gets a lane, and every assessment of
// a group of overlapping ones gets the same width.
function layout(events) {
  const items = events
    .map((event) => ({ event, start: toMinutes(event.startTime), end: toMinutes(event.endTime) }))
    .sort((a, b) => a.start - b.start || b.end - a.end)
  const placed = []
  let group = []
  let laneEnds = []
  let groupEnd = -1
  const closeGroup = () => {
    group.forEach((item) => placed.push({ ...item, lanes: laneEnds.length }))
    group = []
    laneEnds = []
  }
  for (const item of items) {
    if (group.length > 0 && item.start >= groupEnd) {
      closeGroup()
    }
    let lane = laneEnds.findIndex((end) => end <= item.start)
    if (lane === -1) {
      lane = laneEnds.length
      laneEnds.push(item.end)
    } else {
      laneEnds[lane] = item.end
    }
    group.push({ ...item, lane })
    groupEnd = group.length === 1 ? item.end : Math.max(groupEnd, item.end)
  }
  closeGroup()
  return placed
}

// The week and day views: a row for assessments without times and a grid of hours. Clicking a free
// time creates an assessment there; assessments can be dragged to another day or time, and the end
// of one with times can be dragged to change its duration.
export default function TimeGridView({ days, today, now, events, onCreate, onOpen, onMove, onResize, onShowDay }) {
  const scrollRef = useRef(null)
  const [dropTarget, setDropTarget] = useState(null)
  const [resizing, setResizing] = useState(null)

  useEffect(() => {
    scrollRef.current.scrollTop = 8 * HOUR_HEIGHT
  }, [])

  const allDay = (day) => events.filter((event) => event.date === day && event.allDay)
  const timed = (day) => events.filter((event) => event.date === day && !event.allDay)

  function startDrag(dragEvent, event) {
    const grabbed = ((dragEvent.clientY - dragEvent.currentTarget.getBoundingClientRect().top) / HOUR_HEIGHT) * 60
    dragEvent.dataTransfer.setData('text/plain', String(event.id))
    dragEvent.dataTransfer.setData('application/x-grab-minutes', String(Math.round(grabbed)))
    dragEvent.dataTransfer.effectAllowed = 'move'
  }

  function dropOnGrid(dragEvent, day) {
    dragEvent.preventDefault()
    setDropTarget(null)
    const id = Number(dragEvent.dataTransfer.getData('text/plain'))
    const grabbed = Number(dragEvent.dataTransfer.getData('application/x-grab-minutes') || 0)
    const start = Math.max(0, snap(minutesAt(dragEvent.clientY, dragEvent.currentTarget) - grabbed))
    if (id) {
      onMove(id, { date: day, startTime: fromMinutes(start) })
    }
  }

  function dropOnAllDay(dragEvent, day) {
    dragEvent.preventDefault()
    setDropTarget(null)
    const id = Number(dragEvent.dataTransfer.getData('text/plain'))
    if (id) {
      onMove(id, { date: day, allDay: true })
    }
  }

  function createAt(clickEvent, day) {
    if (clickEvent.target !== clickEvent.currentTarget) {
      return
    }
    const start = Math.floor(minutesAt(clickEvent.clientY, clickEvent.currentTarget) / 30) * 30
    onCreate(day, fromMinutes(Math.min(start, 23 * 60)))
  }

  function startResize(pointerEvent, event) {
    pointerEvent.preventDefault()
    pointerEvent.stopPropagation()
    pointerEvent.currentTarget.setPointerCapture(pointerEvent.pointerId)
    setResizing({ id: event.id, startY: pointerEvent.clientY, start: toMinutes(event.startTime), end: toMinutes(event.endTime), original: toMinutes(event.endTime) })
  }

  function moveResize(pointerEvent) {
    if (!resizing) {
      return
    }
    const moved = ((pointerEvent.clientY - resizing.startY) / HOUR_HEIGHT) * 60
    const end = Math.min(LAST_MINUTE, Math.max(resizing.start + MIN_DURATION, snap(resizing.original + moved)))
    setResizing({ ...resizing, end })
  }

  function endResize() {
    if (resizing && resizing.end !== resizing.original) {
      onResize(resizing.id, fromMinutes(resizing.end))
    }
    setResizing(null)
  }

  const columns = { gridTemplateColumns: `56px repeat(${days.length}, minmax(0, 1fr))` }

  return (
    <div className="cal-timegrid">
      <div className="cal-tg-head" style={columns}>
        <div />
        {days.map((day) => (
          <div key={day} className={`cal-tg-dayname${day === today ? ' today' : ''}`}>
            <button type="button" className="cal-day-number" onClick={() => onShowDay(day)} aria-label={`Show ${formatLong(day)}`}>
              {weekdayShort(day)} {Number(day.slice(8))}
            </button>
            <button type="button" className="cal-add" onClick={() => onCreate(day)} aria-label={`New assessment on ${formatLong(day)}`}>
              +
            </button>
          </div>
        ))}
      </div>

      <div className="cal-tg-allday" style={columns}>
        <div className="cal-tg-label small muted">All day</div>
        {days.map((day) => (
          <div
            key={day}
            role="presentation"
            className={`cal-tg-allday-cell${dropTarget === `${day}-all` ? ' drop-target' : ''}`}
            onClick={(clickEvent) => clickEvent.target === clickEvent.currentTarget && onCreate(day)}
            onDragOver={(dragEvent) => {
              dragEvent.preventDefault()
              setDropTarget(`${day}-all`)
            }}
            onDragLeave={() => setDropTarget(null)}
            onDrop={(dragEvent) => dropOnAllDay(dragEvent, day)}
          >
            {allDay(day).map((event) => (
              <EventChip key={event.id} event={event} onOpen={onOpen} />
            ))}
          </div>
        ))}
      </div>

      <div className="cal-tg-scroll" ref={scrollRef}>
        <div className="cal-tg-body" style={{ ...columns, height: 24 * HOUR_HEIGHT }}>
          <div className="cal-tg-hours">
            {HOURS.map((hour) => (
              <div key={hour} className="cal-tg-hour" style={{ height: HOUR_HEIGHT }}>
                {hour > 0 && `${String(hour).padStart(2, '0')}:00`}
              </div>
            ))}
          </div>
          {days.map((day) => (
            <div
              key={day}
              role="presentation"
              className={`cal-tg-column${day === today ? ' today' : ''}${dropTarget === day ? ' drop-target' : ''}`}
              style={{ backgroundSize: `100% ${HOUR_HEIGHT}px` }}
              onClick={(clickEvent) => createAt(clickEvent, day)}
              onDragOver={(dragEvent) => {
                dragEvent.preventDefault()
                setDropTarget(day)
              }}
              onDragLeave={() => setDropTarget(null)}
              onDrop={(dragEvent) => dropOnGrid(dragEvent, day)}
            >
              {day === today && (
                <div className="cal-now" style={{ top: (toMinutes(now) / 60) * HOUR_HEIGHT }} aria-hidden="true" />
              )}
              {layout(timed(day)).map(({ event, start, end, lane, lanes }) => {
                const shownEnd = resizing?.id === event.id ? resizing.end : end
                return (
                  <div
                    key={event.id}
                    className={eventClasses(event, 'cal-block')}
                    style={{
                      top: (start / 60) * HOUR_HEIGHT,
                      height: Math.max(20, ((shownEnd - start) / 60) * HOUR_HEIGHT - 2),
                      left: `${(lane / lanes) * 100}%`,
                      width: `${100 / lanes}%`,
                    }}
                  >
                    <button
                      type="button"
                      className="cal-block-body"
                      draggable={event.canEdit}
                      onDragStart={(dragEvent) => startDrag(dragEvent, event)}
                      onClick={() => onOpen(event)}
                      aria-label={`${event.title}, ${event.courseUnit.code}, ${timeRange(event)}${event.past ? ', past' : ''}`}
                    >
                      <span className="cal-event-time">
                        {shortTime(event.startTime)}–{fromMinutes(shownEnd)}
                      </span>
                      <span className="cal-event-code">{event.courseUnit.code}</span>
                      <span className="cal-event-title">{event.title}</span>
                    </button>
                    {event.canEdit && (
                      <span
                        className="cal-resize"
                        title="Drag to change the end time"
                        aria-hidden="true"
                        onPointerDown={(pointerEvent) => startResize(pointerEvent, event)}
                        onPointerMove={moveResize}
                        onPointerUp={endResize}
                        onPointerCancel={() => setResizing(null)}
                      />
                    )}
                  </div>
                )
              })}
            </div>
          ))}
        </div>
      </div>
    </div>
  )
}
