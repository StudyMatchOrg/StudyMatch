package pt.upt.studymatch.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import pt.upt.studymatch.exception.BusinessRuleException;

/**
 * A moment of assessment in the academic calendar (a test, an assignment deadline...) of a course
 * unit, for one of its degrees. It has a date and, optionally, a start and end time; without
 * times it takes the whole day. Assessments are never deleted automatically: once over they are
 * simply past ({@link #hasEndedAt}).
 *
 * <p>Not to be confused with {@link CompetencyAssessment}, a teacher's estimate of a student's level.
 */
@Entity
@Table(indexes = @Index(name = "idx_assessment_event_degree_date", columnList = "degree_id, event_date"))
public class AssessmentEvent {

    public static final int MAX_TITLE_LENGTH = 100;
    public static final int MAX_DESCRIPTION_LENGTH = 1000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "course_unit_id", nullable = false)
    private CourseUnit courseUnit;

    // The degree (curso) the assessment is for: assessments of the same degree cannot overlap.
    @ManyToOne(optional = false)
    @JoinColumn(name = "degree_id", nullable = false)
    private Degree degree;

    @Column(nullable = false, length = MAX_TITLE_LENGTH)
    private String title;

    @Column(name = "event_date", nullable = false)
    private LocalDate date;

    @Column(name = "start_time")
    private LocalTime startTime;

    @Column(name = "end_time")
    private LocalTime endTime;

    @Column(length = MAX_DESCRIPTION_LENGTH)
    private String description;

    // Who scheduled it. If that account is deleted, the assessment stays, without an author.
    @ManyToOne
    @JoinColumn(name = "created_by_id")
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private UserAccount createdBy;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    protected AssessmentEvent() {
        // required by JPA
    }

    public AssessmentEvent(CourseUnit courseUnit, Degree degree, String title, LocalDate date, LocalTime startTime,
            LocalTime endTime, String description, UserAccount createdBy, LocalDateTime now) {
        this.createdBy = createdBy;
        this.createdAt = now;
        change(courseUnit, degree, title, date, startTime, endTime, description, now);
    }

    /** Changes everything but the author, checking the same rules as when it was created. */
    public void change(CourseUnit newCourseUnit, Degree newDegree, String newTitle, LocalDate newDate,
            LocalTime newStartTime, LocalTime newEndTime, String newDescription, LocalDateTime now) {
        if (!newCourseUnit.belongsTo(newDegree)) {
            throw new BusinessRuleException(newDegree.getCode() + " is not one of the degrees of " + newCourseUnit.getCode());
        }
        String cleanTitle = newTitle == null ? "" : newTitle.strip();
        if (cleanTitle.isEmpty()) {
            throw new BusinessRuleException("An assessment needs a title");
        }
        if (cleanTitle.length() > MAX_TITLE_LENGTH) {
            throw new BusinessRuleException("The title can have at most " + MAX_TITLE_LENGTH + " characters");
        }
        if (newDate == null) {
            throw new BusinessRuleException("An assessment needs a date");
        }
        validateTimes(newStartTime, newEndTime);
        String cleanDescription = newDescription == null || newDescription.isBlank() ? null : newDescription.strip();
        if (cleanDescription != null && cleanDescription.length() > MAX_DESCRIPTION_LENGTH) {
            throw new BusinessRuleException("The description can have at most " + MAX_DESCRIPTION_LENGTH + " characters");
        }
        this.courseUnit = newCourseUnit;
        this.degree = newDegree;
        this.title = cleanTitle;
        this.date = newDate;
        this.startTime = newStartTime;
        this.endTime = newEndTime;
        this.description = cleanDescription;
        this.updatedAt = now;
    }

    // Without a start time the assessment takes the whole day. With one, the end time is needed to
    // know which other assessments it overlaps.
    private static void validateTimes(LocalTime start, LocalTime end) {
        if (start == null && end != null) {
            throw new BusinessRuleException("An end time needs a start time");
        }
        if (start != null && end == null) {
            throw new BusinessRuleException("An assessment with a start time needs an end time");
        }
        if (start != null && !end.isAfter(start)) {
            throw new BusinessRuleException("The end time must be after the start time");
        }
    }

    /** True when the assessment has no times and so takes the whole day. */
    public boolean isAllDay() {
        return startTime == null;
    }

    public LocalDateTime startsAt() {
        return isAllDay() ? date.atStartOfDay() : date.atTime(startTime);
    }

    /** The end time, or the end of the day for an assessment without times. */
    public LocalDateTime endsAt() {
        return isAllDay() ? date.plusDays(1).atStartOfDay() : date.atTime(endTime);
    }

    /** True once the assessment is over; one that is taking place is not over yet. */
    public boolean hasEndedAt(LocalDateTime now) {
        return !now.isBefore(endsAt());
    }

    /**
     * True if both are for the same degree on the same day and their times overlap: start A before
     * end B and start B before end A. One that starts exactly when the other ends does not overlap;
     * an assessment without times takes the whole day, so it overlaps everything on that day.
     */
    public boolean overlaps(AssessmentEvent other) {
        if (!degree.getCode().equals(other.degree.getCode()) || !date.equals(other.date)) {
            return false;
        }
        if (isAllDay() || other.isAllDay()) {
            return true;
        }
        return startTime.isBefore(other.endTime) && other.startTime.isBefore(endTime);
    }

    public Long getId() {
        return id;
    }

    public CourseUnit getCourseUnit() {
        return courseUnit;
    }

    public Degree getDegree() {
        return degree;
    }

    public String getTitle() {
        return title;
    }

    public LocalDate getDate() {
        return date;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public String getDescription() {
        return description;
    }

    public UserAccount getCreatedBy() {
        return createdBy;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
