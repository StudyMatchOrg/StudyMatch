package pt.upt.studymatch.service;

import java.util.List;

/**
 * Tells what still uses a degree, course unit, competency or account, so it is not deleted while
 * other data depends on it (e.g. a course unit with academic records). Every feature that refers
 * to these provides a {@code UsageCheck} bean, and {@link UsageChecks} asks all of them, so a
 * deletion checks every feature without having to know about it.
 *
 * <p>Each method returns short descriptions such as "12 academic records", or an empty list when
 * the feature does not use the data.
 */
public interface UsageCheck {

    default List<String> degreeUsage(Long degreeId) {
        return List.of();
    }

    default List<String> courseUnitUsage(Long courseUnitId) {
        return List.of();
    }

    /** What needs the course unit to stay in the degree, e.g. records of that degree's students. */
    default List<String> courseUnitDegreeUsage(Long courseUnitId, Long degreeId) {
        return List.of();
    }

    default List<String> competencyUsage(Long competencyId) {
        return List.of();
    }

    default List<String> accountUsage(Long accountId) {
        return List.of();
    }
}
