package pt.upt.studymatch.dto;

import jakarta.validation.constraints.NotNull;
import java.util.List;

/**
 * Who teaches a course unit: the teacher in charge (regente), or {@code null} for none, and the
 * other teachers (docentes). Only teacher accounts can be chosen.
 */
public record CourseUnitStaffRequest(Long coordinatorId, @NotNull List<@NotNull Long> teacherIds) {
}
