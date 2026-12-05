import { useState } from 'react'
import { formatLong, monthGrid } from './calendarDates.js'
import EventChip from './EventChip.jsx'

const WEEKDAYS = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun']
const MAX_SHOWN = 3

function groupByDay(events) {
  const days = new Map()
  for (const event of events) {
    days.set(event.date, [...(days.get(event.date) ?? []), event])
  }
  return days
}

// A grid of the weeks of the month, Monday to Sunday. Clicking an empty part of a day (or its "+")
// creates an assessment on that day; an assessment can be dragged to another day.
export default function MonthView({ date, today, events, onCreate, onOpen, onMove, onShowDay }) {
  const [dropDay, setDropDay] = useState(null)
  const month = date.slice(0, 7)
  const byDay = groupByDay(events)

  function handleDrop(dragEvent, day) {
    dragEvent.preventDefault()
    setDropDay(null)
    const id = Number(dragEvent.dataTransfer.getData('text/plain'))
    if (id) {
      onMove(id, { date: day })
    }
  }

  return (
    <div className="cal-month" role="grid" aria-label="Month">
      <div className="cal-month-row cal-month-head" role="row">
        {WEEKDAYS.map((weekday) => (
          <div key={weekday} role="columnheader" className="cal-weekday">
            {weekday}
          </div>
        ))}
      </div>
      {monthGrid(date).map((week) => (
        <div key={week[0]} className="cal-month-row" role="row">
          {week.map((day) => {
            const dayEvents = byDay.get(day) ?? []
            const shown = dayEvents.length > MAX_SHOWN ? dayEvents.slice(0, MAX_SHOWN - 1) : dayEvents
            const hidden = dayEvents.length - shown.length
            const classes = [
              'cal-day',
              day.slice(0, 7) !== month && 'outside',
              day === today && 'today',
              day === date && 'selected',
              day < today && 'past-day',
              dropDay === day && 'drop-target',
            ]
            return (
              <div
                key={day}
                role="gridcell"
                tabIndex={-1}
                aria-label={formatLong(day)}
                className={classes.filter(Boolean).join(' ')}
                onClick={(clickEvent) => clickEvent.target === clickEvent.currentTarget && onCreate(day)}
                onDragOver={(dragEvent) => {
                  dragEvent.preventDefault()
                  setDropDay(day)
                }}
                onDragLeave={() => setDropDay(null)}
                onDrop={(dragEvent) => handleDrop(dragEvent, day)}
              >
                <div className="cal-day-head">
                  <button
                    type="button"
                    className="cal-day-number"
                    onClick={() => onShowDay(day)}
                    aria-label={`Show ${formatLong(day)}`}
                    aria-current={day === today ? 'date' : undefined}
                  >
                    {Number(day.slice(8))}
                  </button>
                  <button
                    type="button"
                    className="cal-add"
                    onClick={() => onCreate(day)}
                    aria-label={`New assessment on ${formatLong(day)}`}
                  >
                    +
                  </button>
                </div>
                {shown.map((event) => (
                  <EventChip key={event.id} event={event} onOpen={onOpen} />
                ))}
                {hidden > 0 && (
                  <button type="button" className="cal-more" onClick={() => onShowDay(day)}>
                    +{hidden} more
                  </button>
                )}
              </div>
            )
          })}
        </div>
      ))}
    </div>
  )
}
