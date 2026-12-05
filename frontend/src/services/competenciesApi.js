import { del, get, post, put } from './http.js'

export function getCompetencies() {
  return get('/api/competencies')
}

export function getCourseUnitCompetencies(courseUnitId) {
  return get(courseUnitId ? `/api/course-unit-competencies?courseUnitId=${courseUnitId}` : '/api/course-unit-competencies')
}

// Admin only.
export function createCompetency(competency) {
  return post('/api/competencies', competency)
}

// Admin only: the code, name and description (codes and names are unique).
export function updateCompetency(id, change) {
  return put(`/api/competencies/${id}`, change)
}

// Admin only. Refused while weights, initial assessments or projects still use the competency.
export function deleteCompetency(id) {
  return del(`/api/competencies/${id}`)
}

// The weights of a course unit: an admin or its teacher in charge.

export function linkCourseUnit(courseUnitId, competencyId, weight) {
  return post('/api/course-unit-competencies', { courseUnitId, competencyId, weight })
}

export function changeWeight(linkId, weight) {
  return put(`/api/course-unit-competencies/${linkId}`, { weight })
}

export function unlinkCourseUnit(linkId) {
  return del(`/api/course-unit-competencies/${linkId}`)
}
