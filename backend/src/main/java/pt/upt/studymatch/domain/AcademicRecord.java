package pt.upt.studymatch.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import pt.upt.studymatch.exception.BusinessRuleException;

/**
 * One attempt of a student at a course unit in a given academic year (an enrolment), with its
 * final grade once there is one. A student can have several records for the same course unit
 * (failed and repeated, or grade improvement), but only one per academic year.
 *
 * <p>The semester comes from the course unit when the student enrols and is then kept, so later
 * changes to the course unit do not rewrite the history. The status is never chosen: it follows
 * from the final grade ({@link RecordStatus#forGrade(Integer)}).
 */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(
        columnNames = {"student_id", "course_unit_id", "academic_year", "semester"}))
public class AcademicRecord {

    public static final int MIN_GRADE = 0;
    public static final int PASSING_GRADE = 10;
    public static final int MAX_GRADE = 20;

    private static final Pattern ACADEMIC_YEAR = Pattern.compile("(\\d{4})/(\\d{4})");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @ManyToOne(optional = false)
    @JoinColumn(name = "course_unit_id", nullable = false)
    private CourseUnit courseUnit;

    @Column(name = "academic_year", nullable = false, length = 9)
    private String academicYear;

    @Column(nullable = false)
    private int semester;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private RecordStatus status;

    private Integer grade;

    protected AcademicRecord() {
        // required by JPA
    }

    /**
     * Enrols a student in a course unit: the semester is the course unit's, and the status follows
     * from the final grade, if there is one already (e.g. when registering earlier years).
     */
    public AcademicRecord(Student student, CourseUnit courseUnit, String academicYear, Integer grade) {
        this(student, courseUnit, academicYear, courseUnit.getSemester(), RecordStatus.forGrade(grade), grade);
    }

    /**
     * A record with a semester of its own, for history from before the semester was taken from the
     * course unit (demo data and tests). The status must still match the grade.
     */
    public AcademicRecord(Student student, CourseUnit courseUnit, String academicYear, int semester,
            RecordStatus status, Integer grade) {
        if (!courseUnit.belongsTo(student.getDegree())) {
            throw new BusinessRuleException("Course unit " + courseUnit.getCode()
                    + " is not part of the degree " + student.getDegree().getCode());
        }
        validateAcademicYear(academicYear);
        if (semester != 1 && semester != 2) {
            throw new BusinessRuleException("Semester must be 1 or 2");
        }
        validateResult(status, grade);
        this.student = student;
        this.courseUnit = courseUnit;
        this.academicYear = academicYear;
        this.semester = semester;
        this.status = status;
        this.grade = grade;
    }

    /**
     * Checks the semester and status that a client (form, API call or CSV line) sent along with a
     * new record. Both are optional, but if present they must be the ones the record will get,
     * so a client can never choose them.
     */
    public static void checkClientValues(CourseUnit courseUnit, Integer semester, RecordStatus status, Integer grade) {
        if (semester != null && semester != courseUnit.getSemester()) {
            throw new BusinessRuleException("The semester is taken from the course unit: " + courseUnit.getCode()
                    + " is taught in semester " + courseUnit.getSemester() + ", not " + semester);
        }
        if (status != null) {
            validateResult(status, grade);
        }
    }

    /** Sets or changes the final grade; the status follows (PASSED from 10, otherwise FAILED). */
    public void changeGrade(int newGrade) {
        validateGrade(newGrade);
        this.grade = newGrade;
        this.status = RecordStatus.forGrade(newGrade);
    }

    /** Deletes the final grade: the student is enrolled again, without a result. */
    public void removeGrade() {
        this.grade = null;
        this.status = RecordStatus.ENROLLED;
    }

    // Also used by GroupingContext, so a project's academic year follows the same rule.
    static void validateAcademicYear(String academicYear) {
        Matcher matcher = academicYear == null ? null : ACADEMIC_YEAR.matcher(academicYear);
        if (matcher == null || !matcher.matches()
                || Integer.parseInt(matcher.group(2)) != Integer.parseInt(matcher.group(1)) + 1) {
            throw new BusinessRuleException("Academic year must look like 2025/2026, but was " + academicYear);
        }
    }

    private static void validateResult(RecordStatus status, Integer grade) {
        if (status == null) {
            throw new BusinessRuleException("Status is required");
        }
        if (status == RecordStatus.ENROLLED) {
            if (grade != null) {
                throw new BusinessRuleException("An ENROLLED record cannot have a grade yet");
            }
            return;
        }
        if (grade == null) {
            throw new BusinessRuleException("A " + status + " record needs a grade");
        }
        validateGrade(grade);
        if (status == RecordStatus.PASSED && grade < PASSING_GRADE) {
            throw new BusinessRuleException("A PASSED record needs a grade of at least 10, but was " + grade);
        }
        if (status == RecordStatus.FAILED && grade >= PASSING_GRADE) {
            throw new BusinessRuleException("A FAILED record needs a grade below 10, but was " + grade);
        }
    }

    private static void validateGrade(int grade) {
        if (grade < MIN_GRADE || grade > MAX_GRADE) {
            throw new BusinessRuleException("Grade must be between 0 and 20, but was " + grade);
        }
    }

    /** True when the record has a final grade, i.e. it is evidence for the student profile. */
    public boolean hasGrade() {
        return grade != null;
    }

    public Long getId() {
        return id;
    }

    public Student getStudent() {
        return student;
    }

    public CourseUnit getCourseUnit() {
        return courseUnit;
    }

    public String getAcademicYear() {
        return academicYear;
    }

    public int getSemester() {
        return semester;
    }

    public RecordStatus getStatus() {
        return status;
    }

    public Integer getGrade() {
        return grade;
    }
}
