import { useCallback, useEffect, useState } from 'react'
import { useAuth } from '../../auth/useAuth.js'
import { getCourseUnits } from '../../services/academicApi.js'
import { addRecord, changeGrade, deleteGrade, deleteRecord, getRecords } from '../../services/recordsApi.js'
import { getStudent } from '../../services/studentsApi.js'
import ConfirmDialog from '../ConfirmDialog.jsx'
import { useConfirm } from '../useConfirm.js'

const STATUS_BADGE = { PASSED: 'badge badge-ok', FAILED: 'badge badge-error', ENROLLED: 'badge badge-accent' }
const STATUS_LABEL = { PASSED: 'Passed', FAILED: 'Failed', ENROLLED: 'Enrolled' }
const PASSING_GRADE = 10

// Academic years start in September: in October 2026 the current year is 2026/2027.
function currentAcademicYear() {
  const today = new Date()
  const start = today.getMonth() >= 8 ? today.getFullYear() : today.getFullYear() - 1
  return `${start}/${start + 1}`
}

// Only a preview for the form: the backend calculates the status from the grade.
function statusFor(grade) {
  if (grade === '') {
    return 'ENROLLED'
  }
  return Number(grade) >= PASSING_GRADE ? 'PASSED' : 'FAILED'
}

function emptyForm() {
  return { courseUnitId: '', academicYear: currentAcademicYear(), grade: '' }
}

// The student's academic history. The status of each course unit follows from its final grade and
// cannot be chosen. Admins add and remove course units; an admin or the teacher in charge of a
// course unit sets, changes or deletes its grades (the backend checks this again).
export default function AcademicHistorySection({ studentId, onChange }) {
  const { isAdmin } = useAuth()
  const [records, setRecords] = useState([])
  const [courseUnits, setCourseUnits] = useState([])
  const [form, setForm] = useState(emptyForm)
  const [editing, setEditing] = useState(null)
  const [feedback, setFeedback] = useState(null)
  const { confirm, request, answer } = useConfirm()

  const loadRecords = useCallback(
    () =>
      getRecords(studentId)
        .then(setRecords)
        .catch((err) => setFeedback({ error: err.message })),
    [studentId],
  )

  useEffect(() => {
    loadRecords()
    if (isAdmin) {
      getStudent(studentId)
        .then((student) => getCourseUnits(student.degree.id))
        .then(setCourseUnits)
        .catch((err) => setFeedback({ error: err.message }))
    }
  }, [studentId, loadRecords, isAdmin])

  // Runs a change; on success reloads the history and the profile, on error keeps everything as it was.
  async function run(action, success, place) {
    setFeedback(null)
    try {
      await action()
      setFeedback({ success, place })
      await loadRecords()
      onChange()
      return true
    } catch (err) {
      setFeedback({ error: err.message, place })
      return false
    }
  }

  const selectedUnit = courseUnits.find((unit) => String(unit.id) === form.courseUnitId)

  async function handleAdd(event) {
    event.preventDefault()
    const record = {
      courseUnitId: Number(form.courseUnitId),
      academicYear: form.academicYear,
      grade: form.grade === '' ? null : Number(form.grade),
    }
    if (await run(() => addRecord(studentId, record), `${selectedUnit.code} added to the history.`, 'form')) {
      setForm(emptyForm())
    }
  }

  async function handleSaveGrade(event) {
    event.preventDefault()
    if (await run(() => changeGrade(editing.id, Number(editing.grade)), 'Grade saved.', 'table')) {
      setEditing(null)
    }
  }

  async function handleDeleteGrade(record) {
    const confirmed = await confirm({
      title: `Delete the final grade of ${record.courseUnit.code}?`,
      message: `The grade ${record.grade} of ${record.academicYear} is deleted and the status goes back to Enrolled.`,
      confirmLabel: 'Delete grade',
    })
    if (confirmed) {
      await run(() => deleteGrade(record.id), `Grade of ${record.courseUnit.code} deleted.`, 'table')
    }
  }

  async function handleRemove(record) {
    const withGrade = record.grade == null ? '' : `, with its grade ${record.grade},`
    const confirmed = await confirm({
      title: `Remove ${record.courseUnit.code} from the history?`,
      message: `The ${record.academicYear} enrolment${withGrade} is removed. This cannot be undone.`,
      confirmLabel: 'Remove',
    })
    if (confirmed) {
      await run(() => deleteRecord(record.id), `${record.courseUnit.code} removed from the history.`, 'table')
    }
  }

  function alertFor(place) {
    if (!feedback || feedback.place !== place) {
      return null
    }
    return feedback.error ? (
      <p className="alert alert-error">{feedback.error}</p>
    ) : (
      <p className="alert alert-success">{feedback.success}</p>
    )
  }

  return (
    <section>
      <h2>Academic history</h2>
      {feedback?.error && !feedback.place && <p className="alert alert-error">{feedback.error}</p>}
      {alertFor('table')}
      {records.length === 0 ? (
        <p className="muted">No academic records yet.</p>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Year</th>
                <th>Course unit</th>
                <th>Status</th>
                <th className="number">Grade</th>
                <th />
              </tr>
            </thead>
            <tbody>
              {records.map((record) => (
                <tr key={record.id}>
                  <td className="small">
                    {record.academicYear} S{record.semester}
                  </td>
                  <td>
                    <strong>{record.courseUnit.code}</strong>{' '}
                    <span className="muted small">{record.courseUnit.name}</span>
                  </td>
                  <td>
                    <span className={STATUS_BADGE[record.status]}>{STATUS_LABEL[record.status]}</span>
                  </td>
                  <td className="number">
                    {editing?.id === record.id ? (
                      <form onSubmit={handleSaveGrade} className="actions">
                        <input
                          type="number"
                          min="0"
                          max="20"
                          step="1"
                          aria-label={`Final grade of ${record.courseUnit.code}`}
                          value={editing.grade}
                          onChange={(event) => setEditing({ ...editing, grade: event.target.value })}
                          required
                          autoFocus
                        />
                        <button type="submit" className="btn-small">
                          Save
                        </button>
                        <button type="button" className="btn-small btn-secondary" onClick={() => setEditing(null)}>
                          Cancel
                        </button>
                      </form>
                    ) : (
                      (record.grade ?? '–')
                    )}
                  </td>
                  <td>
                    <div className="actions">
                      {record.canEditGrade && editing?.id !== record.id && (
                        <button
                          type="button"
                          className="btn-small btn-secondary"
                          onClick={() => setEditing({ id: record.id, grade: record.grade ?? '' })}
                        >
                          {record.grade == null ? 'Add grade' : 'Edit grade'}
                        </button>
                      )}
                      {record.canEditGrade && record.grade != null && (
                        <button type="button" className="btn-small btn-danger" onClick={() => handleDeleteGrade(record)}>
                          Delete grade
                        </button>
                      )}
                      {record.canRemove && (
                        <button type="button" className="btn-small btn-danger" onClick={() => handleRemove(record)}>
                          Remove
                        </button>
                      )}
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      <p className="muted small">
        The status is calculated from the final grade: Passed from 10, Failed below 10, Enrolled while there is no grade.
        The teacher in charge of a course unit can change its grades.
      </p>

      {isAdmin && (
        <>
          <h3 style={{ marginTop: 16 }}>Add a course unit</h3>
          <form onSubmit={handleAdd}>
            <div className="form-grid">
              <label>
                Course unit
                <select
                  value={form.courseUnitId}
                  onChange={(event) => setForm({ ...form, courseUnitId: event.target.value })}
                  required
                >
                  <option value="">Choose a course unit</option>
                  {courseUnits.map((unit) => (
                    <option key={unit.id} value={unit.id}>
                      {unit.code} – {unit.name}
                    </option>
                  ))}
                </select>
              </label>
              <label>
                Academic year
                <input
                  value={form.academicYear}
                  onChange={(event) => setForm({ ...form, academicYear: event.target.value })}
                  placeholder="2025/2026"
                  required
                />
              </label>
              <label>
                Final grade (0–20, optional)
                <input
                  type="number"
                  min="0"
                  max="20"
                  step="1"
                  value={form.grade}
                  onChange={(event) => setForm({ ...form, grade: event.target.value })}
                  placeholder="Still enrolled"
                />
              </label>
            </div>
            <p className="muted small">
              {selectedUnit ? `Semester ${selectedUnit.semester} (from the course unit) · ` : ''}
              Status: {STATUS_LABEL[statusFor(form.grade)]} (calculated from the grade)
            </p>
            <div className="actions">
              <button type="submit">Add to history</button>
            </div>
            {alertFor('form')}
          </form>
        </>
      )}
      <ConfirmDialog request={request} onAnswer={answer} />
    </section>
  )
}
