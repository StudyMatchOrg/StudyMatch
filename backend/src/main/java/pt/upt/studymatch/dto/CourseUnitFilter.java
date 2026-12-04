package pt.upt.studymatch.dto;

/**
 * Filters for the course-unit list, all optional and combined (a course unit must match all the
 * ones given). Code and name match a part of the text, ignoring case and accents; the others
 * match the exact value.
 */
public record CourseUnitFilter(
        String code, String name, Long degreeId, Double ects, Integer curricularYear, Integer semester) {
}
