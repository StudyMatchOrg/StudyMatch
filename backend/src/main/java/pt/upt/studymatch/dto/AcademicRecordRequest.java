package pt.upt.studymatch.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import pt.upt.studymatch.domain.RecordStatus;

/**
 * Adds a course unit to a student's history: the academic year and, if the student already has
 * it, the final grade (0–20). The semester comes from the course unit and the status from the
 * grade; older clients may still send them, but only with those same values
 * (see {@link pt.upt.studymatch.domain.AcademicRecord#checkClientValues}).
 */
public record AcademicRecordRequest(
        @NotNull Long courseUnitId,
        @NotBlank String academicYear,
        Integer grade,
        Integer semester,
        RecordStatus status) {
}
