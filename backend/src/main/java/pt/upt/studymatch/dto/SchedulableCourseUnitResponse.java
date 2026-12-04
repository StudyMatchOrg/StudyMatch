package pt.upt.studymatch.dto;

import java.util.Comparator;
import java.util.List;
import pt.upt.studymatch.domain.CourseUnit;

/** A course unit the logged-in account can schedule assessments for, with the degrees to choose from. */
public record SchedulableCourseUnitResponse(Long id, String code, String name, List<DegreeResponse> degrees) {

    public static SchedulableCourseUnitResponse from(CourseUnit unit) {
        List<DegreeResponse> degrees = unit.getDegrees().stream()
                .map(DegreeResponse::from)
                .sorted(Comparator.comparing(DegreeResponse::code))
                .toList();
        return new SchedulableCourseUnitResponse(unit.getId(), unit.getCode(), unit.getName(), degrees);
    }
}
