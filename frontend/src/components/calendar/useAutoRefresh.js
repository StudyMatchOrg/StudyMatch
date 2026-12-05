import { useEffect } from 'react'
import { msUntil } from './calendarDates.js'

const MAX_WAIT_MS = 24 * 60 * 60 * 1000

// The earliest moment (endsAt, in Lisbon) at which one of the upcoming assessments ends.
export function nextEnd(events) {
  return events.filter((event) => !event.past).reduce((earliest, event) => {
    return earliest === null || event.endsAt < earliest ? event.endsAt : earliest
  }, null)
}

// Reloads when the user comes back to the page (focus or a visible tab) and when the next
// assessment ends, so it moves from "upcoming" to the history while the page is open. Nothing is
// changed in the database: the backend works out what is past from the current time.
export function useAutoRefresh(reload, nextBoundary) {
  useEffect(() => {
    const onVisible = () => {
      if (document.visibilityState === 'visible') {
        reload()
      }
    }
    window.addEventListener('focus', reload)
    document.addEventListener('visibilitychange', onVisible)
    return () => {
      window.removeEventListener('focus', reload)
      document.removeEventListener('visibilitychange', onVisible)
    }
  }, [reload])

  useEffect(() => {
    if (!nextBoundary) {
      return undefined
    }
    const wait = Math.max(1000, msUntil(nextBoundary) + 1000)
    if (wait > MAX_WAIT_MS) {
      return undefined
    }
    const timer = setTimeout(reload, wait)
    return () => clearTimeout(timer)
  }, [nextBoundary, reload])
}
