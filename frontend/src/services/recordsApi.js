import { del, get, post, put } from './http.js'

export function getRecords(studentId) {
  return get(`/api/students/${studentId}/academic-records`)
}

// Admin only: adds a course unit to the student's history. The semester comes from the course unit
// and the status from the grade.
export function addRecord(studentId, record) {
  return post(`/api/students/${studentId}/academic-records`, record)
}

// An admin or the teacher in charge of the course unit.
export function changeGrade(recordId, grade) {
  return put(`/api/academic-records/${recordId}/grade`, { grade })
}

// An admin or the teacher in charge of the course unit. The student is enrolled again, without a grade.
export function deleteGrade(recordId) {
  return del(`/api/academic-records/${recordId}/grade`)
}

// Admin only: removes the course unit from the student's history.
export function deleteRecord(recordId) {
  return del(`/api/academic-records/${recordId}`)
}
