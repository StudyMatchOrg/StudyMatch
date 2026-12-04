import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import ConfirmDialog from '../components/ConfirmDialog.jsx'
import StudentForm from '../components/StudentForm.jsx'
import { useConfirm } from '../components/useConfirm.js'
import { deleteStudent, getStudent, updateStudent } from '../services/studentsApi.js'

export default function EditStudentPage() {
  const studentId = Number(useParams().id)
  const navigate = useNavigate()
  const [student, setStudent] = useState(null)
  const [error, setError] = useState(null)
  const { confirm, request, answer } = useConfirm()

  useEffect(() => {
    getStudent(studentId)
      .then((loaded) =>
        setStudent({
          studentNumber: loaded.studentNumber,
          name: loaded.name,
          email: loaded.email,
          degreeId: loaded.degree.id,
          enrolmentYear: loaded.enrolmentYear,
        }),
      )
      .catch((err) => setError(err.message))
  }, [studentId])

  async function handleSave(changes) {
    await updateStudent(studentId, changes)
    navigate(`/students/${studentId}`)
  }

  async function handleDelete() {
    const confirmed = await confirm({
      title: `Delete ${student.name}?`,
      message: 'Their grades and initial assessments are deleted too. This cannot be undone.',
    })
    if (!confirmed) {
      return
    }
    setError(null)
    try {
      await deleteStudent(studentId)
      navigate('/students')
    } catch (err) {
      setError(err.message)
    }
  }

  return (
    <>
      <p>
        <Link to={`/students/${studentId}`}>← Back to student</Link>
      </p>
      <h1>Edit student</h1>
      <section>
        {error && <p className="alert alert-error">{error}</p>}
        {student && <StudentForm initialStudent={student} submitLabel="Save changes" onSubmit={handleSave} />}
      </section>

      {student && (
        <section>
          <h2>Delete student</h2>
          <p className="muted small">
            Removes the student with their academic history and initial assessments. Students who are in saved groups
            cannot be deleted, so that earlier groups stay complete.
          </p>
          <button type="button" className="btn-danger" onClick={handleDelete}>
            Delete student
          </button>
        </section>
      )}
      <ConfirmDialog request={request} onAnswer={answer} />
    </>
  )
}
