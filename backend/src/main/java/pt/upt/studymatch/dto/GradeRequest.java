package pt.upt.studymatch.dto;

import jakarta.validation.constraints.NotNull;

/** A final grade, from 0 to 20 (checked by {@link pt.upt.studymatch.domain.AcademicRecord}). */
public record GradeRequest(@NotNull Integer grade) {
}
