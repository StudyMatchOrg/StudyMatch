package pt.upt.studymatch.security;

import java.util.Set;

/**
 * The course units whose teaching data (such as the assessment calendar) an account can see:
 * every course unit for an admin, otherwise the ones the teacher teaches.
 */
public record TeachingScope(boolean all, Set<Long> courseUnitIds) {

    public static final TeachingScope EVERY_COURSE_UNIT = new TeachingScope(true, Set.of());

    public TeachingScope {
        courseUnitIds = Set.copyOf(courseUnitIds);
    }

    public boolean includes(Long courseUnitId) {
        return all || courseUnitIds.contains(courseUnitId);
    }
}
