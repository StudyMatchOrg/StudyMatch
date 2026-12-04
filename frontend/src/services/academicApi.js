import { get, post, put } from './http.js'

export function getDegrees() {
  return get('/api/degrees')
}

export function getCourseUnits(degreeId) {
  return get(degreeId ? `/api/course-units?degreeId=${degreeId}` : '/api/course-units')
}

// Admin only.
export function createDegree(degree) {
  return post('/api/degrees', degree)
}

// Admin only.
export function createCourseUnit(courseUnit) {
  return post('/api/course-units', courseUnit)
}

// Admin only: the teacher in charge (or null) and the other teachers of a course unit.
export function updateCourseUnitStaff(id, coordinatorId, teacherIds) {
  return put(`/api/course-units/${id}/staff`, { coordinatorId, teacherIds })
}
