import { useState } from 'react'

// Chooses who teaches a course unit: the teacher in charge (regente), who manages its grades and
// competency weights, and the other teachers (docentes). Only teacher accounts are offered.
export default function CourseUnitStaffForm({ courseUnit, teachers, onSave, onCancel }) {
  const [coordinatorId, setCoordinatorId] = useState(courseUnit.coordinator ? String(courseUnit.coordinator.id) : '')
  const [teacherIds, setTeacherIds] = useState(courseUnit.teachers.map((t) => t.id))

  function toggleTeacher(id) {
    setTeacherIds(teacherIds.includes(id) ? teacherIds.filter((other) => other !== id) : [...teacherIds, id])
  }

  function handleSubmit(event) {
    event.preventDefault()
    const coordinator = coordinatorId === '' ? null : Number(coordinatorId)
    onSave(coordinator, teacherIds.filter((id) => id !== coordinator))
  }

  return (
    <form onSubmit={handleSubmit}>
      <h3>
        Teachers of {courseUnit.code} – {courseUnit.name}
      </h3>
      <label>
        Teacher in charge (regente)
        <select value={coordinatorId} onChange={(event) => setCoordinatorId(event.target.value)}>
          <option value="">Nobody</option>
          {teachers.map((teacher) => (
            <option key={teacher.id} value={teacher.id}>
              {teacher.displayName}
            </option>
          ))}
        </select>
      </label>
      <fieldset className="chips">
        <legend className="small muted">Other teachers</legend>
        {teachers
          .filter((teacher) => String(teacher.id) !== coordinatorId)
          .map((teacher) => (
            <label key={teacher.id} className="inline">
              <input type="checkbox" checked={teacherIds.includes(teacher.id)} onChange={() => toggleTeacher(teacher.id)} />
              {teacher.displayName}
            </label>
          ))}
      </fieldset>
      <p className="muted small">
        The teacher in charge changes the grades and competency weights of the course unit; all its teachers manage its
        assessment calendar.
      </p>
      <div className="actions">
        <button type="submit">Save teachers</button>
        <button type="button" className="btn-secondary" onClick={onCancel}>
          Cancel
        </button>
      </div>
    </form>
  )
}
