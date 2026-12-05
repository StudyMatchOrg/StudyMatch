import { useCallback, useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/useAuth.js'
import AssessmentList from '../components/calendar/AssessmentList.jsx'
import { nextEnd, useAutoRefresh } from '../components/calendar/useAutoRefresh.js'
import { getUpcomingAssessments } from '../services/assessmentEventsApi.js'

const SHOWN = 5

// The first page after logging in: the next assessments of the course units the teacher teaches,
// from the same data as the calendar.
export default function HomePage() {
  const { account } = useAuth()
  const navigate = useNavigate()
  const [upcoming, setUpcoming] = useState(null)
  const [error, setError] = useState(null)

  const load = useCallback(
    () =>
      getUpcomingAssessments(SHOWN)
        .then((events) => {
          setUpcoming(events)
          setError(null)
        })
        .catch((err) => setError(err.message)),
    [],
  )

  useEffect(() => {
    load()
  }, [load])

  useAutoRefresh(load, nextEnd(upcoming ?? []))

  return (
    <>
      <h1>Welcome, {account.displayName}</h1>
      <section className="home-widget" aria-labelledby="upcoming-title">
        <div className="page-header">
          <h2 id="upcoming-title">Upcoming assessments</h2>
          <Link className="btn btn-secondary btn-small" to="/calendar">
            See all
          </Link>
        </div>
        {error && (
          <p className="alert alert-error">
            The assessments could not be loaded: {error}{' '}
            <button type="button" className="btn-small" onClick={load}>
              Try again
            </button>
          </p>
        )}
        {!error && upcoming === null && <p className="muted">Loading…</p>}
        {!error && upcoming !== null && (
          <AssessmentList
            events={upcoming}
            emptyText="No upcoming assessments."
            onOpen={(event) => navigate(`/calendar?date=${event.date}&event=${event.id}`)}
          />
        )}
      </section>
    </>
  )
}
