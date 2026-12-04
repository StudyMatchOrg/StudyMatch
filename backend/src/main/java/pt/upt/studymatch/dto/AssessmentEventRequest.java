package pt.upt.studymatch.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * A new or changed assessment. The degree can be left out when the course unit belongs to only one
 * degree. Without a start time the assessment takes the whole day; with one, the end time is
 * needed. The other rules are checked by {@link pt.upt.studymatch.domain.AssessmentEvent}.
 */
public record AssessmentEventRequest(
        @NotNull Long courseUnitId,
        Long degreeId,
        String title,
        @NotNull LocalDate date,
        LocalTime startTime,
        LocalTime endTime,
        String description) {
}
