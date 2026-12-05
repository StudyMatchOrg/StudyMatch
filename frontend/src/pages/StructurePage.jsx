import { useCallback, useEffect, useState } from 'react'
import ConfirmDialog from '../components/ConfirmDialog.jsx'
import CourseUnitStaffForm from '../components/structure/CourseUnitStaffForm.jsx'
import { useConfirm } from '../components/useConfirm.js'
import {
  createCourseUnit,
  createDegree,
  deleteCourseUnit,
  deleteDegree,
  findCourseUnits,
  getCourseUnits,
  getDegrees,
  updateCourseUnit,
  updateCourseUnitStaff,
  updateDegree,
} from '../services/academicApi.js'
import { getAccounts } from '../services/accountsApi.js'

const EMPTY_DEGREE = { id: null, code: '', name: '' }
const EMPTY_COURSE_UNIT = { id: null, code: '', name: '', ects: 6, curricularYear: 1, semester: 1, degreeIds: [] }
const NO_FILTERS = { code: '', name: '', degreeId: '', ects: '', curricularYear: '', semester: '' }

function teacherNames(unit) {
  const names = unit.teachers.map((t) => t.displayName)
  return unit.coordinator ? [`${unit.coordinator.displayName} (in charge)`, ...names] : names
}

// Admin only: degrees and course units (UC3 to UC6), and who teaches each course unit.
export default function StructurePage() {
  const [degrees, setDegrees] = useState([])
  const [allCourseUnits, setAllCourseUnits] = useState([])
  const [courseUnits, setCourseUnits] = useState([])
  const [teachers, setTeachers] = useState([])
  const [filters, setFilters] = useState(NO_FILTERS)
  const [degree, setDegree] = useState(EMPTY_DEGREE)
  const [courseUnit, setCourseUnit] = useState(EMPTY_COURSE_UNIT)
  const [staffUnit, setStaffUnit] = useState(null)
  const [message, setMessage] = useState(null)
  const [error, setError] = useState(null)
  const { confirm, request, answer } = useConfirm()

  const loadStructure = useCallback(
    () =>
      Promise.all([getDegrees(), getCourseUnits()])
        .then(([loadedDegrees, units]) => {
          setDegrees(loadedDegrees)
          setAllCourseUnits(units)
        })
        .catch((err) => setError(err.message)),
    [],
  )

  const loadCourseUnits = useCallback(
    () =>
      findCourseUnits(filters)
        .then(setCourseUnits)
        .catch((err) => setError(err.message)),
    [filters],
  )

  useEffect(() => {
    loadStructure()
    getAccounts()
      .then((accounts) => setTeachers(accounts.filter((account) => account.role === 'TEACHER')))
      .catch((err) => setError(err.message))
  }, [loadStructure])

  // Filters as the user types, waiting a moment between key presses.
  useEffect(() => {
    const timer = setTimeout(loadCourseUnits, 250)
    return () => clearTimeout(timer)
  }, [loadCourseUnits])

  async function save(action, success, reset) {
    setError(null)
    setMessage(null)
    try {
      await action()
      setMessage(success)
      reset()
      await Promise.all([loadStructure(), loadCourseUnits()])
    } catch (err) {
      setError(err.message)
    }
  }

  async function remove(label, explanation, action) {
    const confirmed = await confirm({ title: `Delete ${label}?`, message: `${explanation} This cannot be undone.` })
    if (confirmed) {
      await save(action, `${label} deleted.`, () => {})
    }
  }

  // Degrees

  function handleSaveDegree(event) {
    event.preventDefault()
    const body = { code: degree.code, name: degree.name }
    const code = degree.code.trim().toUpperCase()
    void save(
      () => (degree.id ? updateDegree(degree.id, body) : createDegree(body)),
      degree.id ? `Degree ${code} saved.` : `Degree ${code} created.`,
      () => setDegree(EMPTY_DEGREE),
    )
  }

  function handleDeleteDegree(d) {
    void remove(`degree ${d.code}`, 'A degree can only be deleted while no students or course units use it.', () =>
      deleteDegree(d.id),
    )
  }

  // Course units

  function handleSaveCourseUnit(event) {
    event.preventDefault()
    const body = {
      code: courseUnit.code,
      name: courseUnit.name,
      ects: Number(courseUnit.ects),
      curricularYear: Number(courseUnit.curricularYear),
      semester: Number(courseUnit.semester),
      degreeIds: courseUnit.degreeIds,
    }
    const code = courseUnit.code.trim().toUpperCase()
    void save(
      () => (courseUnit.id ? updateCourseUnit(courseUnit.id, body) : createCourseUnit(body)),
      courseUnit.id ? `Course unit ${code} saved.` : `Course unit ${code} created.`,
      () => setCourseUnit(EMPTY_COURSE_UNIT),
    )
  }

  function handleDeleteCourseUnit(unit) {
    void remove(
      `course unit ${unit.code}`,
      'A course unit can only be deleted while no academic records, weights, projects or assessments use it.',
      () => deleteCourseUnit(unit.id),
    )
  }

  function startEditCourseUnit(unit) {
    setError(null)
    setMessage(null)
    setCourseUnit({
      id: unit.id,
      code: unit.code,
      name: unit.name,
      ects: unit.ects,
      curricularYear: unit.curricularYear,
      semester: unit.semester,
      degreeIds: unit.degreeIds,
    })
  }

  function handleSaveStaff(coordinatorId, teacherIds) {
    void save(
      () => updateCourseUnitStaff(staffUnit.id, coordinatorId, teacherIds),
      `Teachers of ${staffUnit.code} saved.`,
      () => setStaffUnit(null),
    )
  }

  function toggleDegree(degreeId) {
    const ids = courseUnit.degreeIds.includes(degreeId)
      ? courseUnit.degreeIds.filter((id) => id !== degreeId)
      : [...courseUnit.degreeIds, degreeId]
    setCourseUnit({ ...courseUnit, degreeIds: ids })
  }

  function handleCourseUnitChange(event) {
    setCourseUnit({ ...courseUnit, [event.target.name]: event.target.value })
  }

  function handleFilter(event) {
    setFilters({ ...filters, [event.target.name]: event.target.value })
  }

  const years = [...new Set(allCourseUnits.map((unit) => unit.curricularYear))].sort((a, b) => a - b)
  const filtered = Object.values(filters).some((value) => value !== '')

  return (
    <>
      <h1>Degrees and course units</h1>
      {message && <p className="alert alert-success">{message}</p>}
      {error && <p className="alert alert-error">{error}</p>}

      <section>
        <h2>Degrees</h2>
        <div className="table-wrap">
          <table>
            <tbody>
              {degrees.map((d) => (
                <tr key={d.id}>
                  <td>
                    <strong>{d.code}</strong>
                  </td>
                  <td>{d.name}</td>
                  <td>
                    <div className="actions">
                      <button type="button" className="btn-small btn-secondary" onClick={() => setDegree(d)}>
                        Edit
                      </button>
                      <button type="button" className="btn-small btn-danger" onClick={() => handleDeleteDegree(d)}>
                        Delete
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        <h3>{degree.id ? `Edit degree ${degree.code}` : 'New degree'}</h3>
        <form onSubmit={handleSaveDegree}>
          <div className="form-grid">
            <label>
              Code
              <input value={degree.code} onChange={(e) => setDegree({ ...degree, code: e.target.value })} required />
            </label>
            <label>
              Name
              <input value={degree.name} onChange={(e) => setDegree({ ...degree, name: e.target.value })} required />
            </label>
          </div>
          <div className="actions">
            <button type="submit">{degree.id ? 'Save changes' : 'Create degree'}</button>
            {degree.id && (
              <button type="button" className="btn-secondary" onClick={() => setDegree(EMPTY_DEGREE)}>
                Cancel
              </button>
            )}
          </div>
        </form>
      </section>

      <section>
        <h2>Course units</h2>
        <div className="filters">
          <label>
            Code
            <input name="code" value={filters.code} onChange={handleFilter} placeholder="e.g. AED" />
          </label>
          <label>
            Name
            <input name="name" value={filters.name} onChange={handleFilter} placeholder="e.g. dados" />
          </label>
          <label>
            Degree
            <select name="degreeId" value={filters.degreeId} onChange={handleFilter}>
              <option value="">All</option>
              {degrees.map((d) => (
                <option key={d.id} value={d.id}>
                  {d.code}
                </option>
              ))}
            </select>
          </label>
          <label>
            ECTS
            <input name="ects" type="number" min="0.5" step="0.5" value={filters.ects} onChange={handleFilter} />
          </label>
          <label>
            Year
            <select name="curricularYear" value={filters.curricularYear} onChange={handleFilter}>
              <option value="">All</option>
              {years.map((year) => (
                <option key={year} value={year}>
                  {year}
                </option>
              ))}
            </select>
          </label>
          <label>
            Semester
            <select name="semester" value={filters.semester} onChange={handleFilter}>
              <option value="">Both</option>
              <option value="1">1</option>
              <option value="2">2</option>
            </select>
          </label>
        </div>
        <div className="actions">
          <strong>
            {courseUnits.length} {courseUnits.length === 1 ? 'course unit' : 'course units'}
          </strong>
          <button
            type="button"
            className="btn-secondary btn-small"
            onClick={() => setFilters(NO_FILTERS)}
            disabled={!filtered}
          >
            Clear filters
          </button>
        </div>

        {courseUnits.length === 0 ? (
          <p className="muted">{filtered ? 'No course units match the filters.' : 'No course units yet.'}</p>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Code</th>
                  <th>Name</th>
                  <th className="number">ECTS</th>
                  <th className="number">Year</th>
                  <th className="number">Semester</th>
                  <th>Degrees</th>
                  <th>Teachers</th>
                  <th />
                </tr>
              </thead>
              <tbody>
                {courseUnits.map((u) => (
                  <tr key={u.id}>
                    <td>
                      <strong>{u.code}</strong>
                    </td>
                    <td>{u.name}</td>
                    <td className="number">{u.ects}</td>
                    <td className="number">{u.curricularYear}</td>
                    <td className="number">{u.semester}</td>
                    <td>{u.degreeCodes.join(', ')}</td>
                    <td className="small">{teacherNames(u).join(', ') || <span className="muted">–</span>}</td>
                    <td>
                      <div className="actions">
                        <button type="button" className="btn-small btn-secondary" onClick={() => startEditCourseUnit(u)}>
                          Edit
                        </button>
                        <button type="button" className="btn-small btn-secondary" onClick={() => setStaffUnit(u)}>
                          Teachers
                        </button>
                        <button type="button" className="btn-small btn-danger" onClick={() => handleDeleteCourseUnit(u)}>
                          Delete
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {staffUnit && (
          <CourseUnitStaffForm
            key={staffUnit.id}
            courseUnit={staffUnit}
            teachers={teachers}
            onSave={handleSaveStaff}
            onCancel={() => setStaffUnit(null)}
          />
        )}

        <h3>{courseUnit.id ? `Edit course unit ${courseUnit.code}` : 'New course unit'}</h3>
        <form onSubmit={handleSaveCourseUnit}>
          <div className="form-grid">
            <label>
              Code
              <input name="code" value={courseUnit.code} onChange={handleCourseUnitChange} required />
            </label>
            <label>
              Name
              <input name="name" value={courseUnit.name} onChange={handleCourseUnitChange} required />
            </label>
            <label>
              ECTS
              <input name="ects" type="number" min="0.5" step="0.5" value={courseUnit.ects} onChange={handleCourseUnitChange} required />
            </label>
            <label>
              Curricular year
              <input
                name="curricularYear"
                type="number"
                min="1"
                value={courseUnit.curricularYear}
                onChange={handleCourseUnitChange}
                required
              />
            </label>
            <label>
              Semester
              <select name="semester" value={courseUnit.semester} onChange={handleCourseUnitChange}>
                <option value="1">1</option>
                <option value="2">2</option>
              </select>
            </label>
          </div>
          <div className="chips">
            <span className="small muted">Degrees:</span>
            {degrees.map((d) => (
              <label key={d.id} className="inline">
                <input type="checkbox" checked={courseUnit.degreeIds.includes(d.id)} onChange={() => toggleDegree(d.id)} />
                {d.code}
              </label>
            ))}
          </div>
          {courseUnit.id && (
            <p className="muted small">
              Students keep the semester in which they took the course unit, even if its semester changes here.
            </p>
          )}
          <div className="actions">
            <button type="submit">{courseUnit.id ? 'Save changes' : 'Create course unit'}</button>
            {courseUnit.id && (
              <button type="button" className="btn-secondary" onClick={() => setCourseUnit(EMPTY_COURSE_UNIT)}>
                Cancel
              </button>
            )}
          </div>
        </form>
      </section>
      <ConfirmDialog request={request} onAnswer={answer} />
    </>
  )
}
