// Dates in the calendar are plain 'YYYY-MM-DD' strings and times 'HH:MM', always in the academic
// time zone (Europe/Lisbon). Day arithmetic is done in UTC milliseconds, which have no daylight
// saving changes, so a date never moves to the day before or after.

export const TIME_ZONE = 'Europe/Lisbon'
const DAY_MS = 24 * 60 * 60 * 1000

function toMs(date) {
  const [year, month, day] = date.split('-').map(Number)
  return Date.UTC(year, month - 1, day)
}

function fromMs(ms) {
  return new Date(ms).toISOString().slice(0, 10)
}

export function addDays(date, days) {
  return fromMs(toMs(date) + days * DAY_MS)
}

export function addMonths(date, months) {
  const [year, month, day] = date.split('-').map(Number)
  const first = new Date(Date.UTC(year, month - 1 + months, 1))
  const lastDay = new Date(Date.UTC(first.getUTCFullYear(), first.getUTCMonth() + 1, 0)).getUTCDate()
  return fromMs(Date.UTC(first.getUTCFullYear(), first.getUTCMonth(), Math.min(day, lastDay)))
}

// 0 = Monday ... 6 = Sunday
export function weekdayIndex(date) {
  return (new Date(toMs(date)).getUTCDay() + 6) % 7
}

export function startOfWeek(date) {
  return addDays(date, -weekdayIndex(date))
}

export function startOfMonth(date) {
  return `${date.slice(0, 7)}-01`
}

export function endOfMonth(date) {
  return addDays(addMonths(startOfMonth(date), 1), -1)
}

export function daysBetween(from, to) {
  const days = []
  for (let day = from; day <= to; day = addDays(day, 1)) {
    days.push(day)
  }
  return days
}

// The weeks shown by the month view: from the Monday before the 1st to the Sunday after the last day.
export function monthGrid(date) {
  const first = startOfWeek(startOfMonth(date))
  const last = addDays(startOfWeek(endOfMonth(date)), 6)
  const days = daysBetween(first, last)
  const weeks = []
  for (let i = 0; i < days.length; i += 7) {
    weeks.push(days.slice(i, i + 7))
  }
  return weeks
}

// The dates whose assessments a view needs.
export function visibleRange(view, date) {
  if (view === 'week') {
    const monday = startOfWeek(date)
    return { from: monday, to: addDays(monday, 6) }
  }
  if (view === 'day') {
    return { from: date, to: date }
  }
  if (view === 'agenda') {
    return { from: startOfMonth(date), to: endOfMonth(date) }
  }
  const weeks = monthGrid(date)
  return { from: weeks[0][0], to: weeks[weeks.length - 1][6] }
}

// Moves by one month, week or day, depending on the view (the agenda moves by month).
export function step(view, date, direction) {
  if (view === 'week') {
    return addDays(date, 7 * direction)
  }
  if (view === 'day') {
    return addDays(date, direction)
  }
  return addMonths(date, direction)
}

function format(date, options) {
  return new Intl.DateTimeFormat('en-GB', { timeZone: 'UTC', ...options }).format(new Date(toMs(date)))
}

export function formatLong(date) {
  return format(date, { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' })
}

export function formatShort(date) {
  return format(date, { weekday: 'short', day: 'numeric', month: 'short' })
}

export function formatDayMonth(date) {
  return format(date, { day: 'numeric', month: 'short' })
}

export function weekdayShort(date) {
  return format(date, { weekday: 'short' })
}

export function title(view, date) {
  if (view === 'week') {
    const monday = startOfWeek(date)
    const sunday = addDays(monday, 6)
    return `${formatDayMonth(monday)} – ${formatDayMonth(sunday)} ${sunday.slice(0, 4)}`
  }
  if (view === 'day') {
    return formatLong(date)
  }
  return format(date, { month: 'long', year: 'numeric' })
}

// 'HH:MM:SS' or 'HH:MM' to minutes since midnight, and back.
export function toMinutes(time) {
  const [hours, minutes] = time.split(':').map(Number)
  return hours * 60 + minutes
}

export function fromMinutes(minutes) {
  const safe = Math.max(0, Math.min(minutes, 23 * 60 + 59))
  return `${String(Math.floor(safe / 60)).padStart(2, '0')}:${String(safe % 60).padStart(2, '0')}`
}

export function shortTime(time) {
  return time ? time.slice(0, 5) : ''
}

export function timeRange(event) {
  return event.allDay ? 'All day' : `${shortTime(event.startTime)}–${shortTime(event.endTime)}`
}

// The current date and time in Lisbon, as 'YYYY-MM-DD', 'HH:MM' and 'YYYY-MM-DDTHH:MM:SS'
// (comparable with the 'endsAt' sent by the backend).
export function nowInLisbon() {
  const parts = Object.fromEntries(
    new Intl.DateTimeFormat('en-GB', {
      timeZone: TIME_ZONE,
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit',
      hourCycle: 'h23',
    })
      .formatToParts(new Date())
      .map((part) => [part.type, part.value]),
  )
  const date = `${parts.year}-${parts.month}-${parts.day}`
  const time = `${parts.hour}:${parts.minute}`
  return { date, time, dateTime: `${date}T${time}:${parts.second}` }
}

// Milliseconds from now (in Lisbon) until a 'YYYY-MM-DDTHH:MM:SS' moment in Lisbon.
export function msUntil(dateTime) {
  const now = nowInLisbon().dateTime
  const asUtc = (text) => Date.parse(`${text}Z`)
  return asUtc(dateTime) - asUtc(now)
}
