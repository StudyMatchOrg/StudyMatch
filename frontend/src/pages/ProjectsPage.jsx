import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import ConfirmDialog from '../components/ConfirmDialog.jsx'
import { useConfirm } from '../components/useConfirm.js'
import { deleteProject, getProjects } from '../services/projectsApi.js'

export default function ProjectsPage() {
  const [projects, setProjects] = useState(null)
  const [error, setError] = useState(null)
  const [message, setMessage] = useState(null)
  const { confirm, request, answer } = useConfirm()

  const loadProjects = useCallback(
    () =>
      getProjects()
        .then(setProjects)
        .catch((err) => setError(err.message)),
    [],
  )

  useEffect(() => {
    loadProjects()
  }, [loadProjects])

  async function handleDelete(project) {
    const confirmed = await confirm({
      title: `Delete ${project.name}?`,
      message: 'The project and its list of students and competencies are deleted. This cannot be undone.',
    })
    if (!confirmed) {
      return
    }
    setError(null)
    setMessage(null)
    try {
      await deleteProject(project.id)
      setMessage(`Project ${project.name} deleted.`)
      await loadProjects()
    } catch (err) {
      setError(err.message)
    }
  }

  return (
    <>
      <div className="page-header">
        <h1>Projects</h1>
        <Link className="btn" to="/projects/new">
          New project
        </Link>
      </div>
      <p className="muted">
        A project is where groups are formed: which students take part, the group size and the competencies that
        matter.
      </p>

      {message && <p className="alert alert-success">{message}</p>}
      {error && <p className="alert alert-error">{error}</p>}

      <section>
        {projects?.length === 0 && <p className="muted">No projects yet. Create one to form groups.</p>}
        {projects?.length > 0 && (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Project</th>
                  <th>Course unit</th>
                  <th>Year</th>
                  <th className="number">Group size</th>
                  <th className="number">Students</th>
                  <th>Teacher</th>
                  <th>Created</th>
                  <th />
                </tr>
              </thead>
              <tbody>
                {projects.map((project) => (
                  <tr key={project.id}>
                    <td>
                      <Link to={`/projects/${project.id}`}>{project.name}</Link>
                    </td>
                    <td>{project.courseUnitCode ?? <span className="muted">–</span>}</td>
                    <td>{project.academicYear ?? <span className="muted">–</span>}</td>
                    <td className="number">{project.groupSize}</td>
                    <td className="number">{project.studentCount}</td>
                    <td>{project.ownerName}</td>
                    <td>{new Date(project.createdAt).toLocaleDateString('en-GB')}</td>
                    <td>
                      <button
                        type="button"
                        className="btn-small btn-danger"
                        onClick={() => handleDelete(project)}
                        aria-label={`Delete ${project.name}`}
                      >
                        Delete
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        <p className="muted small">
          A project whose groups were already generated is kept, so that its saved groups can still be consulted.
        </p>
      </section>
      <ConfirmDialog request={request} onAnswer={answer} />
    </>
  )
}
