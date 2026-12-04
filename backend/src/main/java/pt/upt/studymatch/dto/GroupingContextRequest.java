package pt.upt.studymatch.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * A project as the teacher defines it. It belongs to a course unit (one the teacher teaches) in an
 * academic year, and its students must be enrolled in that course unit in that year.
 */
public record GroupingContextRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 500) String description,
        @NotNull Long courseUnitId,
        @NotBlank @Size(max = 9) String academicYear,
        @NotNull Integer groupSize,
        @NotNull List<@NotNull Long> studentIds,
        @NotNull List<@Valid @NotNull CompetencyImportance> competencies) {

    public record CompetencyImportance(@NotNull Long competencyId, @NotNull Double importance) {
    }
}
