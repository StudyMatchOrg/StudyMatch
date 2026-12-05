import { useCallback, useEffect, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import AgendaView from '../components/calendar/AgendaView.jsx'
import AssessmentDetails from '../components/calendar/AssessmentDetails.jsx'
import AssessmentForm from '../components/calendar/AssessmentForm.jsx'
import AssessmentList from '../components/calendar/AssessmentList.jsx'
import {
  addDays,
  formatLong,
  fromMinutes,
  nowInLisbon,
  shortTime,
  startOfWeek,
  step,
  title,
  toMinutes,
  visibleRange,
} from '../components/calendar/calendarDates.js'
import { colorClass } from '../components/calendar/eventStyle.js'
import MonthView from '../components/calendar/MonthView.jsx'
import TimeGridView from '../components/calendar/TimeGridView.jsx'
import { nextEnd, useAutoRefresh } from '../components/calendar/useAutoRefresh.js'
import ConfirmDialog from '../components/ConfirmDialog.jsx'
import { useConfirm } from '../components/useConfirm.js'
import {
  createAssessmentEvent,
  deleteAssessmentEvent,
  getAssessmentEvent,
  getAssessmentEvents,
  getAssessmentHistory,
  getSchedulableCourseUnits,
  getUpcomingAssessments,
  updateAssessmentEvent,
} from '../services/assessmentEventsApi.js'

const VIEWS = [
  ['month', 'Month'],
  ['week', 'Week'],
  ['day', 'Day'],
  ['agenda', 'Agenda'],
]
const DATE = /^\d{4}-\d{2}-\d{2}$/
const NO_FILTERS = { courseUnitId: '', degreeId: '', q: '' }

function body(event, changes) {
  return {
    courseUnitId: event.courseUnit.id,
    degreeId: event.degree.id,
    title: event.title,
    date: event.date,
    startTime: event.startTime,
    endTime: event.endTime,
    description: event.description,
    ...changes,
  }
}

// Where an assessment goes when dropped: another day (keeping its times), a time (keeping its
// duration; one hour for an assessment that had none) or the all-day row (without times).
function moved(event, target) {
  if (target.allDay) {
    return { date: target.date, startTime: null, endTime: null }
  }
  if (!target.startTime) {
    return { date: target.date }
  }
  const duration = event.allDay ? 60 : toMinutes(event.endTime) - toMinutes(event.startTime)
  const start = toMinutes(target.startTime)
  return { date: target.date, startTime: fromMinutes(start), endTime: fromMinutes(start + duration) }
}

// The assessment calendar (UC17): month, week, day and agenda views of the assessments of the course
// units the teacher teaches, with the upcoming assessments and the history next to it.
export default function CalendarPage() {
  const [params, setParams] = useSearchParams()
  const [now, setNow] = useState(nowInLisbon)
  const today = now.date
  const requestedView = params.get('view')
  const view = VIEWS.some(([value]) => value === requestedView)
    ? requestedView
    : window.innerWidth < 640
      ? 'agenda'
      : 'month'
  const date = DATE.test(params.get('date') ?? '') ? params.get('date') : today
  const openEventId = params.get('event')

  const [filters, setFilters] = useState(NO_FILTERS)
  const [search, setSearch] = useState('')
  const [courseUnits, setCourseUnits] = useState([])
  const [events, setEvents] = useState([])
  const [upcoming, setUpcoming] = useState([])
  const [history, setHistory] = useState([])
  const [panel, setPanel] = useState('upcoming')
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState(null)
  const [actionError, setActionError] = useState(null)
  const [message, setMessage] = useState(null)
  const [form, setForm] = useState(null)
  const [details, setDetails] = useState(null)
  const { confirm, request, answer } = useConfirm()

  const { courseUnitId, degreeId, q } = filters

  function navigate(changes) {
    const next = new URLSearchParams(params)
    Object.entries(changes).forEach(([key, value]) => (value == null ? next.delete(key) : next.set(key, value)))
    setParams(next, { replace: true })
  }

  const load = useCallback(() => {
    const { from, to } = visibleRange(view, date)
    const shown = { courseUnitId, degreeId, q }
    return Promise.all([
      getAssessmentEvents(from, to, shown),
      getUpcomingAssessments(10, shown),
      getAssessmentHistory(50, shown),
    ])
      .then(([rangeEvents, next, past]) => {
        setNow(nowInLisbon())
        setEvents(rangeEvents)
        setUpcoming(next)
        setHistory(past)
        setLoadError(null)
      })
      .catch((err) => setLoadError(err.message))
      .finally(() => setLoading(false))
  }, [view, date, courseUnitId, degreeId, q])

  useEffect(() => {
    load()
  }, [load])

  useEffect(() => {
    getSchedulableCourseUnits()
      .then(setCourseUnits)
      .catch((err) => setLoadError(err.message))
  }, [])

  // The search is applied a moment after the user stops typing.
  useEffect(() => {
    const timer = setTimeout(() => setFilters((current) => ({ ...current, q: search.trim() })), 300)
    return () => clearTimeout(timer)
  }, [search])

  useAutoRefresh(load, nextEnd([...upcoming, ...events]))

  // An assessment chosen elsewhere (e.g. on the home page) is opened from the address: ?event=ID.
  useEffect(() => {
    if (openEventId && Number(openEventId) !== details?.id) {
      getAssessmentEvent(openEventId)
        .then(setDetails)
        .catch((err) => setActionError(err.message))
    }
  }, [openEventId, details?.id])

  function openDetails(event) {
    setDetails(event)
    navigate({ event: event.id })
  }

  function closeDetails() {
    setDetails(null)
    navigate({ event: null })
  }

  function openCreate(day, startTime) {
    setActionError(null)
    if (courseUnits.length === 0) {
      setActionError('You do not teach any course unit, so you cannot schedule assessments.')
      return
    }
    const endTime = startTime ? fromMinutes(toMinutes(startTime) + 60) : ''
    setForm({ initial: { date: day ?? date, startTime: startTime ?? '', endTime } })
  }

  function openEdit(event) {
    closeDetails()
    setForm({ initial: event })
  }

  async function save(changes) {
    const editing = form.initial
    if (editing.id) {
      await updateAssessmentEvent(editing.id, changes)
    } else {
      await createAssessmentEvent(changes)
    }
    setForm(null)
    setActionError(null)
    setMessage(editing.id ? `${changes.title} saved.` : `${changes.title} scheduled for ${formatLong(changes.date)}.`)
    navigate({ date: changes.date })
    await load()
  }

  async function remove(event) {
    const confirmed = await confirm({
      title: `Delete ${event.title}?`,
      message: `${event.courseUnit.code}, ${formatLong(event.date)}. The assessment is removed from the calendar. This cannot be undone.`,
    })
    if (!confirmed) {
      return
    }
    try {
      await deleteAssessmentEvent(event.id)
      closeDetails()
      setMessage(`${event.title} deleted.`)
      await load()
    } catch (err) {
      setActionError(err.message)
    }
  }

  // Shows the change at once; if the backend refuses it, the assessment goes back to where it was.
  async function change(eventId, changes, success) {
    const event = events.find((candidate) => candidate.id === eventId)
    if (!event || !event.canEdit) {
      return
    }
    const startTime = 'startTime' in changes ? changes.startTime : event.startTime
    const updated = { ...event, ...changes, allDay: startTime == null }
    const same = (a, b) => shortTime(a) === shortTime(b)
    if (updated.date === event.date && same(updated.startTime, event.startTime) && same(updated.endTime, event.endTime)) {
      return
    }
    const previous = events
    setEvents(events.map((candidate) => (candidate.id === eventId ? updated : candidate)))
    setMessage(null)
    setActionError(null)
    try {
      await updateAssessmentEvent(eventId, body(event, changes))
      setMessage(success(event))
      await load()
    } catch (err) {
      setEvents(previous)
      setActionError(`${event.title} was not changed: ${err.message}`)
    }
  }

  function moveEvent(eventId, target) {
    const event = events.find((candidate) => candidate.id === eventId)
    if (event) {
      void change(eventId, moved(event, target), (e) => `${e.title} moved to ${formatLong(target.date)}.`)
    }
  }

  function resizeEvent(eventId, endTime) {
    void change(eventId, { endTime }, (e) => `${e.title} now ends at ${endTime}.`)
  }

  const degrees = [
    ...new Map(courseUnits.flatMap((unit) => unit.degrees).map((degree) => [degree.id, degree])).values(),
  ].sort((a, b) => a.code.localeCompare(b.code))
  const filtered = courseUnitId !== '' || degreeId !== '' || search !== ''
  const viewProps = { today, events, onOpen: openDetails, onShowDay: (day) => navigate({ view: 'day', date: day }) }

  return (
    <>
      <div className="page-header">
        <h1>Assessment calendar</h1>
        <button type="button" onClick={() => openCreate(date)}>
          New assessment
        </button>
      </div>
      {message && <p className="alert alert-success">{message}</p>}
      {actionError && <p className="alert alert-error">{actionError}</p>}

      <section className="cal-toolbar" aria-label="Calendar navigation">
        <div className="actions">
          <button type="button" className="btn-secondary" onClick={() => navigate({ date: step(view, date, -1) })} aria-label="Previous">
            ‹
          </button>
          <button type="button" className="btn-secondary" onClick={() => navigate({ date: today })}>
            Today
          </button>
          <button type="button" className="btn-secondary" onClick={() => navigate({ date: step(view, date, 1) })} aria-label="Next">
            ›
          </button>
          <h2 className="cal-title" aria-live="polite">
            {title(view, date)}
          </h2>
        </div>
        <div className="actions">
          <label className="inline">
            Go to
            <input type="date" value={date} onChange={(event) => event.target.value && navigate({ date: event.target.value })} />
          </label>
          <div className="cal-views" role="group" aria-label="View">
            {VIEWS.map(([value, label]) => (
              <button
                key={value}
                type="button"
                className={value === view ? '' : 'btn-secondary'}
                aria-pressed={value === view}
                onClick={() => navigate({ view: value })}
              >
                {label}
              </button>
            ))}
          </div>
        </div>
      </section>

      <section className="cal-filter-bar" aria-label="Filters">
        <div className="filters">
          <label>
            Degree
            <select value={degreeId} onChange={(event) => setFilters({ ...filters, degreeId: event.target.value })}>
              <option value="">All</option>
              {degrees.map((degree) => (
                <option key={degree.id} value={degree.id}>
                  {degree.code}
                </option>
              ))}
            </select>
          </label>
          <label>
            Course unit
            <select value={courseUnitId} onChange={(event) => setFilters({ ...filters, courseUnitId: event.target.value })}>
              <option value="">All</option>
              {courseUnits.map((unit) => (
                <option key={unit.id} value={unit.id}>
                  {unit.code} – {unit.name}
                </option>
              ))}
            </select>
          </label>
          <label>
            Search
            <input
              type="search"
              value={search}
              onChange={(event) => setSearch(event.target.value)}
              placeholder="Title or course unit"
            />
          </label>
          <button
            type="button"
            className="btn-secondary"
            disabled={!filtered}
            onClick={() => {
              setSearch('')
              setFilters(NO_FILTERS)
            }}
          >
            Clear filters
          </button>
        </div>
        {courseUnits.length > 0 && (
          <ul className="legend cal-legend" aria-label="Course units">
            {courseUnits.map((unit) => (
              <li key={unit.id}>
                <span className={`cal-swatch ${colorClass(unit.id)}`} aria-hidden="true" />
                <strong>{unit.code}</strong> {unit.name}
              </li>
            ))}
          </ul>
        )}
        {!loading && courseUnits.length === 0 && (
          <p className="muted small">You do not teach any course unit yet: an administrator can assign you to one.</p>
        )}
      </section>

      <div className="cal-layout">
        <section className="cal-main" aria-busy={loading}>
          {loadError ? (
            <div className="alert alert-error">
              The calendar could not be loaded: {loadError}{' '}
              <button type="button" className="btn-small" onClick={load}>
                Try again
              </button>
            </div>
          ) : (
            <>
              {view === 'month' && (
                <MonthView
                  {...viewProps}
                  date={date}
                  onCreate={(day) => openCreate(day)}
                  onMove={moveEvent}
                />
              )}
              {(view === 'week' || view === 'day') && (
                <TimeGridView
                  {...viewProps}
                  key={view}
                  days={view === 'week' ? Array.from({ length: 7 }, (_, i) => addDays(startOfWeek(date), i)) : [date]}
                  now={now.time}
                  onCreate={openCreate}
                  onMove={moveEvent}
                  onResize={resizeEvent}
                />
              )}
              {view === 'agenda' && <AgendaView {...viewProps} />}
              {loading && <p className="muted small">Loading…</p>}
              {!loading && events.length === 0 && view !== 'agenda' && (
                <p className="muted small">No assessments in this period{filtered ? ' with these filters' : ''}.</p>
              )}
            </>
          )}
        </section>

        <aside className="cal-side">
          <div className="cal-views" role="tablist" aria-label="Lists">
            <button
              type="button"
              role="tab"
              aria-selected={panel === 'upcoming'}
              className={panel === 'upcoming' ? '' : 'btn-secondary'}
              onClick={() => setPanel('upcoming')}
            >
              Upcoming
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={panel === 'history'}
              className={panel === 'history' ? '' : 'btn-secondary'}
              onClick={() => setPanel('history')}
            >
              History
            </button>
          </div>
          <div role="tabpanel">
            {panel === 'upcoming' ? (
              <AssessmentList events={upcoming} emptyText="No upcoming assessments." onOpen={openDetails} />
            ) : (
              <AssessmentList events={history} emptyText="No past assessments." onOpen={openDetails} />
            )}
          </div>
        </aside>
      </div>

      {form && (
        <AssessmentForm
          initial={form.initial}
          courseUnits={courseUnits}
          events={events}
          onSave={save}
          onClose={() => setForm(null)}
        />
      )}
      {details && !form && (
        <AssessmentDetails event={details} onEdit={openEdit} onDelete={remove} onClose={closeDetails} />
      )}
      <ConfirmDialog request={request} onAnswer={answer} />
    </>
  )
}
