import { useEffect, useRef, useState } from 'react'
import { shortTime, timeRange } from './calendarDates.js'

const MAX_TITLE = 100
const MAX_DESCRIPTION = 1000

function initialForm(initial, courseUnits) {
  const onlyUnit = courseUnits.length === 1 ? courseUnits[0].id : ''
  return {
    courseUnitId: String(initial.courseUnit?.id ?? onlyUnit),
    degreeId: String(initial.degree?.id ?? ''),
    title: initial.title ?? '',
    date: initial.date ?? '',
    startTime: shortTime(initial.startTime),
    endTime: shortTime(initial.endTime),
    description: initial.description ?? '',
  }
}

// True when two assessments of the same degree on the same day overlap (start A before end B and
// start B before end A; one without times takes the whole day). The backend checks this again,
// also against assessments this teacher cannot see.
function overlaps(form, other) {
  if (!form.startTime || other.allDay) {
    return true
  }
  return form.startTime < shortTime(other.endTime) && shortTime(other.startTime) < form.endTime
}

// Creates or changes an assessment. Errors are shown next to their fields and the form stays
// open until the assessment is saved.
export default function AssessmentForm({ initial, courseUnits, events, onSave, onClose }) {
  const dialogRef = useRef(null)
  const [form, setForm] = useState(() => initialForm(initial, courseUnits))
  const [errors, setErrors] = useState({})
  const [serverError, setServerError] = useState(null)
  const [saving, setSaving] = useState(false)

  useEffect(() => {
    dialogRef.current.showModal()
  }, [])

  const unit = courseUnits.find((candidate) => String(candidate.id) === form.courseUnitId)
  const degrees = unit?.degrees ?? []
  const degreeId = degrees.length === 1 ? String(degrees[0].id) : form.degreeId

  function handleChange(event) {
    const { name, value } = event.target
    const next = { ...form, [name]: value }
    if (name === 'courseUnitId') {
      next.degreeId = ''
    }
    setForm(next)
    setErrors({ ...errors, [name]: undefined })
  }

  function validate() {
    const found = {}
    if (!unit) {
      found.courseUnitId = 'Choose the course unit.'
    } else if (!degreeId) {
      found.degreeId = `${unit.code} is part of several degrees: choose the degree of this assessment.`
    }
    if (!form.title.trim()) {
      found.title = 'The title is required.'
    } else if (form.title.trim().length > MAX_TITLE) {
      found.title = `At most ${MAX_TITLE} characters.`
    }
    if (!form.date) {
      found.date = 'The date is required.'
    }
    if (form.startTime && !form.endTime) {
      found.endTime = 'With a start time, the end time is required.'
    } else if (!form.startTime && form.endTime) {
      found.startTime = 'An end time needs a start time.'
    } else if (form.startTime && form.endTime <= form.startTime) {
      found.endTime = 'The end time must be after the start time.'
    }
    if (form.description.length > MAX_DESCRIPTION) {
      found.description = `At most ${MAX_DESCRIPTION} characters.`
    }
    if (!found.date && !found.endTime && !found.startTime && degreeId) {
      const clash = events.find(
        (other) =>
          other.id !== initial.id &&
          String(other.degree.id) === degreeId &&
          other.date === form.date &&
          overlaps(form, other),
      )
      if (clash) {
        found.endTime = `It overlaps "${clash.title}" (${clash.courseUnit.code}, ${timeRange(clash)}). Assessments of the same degree cannot overlap.`
      }
    }
    return found
  }

  async function handleSubmit(event) {
    event.preventDefault()
    setServerError(null)
    const found = validate()
    setErrors(found)
    if (Object.keys(found).length > 0) {
      return
    }
    setSaving(true)
    try {
      await onSave({
        courseUnitId: Number(form.courseUnitId),
        degreeId: Number(degreeId),
        title: form.title.trim(),
        date: form.date,
        startTime: form.startTime || null,
        endTime: form.endTime || null,
        description: form.description.trim() || null,
      })
    } catch (err) {
      setServerError(err.message)
    } finally {
      setSaving(false)
    }
  }

  function fieldError(name) {
    return errors[name] ? (
      <span id={`${name}-error`} className="field-error">
        {errors[name]}
      </span>
    ) : null
  }

  const describedBy = (name) => (errors[name] ? `${name}-error` : undefined)

  return (
    <dialog
      ref={dialogRef}
      className="modal modal-wide"
      aria-labelledby="assessment-form-title"
      onCancel={(event) => {
        event.preventDefault()
        onClose()
      }}
    >
      <h2 id="assessment-form-title">{initial.id ? 'Edit assessment' : 'New assessment'}</h2>
      <form onSubmit={handleSubmit} noValidate>
        <div className="form-grid">
          <label>
            Course unit
            <select
              name="courseUnitId"
              value={form.courseUnitId}
              onChange={handleChange}
              aria-invalid={Boolean(errors.courseUnitId)}
              aria-describedby={describedBy('courseUnitId')}
            >
              <option value="">Choose</option>
              {courseUnits.map((candidate) => (
                <option key={candidate.id} value={candidate.id}>
                  {candidate.code} – {candidate.name}
                </option>
              ))}
            </select>
            {fieldError('courseUnitId')}
          </label>
          <label>
            Degree
            {degrees.length > 1 ? (
              <select
                name="degreeId"
                value={form.degreeId}
                onChange={handleChange}
                aria-invalid={Boolean(errors.degreeId)}
                aria-describedby={describedBy('degreeId')}
              >
                <option value="">Choose</option>
                {degrees.map((degree) => (
                  <option key={degree.id} value={degree.id}>
                    {degree.code} – {degree.name}
                  </option>
                ))}
              </select>
            ) : (
              <input value={degrees[0] ? `${degrees[0].code} – ${degrees[0].name}` : ''} disabled />
            )}
            {fieldError('degreeId')}
          </label>
        </div>
        <label>
          Title
          <input
            name="title"
            value={form.title}
            onChange={handleChange}
            maxLength={MAX_TITLE}
            placeholder="e.g. Teste 1, Ficha de avaliação, Trabalho de grupo"
            aria-invalid={Boolean(errors.title)}
            aria-describedby={describedBy('title')}
            autoFocus
          />
          {fieldError('title')}
        </label>
        <div className="form-grid">
          <label>
            Date
            <input
              name="date"
              type="date"
              value={form.date}
              onChange={handleChange}
              aria-invalid={Boolean(errors.date)}
              aria-describedby={describedBy('date')}
            />
            {fieldError('date')}
          </label>
          <label>
            Start time (optional)
            <input
              name="startTime"
              type="time"
              step="300"
              value={form.startTime}
              onChange={handleChange}
              aria-invalid={Boolean(errors.startTime)}
              aria-describedby={describedBy('startTime')}
            />
            {fieldError('startTime')}
          </label>
          <label>
            End time
            <input
              name="endTime"
              type="time"
              step="300"
              value={form.endTime}
              onChange={handleChange}
              aria-invalid={Boolean(errors.endTime)}
              aria-describedby={describedBy('endTime')}
            />
            {fieldError('endTime')}
          </label>
        </div>
        <p className="muted small">Without times, the assessment takes the whole day.</p>
        <label>
          Description (optional)
          <textarea
            name="description"
            rows={3}
            value={form.description}
            onChange={handleChange}
            maxLength={MAX_DESCRIPTION}
            aria-invalid={Boolean(errors.description)}
            aria-describedby={describedBy('description')}
          />
          {fieldError('description')}
        </label>
        {serverError && <p className="alert alert-error">{serverError}</p>}
        <div className="actions modal-actions">
          <button type="button" className="btn-secondary" onClick={onClose}>
            Cancel
          </button>
          <button type="submit" disabled={saving}>
            {saving ? 'Saving…' : 'Save'}
          </button>
        </div>
      </form>
    </dialog>
  )
}
