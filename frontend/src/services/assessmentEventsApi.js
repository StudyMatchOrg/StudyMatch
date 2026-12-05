import { del, get, post, put } from './http.js'

// The assessment calendar. Filters (courseUnitId, degreeId and q) are optional; empty ones are left out.
function withFilters(path, params) {
  const query = new URLSearchParams(Object.entries(params).filter(([, value]) => value !== '' && value != null))
  const text = query.toString()
  return text ? `${path}?${text}` : path
}

// Assessments between two dates (YYYY-MM-DD), both included.
export function getAssessmentEvents(from, to, filters = {}) {
  return get(withFilters('/api/assessment-events', { from, to, ...filters }))
}

// Assessments that have not ended yet, soonest first.
export function getUpcomingAssessments(limit, filters = {}) {
  return get(withFilters('/api/assessment-events/upcoming', { limit, ...filters }))
}

// Assessments that are over, most recent first.
export function getAssessmentHistory(limit, filters = {}) {
  return get(withFilters('/api/assessment-events/history', { limit, ...filters }))
}

export function getAssessmentEvent(id) {
  return get(`/api/assessment-events/${id}`)
}

// The course units the logged-in teacher can schedule assessments for, with their degrees.
export function getSchedulableCourseUnits() {
  return get('/api/assessment-events/course-units')
}

export function createAssessmentEvent(event) {
  return post('/api/assessment-events', event)
}

// Also used when an assessment is dragged to another day or time.
export function updateAssessmentEvent(id, event) {
  return put(`/api/assessment-events/${id}`, event)
}

export function deleteAssessmentEvent(id) {
  return del(`/api/assessment-events/${id}`)
}
