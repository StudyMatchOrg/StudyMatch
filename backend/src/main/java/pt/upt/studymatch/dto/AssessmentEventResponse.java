package pt.upt.studymatch.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import pt.upt.studymatch.domain.AssessmentEvent;
import pt.upt.studymatch.domain.CourseUnit;
import pt.upt.studymatch.domain.Degree;

/**
 * An assessment as the calendar shows it. {@code endsAt} is when it moves to the history and
 * {@code past} whether that already happened, both in the academic time zone.
 */
public record AssessmentEventResponse(
        Long id, String title, String description, LocalDate date, LocalTime startTime, LocalTime endTime,
        boolean allDay, CourseUnitSummary courseUnit, DegreeSummary degree, String createdBy,
        LocalDateTime createdAt, LocalDateTime updatedAt, LocalDateTime endsAt, boolean past, boolean canEdit) {

    public record CourseUnitSummary(Long id, String code, String name) {
    }

    public record DegreeSummary(Long id, String code, String name) {
    }

    public static AssessmentEventResponse from(AssessmentEvent event, LocalDateTime now, boolean canEdit) {
        CourseUnit unit = event.getCourseUnit();
        Degree degree = event.getDegree();
        return new AssessmentEventResponse(event.getId(), event.getTitle(), event.getDescription(), event.getDate(),
                event.getStartTime(), event.getEndTime(), event.isAllDay(),
                new CourseUnitSummary(unit.getId(), unit.getCode(), unit.getName()),
                new DegreeSummary(degree.getId(), degree.getCode(), degree.getName()),
                event.getCreatedBy() == null ? null : event.getCreatedBy().getDisplayName(),
                event.getCreatedAt(), event.getUpdatedAt(), event.endsAt(), event.hasEndedAt(now), canEdit);
    }
}
