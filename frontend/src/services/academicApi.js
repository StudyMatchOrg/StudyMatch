import { del, get, post, put } from './http.js'

export function getDegrees() {
  return get('/api/degrees')
}

export function getCourseUnits(degreeId) {
  return get(degreeId ? `/api/course-units?degreeId=${degreeId}` : '/api/course-units')
}

// Course units matching every filter given: code, name, degreeId, ects, curricularYear and semester.
// Empty filters are left out.
export function findCourseUnits(filters = {}) {
  const query = new URLSearchParams(Object.entries(filters).filter(([, value]) => value !== '' && value != null))
  const text = query.toString()
  return get(text ? `/api/course-units?${text}` : '/api/course-units')
}

// Admin only.
export function createDegree(degree) {
  return post('/api/degrees', degree)
}

// Admin only.
export function updateDegree(id, degree) {
  return put(`/api/degrees/${id}`, degree)
}

// Admin only. Refused while students or course units still use the degree.
export function deleteDegree(id) {
  return del(`/api/degrees/${id}`)
}

// Admin only.
export function createCourseUnit(courseUnit) {
  return post('/api/course-units', courseUnit)
}

// Admin only.
export function updateCourseUnit(id, courseUnit) {
  return put(`/api/course-units/${id}`, courseUnit)
}

// Admin only. Refused while records, weights, projects or assessments still use the course unit.
export function deleteCourseUnit(id) {
  return del(`/api/course-units/${id}`)
}

// Admin only: the teacher in charge (or null) and the other teachers of a course unit.
export function updateCourseUnitStaff(id, coordinatorId, teacherIds) {
  return put(`/api/course-units/${id}/staff`, { coordinatorId, teacherIds })
}
