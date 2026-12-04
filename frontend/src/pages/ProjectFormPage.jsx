import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { useAuth } from '../auth/useAuth.js'
import { getCourseUnits } from '../services/academicApi.js'
import { getCompetencies } from '../services/competenciesApi.js'
import { createProject, getCandidates, getProject, updateProject } from '../services/projectsApi.js'

const ACADEMIC_YEAR = /^\d{4}\/\d{4}$/

// The academic year running now, e.g. 2026/2027 from September 2026 to August 2027.
function currentAcademicYear() {
  const today = new Date()
  const start = today.getMonth() >= 8 ? today.getFullYear() : today.getFullYear() - 1
  return `${start}/${start + 1}`
}

const NEW_PROJECT = {
  name: '',
  description: '',
  courseUnitId: '',
  academicYear: currentAcademicYear(),
  groupSize: 5,
}

// Creates a project (no id in the URL) or edits one. A project belongs to a course unit the user
// teaches (an admin may choose any), and only students enrolled in it that year can take part. The
// backend checks the same rules.
export default function ProjectFormPage() {
  const { id } = useParams()
  const navigate = useNavigate()
  const { account, isAdmin } = useAuth()
  const [project, setProject] = useState(NEW_PROJECT)
  const [selected, setSelected] = useState(new Set())
  const [importance, setImportance] = useState({})
  const [courseUnits, setCourseUnits] = useState(null)
  const [competencies, setCompetencies] = useState([])
  const [candidates, setCandidates] = useState(null)
  const [studentFilter, setStudentFilter] = useState('')
  const [error, setError] = useState(null)

  useEffect(() => {
    const teaches = (unit) =>
      isAdmin || unit.coordinator?.id === account.id || unit.teachers.some((teacher) => teacher.id === account.id)
    Promise.all([getCourseUnits(), getCompetencies(), id ? getProject(id) : null])
      .then(([units, loadedCompetencies, existing]) => {
        setCourseUnits(units.filter(teaches))
        setCompetencies(loadedCompetencies)
        if (existing) {
          setProject({
            name: existing.name,
            description: existing.description ?? '',
            courseUnitId: existing.courseUnit?.id ?? '',
            academicYear: existing.academicYear ?? '',
            groupSize: existing.groupSize,
          })
          setSelected(new Set(existing.students.map((s) => s.id)))
          setImportance(Object.fromEntries(existing.competencies.map((c) => [c.competency.id, String(c.importance)])))
        } else {
          // By default every competency matters equally; the teacher adjusts or removes them.
          setImportance(Object.fromEntries(loadedCompetencies.map((c) => [c.id, '1'])))
        }
      })
      .catch((err) => setError(err.message))
  }, [id, account.id, isAdmin])

  // The students who can be chosen: those enrolled in the course unit in the academic year. A new
  // project starts with all of them selected; an edited project keeps its selection.
  useEffect(() => {
    if (!project.courseUnitId || !ACADEMIC_YEAR.test(project.academicYear)) {
      return undefined
    }
    const timer = setTimeout(() => {
      getCandidates(project.courseUnitId, project.academicYear)
        .then((enrolled) => {
          setCandidates(enrolled)
          if (!id) {
            setSelected(new Set(enrolled.map((student) => student.id)))
          }
        })
        .catch((err) => setError(err.message))
    }, 300)
    return () => clearTimeout(timer)
  }, [id, project.courseUnitId, project.academicYear])

  function handleChange(event) {
    setProject({ ...project, [event.target.name]: event.target.value })
  }

  function toggleStudent(studentId) {
    const next = new Set(selected)
    if (next.has(studentId)) {
      next.delete(studentId)
    } else {
      next.add(studentId)
    }
    setSelected(next)
  }

  function toggleCompetency(competencyId) {
    const next = { ...importance }
    if (next[competencyId] === undefined) {
      next[competencyId] = '1'
    } else {
      delete next[competencyId]
    }
    setImportance(next)
  }


  async function handleSubmit(event) {
    event.preventDefault()
    setError(null)
    const body = {
      name: project.name,
      description: project.description,
      courseUnitId: Number(project.courseUnitId),
      academicYear: project.academicYear,
      groupSize: Number(project.groupSize),
      studentIds: chosen,
      competencies: Object.entries(importance).map(([competencyId, value]) => ({
        competencyId: Number(competencyId),
        importance: Number(value),
      })),
    }
    try {
      const saved = id ? await updateProject(id, body) : await createProject(body)
      navigate(`/projects/${saved.id}`)
    } catch (err) {
      setError(err.message)
    }
  }

  const query = studentFilter.trim().toLowerCase()
  const ready = Boolean(project.courseUnitId) && ACADEMIC_YEAR.test(project.academicYear)
  const students = ready ? (candidates ?? []) : []
  const visibleStudents = students.filter(
    (s) => !query || s.name.toLowerCase().includes(query) || s.studentNumber.includes(query),
  )
  const unitCode = courseUnits?.find((unit) => String(unit.id) === String(project.courseUnitId))?.code
  // Only enrolled students are sent; any other selected student (e.g. of a project made before this
  // rule) is left out, with a warning.
  const enrolledIds = new Set(students.map((s) => s.id))
  const chosen = [...selected].filter((studentId) => enrolledIds.has(studentId))
  const leftOut = ready && candidates !== null ? selected.size - chosen.length : 0

  if (courseUnits?.length === 0) {
    return (
      <>
        <p>
          <Link to="/projects">← Back</Link>
        </p>
        <h1>{id ? 'Edit project' : 'New project'}</h1>
        <p className="alert alert-warn">
          Projects are made for the course units you teach, and you do not teach any yet. An administrator can assign
          you to a course unit.
        </p>
      </>
    )
  }

  return (
    <>
      <p>
        <Link to={id ? `/projects/${id}` : '/projects'}>← Back</Link>
      </p>
      <h1>{id ? 'Edit project' : 'New project'}</h1>

      <form onSubmit={handleSubmit}>
        <section>
          <h2>Project</h2>
          <div className="form-grid">
            <label>
              Name
              <input name="name" value={project.name} onChange={handleChange} required />
            </label>
            <label>
              Course unit
              <select name="courseUnitId" value={project.courseUnitId} onChange={handleChange} required>
                <option value="">Choose a course unit you teach</option>
                {(courseUnits ?? []).map((unit) => (
                  <option key={unit.id} value={unit.id}>
                    {unit.code} – {unit.name}
                  </option>
                ))}
              </select>
            </label>
            <label>
              Academic year
              <input
                name="academicYear"
                value={project.academicYear}
                onChange={handleChange}
                placeholder="2026/2027"
                pattern="\d{4}/\d{4}"
                required
              />
            </label>
            <label>
              Group size (2 to 10)
              <input name="groupSize" type="number" min="2" max="10" value={project.groupSize} onChange={handleChange} required />
            </label>
          </div>
          <label>
            Description (optional)
            <textarea name="description" rows="2" value={project.description} onChange={handleChange} />
          </label>
          <p className="muted small">
            Groups have this size when possible. When the students do not divide evenly, some groups have one student
            fewer (e.g. 23 students in groups of 5 give 5 + 5 + 5 + 4 + 4).
          </p>
        </section>

        <section>
          <h2>Students</h2>
          <p className="muted small">Only the students enrolled in the course unit in this academic year can take part.</p>
          <div className="actions">
            <button
              type="button"
              className="btn-secondary"
              disabled={students.length === 0}
              onClick={() => setSelected(new Set(students.map((s) => s.id)))}
            >
              Select all
            </button>
            <button type="button" className="btn-secondary" onClick={() => setSelected(new Set())}>
              Clear
            </button>
            <input
              placeholder="Find a student"
              value={studentFilter}
              onChange={(e) => setStudentFilter(e.target.value)}
            />
            <strong>{chosen.length} selected</strong>
          </div>
          {leftOut > 0 && (
            <p className="alert alert-warn">
              {leftOut} of the selected students are not enrolled in {unitCode} in {project.academicYear}, so they will
              not be in the project.
            </p>
          )}
          {!ready && <p className="muted">Choose the course unit and the academic year to see its students.</p>}
          {ready && candidates !== null && students.length === 0 && (
            <p className="muted">
              No students are enrolled in {unitCode} in {project.academicYear}.
            </p>
          )}
          <div className="check-list">
            {visibleStudents.map((student) => (
              <label key={student.id} className="inline">
                <input type="checkbox" checked={selected.has(student.id)} onChange={() => toggleStudent(student.id)} />
                {student.name} <span className="muted small">{student.studentNumber}</span>
              </label>
            ))}
          </div>
        </section>

        <section>
          <h2>Relevant competencies</h2>
          <p className="muted small">
            Groups are balanced on these competencies. Importance goes from 0.1 (minor) to 1 (essential).
          </p>
          <div className="stack">
            {competencies.map((competency) => (
              <div key={competency.id} className="importance-row">
                <label className="inline">
                  <input
                    type="checkbox"
                    checked={importance[competency.id] !== undefined}
                    onChange={() => toggleCompetency(competency.id)}
                  />
                  {competency.name}
                </label>
                {importance[competency.id] !== undefined && (
                  <input
                    type="number"
                    min="0.1"
                    max="1"
                    step="0.1"
                    aria-label={`Importance of ${competency.name}`}
                    value={importance[competency.id]}
                    onChange={(e) => setImportance({ ...importance, [competency.id]: e.target.value })}
                    required
                  />
                )}
              </div>
            ))}
          </div>
        </section>

        <div className="actions">
          <button type="submit">{id ? 'Save project' : 'Create project'}</button>
          {error && <p className="alert alert-error">{error}</p>}
        </div>
      </form>
    </>
  )
}
