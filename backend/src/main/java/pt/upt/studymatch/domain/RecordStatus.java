package pt.upt.studymatch.domain;

/**
 * State of a student's attempt at a course unit. It is never chosen by hand: it always follows
 * from the final grade (see {@link #forGrade(Integer)}).
 */
public enum RecordStatus {
    /** Currently taking the course unit: no final grade yet. */
    ENROLLED,
    /** Finished with a final grade of at least 10. */
    PASSED,
    /** Finished with a final grade below 10. */
    FAILED;

    /**
     * The status that follows from a final grade on the 0–20 scale: no grade means the student is
     * still enrolled, and {@link AcademicRecord#PASSING_GRADE} (10) or more means passed.
     */
    public static RecordStatus forGrade(Integer grade) {
        if (grade == null) {
            return ENROLLED;
        }
        return grade >= AcademicRecord.PASSING_GRADE ? PASSED : FAILED;
    }
}
