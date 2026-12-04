package pt.upt.studymatch.service;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.springframework.stereotype.Component;
import pt.upt.studymatch.exception.ConflictException;

/**
 * Asks every {@link UsageCheck} whether some data is still in use. Deletions call the
 * {@code require...Unused} methods, which refuse with 409 and say what still uses the data, so
 * nothing related (grades, enrolments, weights...) is ever deleted silently.
 */
@Component
public class UsageChecks {

    private final List<UsageCheck> checks;

    public UsageChecks(List<UsageCheck> checks) {
        this.checks = List.copyOf(checks);
    }

    public void requireDegreeUnused(Long degreeId, String label) {
        require(label, collect(check -> check.degreeUsage(degreeId)));
    }

    public void requireCourseUnitUnused(Long courseUnitId, String label) {
        require(label, collect(check -> check.courseUnitUsage(courseUnitId)));
    }

    /** Refuses to take the course unit out of the degree while data needs it there. */
    public void requireCourseUnitDegreeUnused(Long courseUnitId, Long degreeId, String unitCode, String degreeCode) {
        List<String> usage = collect(check -> check.courseUnitDegreeUsage(courseUnitId, degreeId));
        if (!usage.isEmpty()) {
            throw new ConflictException(degreeCode + " cannot be removed from " + unitCode
                    + " because it is still used by: " + String.join(", ", usage));
        }
    }

    public void requireCompetencyUnused(Long competencyId, String label) {
        require(label, collect(check -> check.competencyUsage(competencyId)));
    }

    public void requireAccountUnused(Long accountId, String label) {
        require(label, collect(check -> check.accountUsage(accountId)));
    }

    /** "1 project", "2 projects": a count with the right form of the word, or nothing for 0. */
    public static List<String> count(long count, String singular, String plural) {
        if (count == 0) {
            return List.of();
        }
        return List.of(count + " " + (count == 1 ? singular : plural));
    }

    private List<String> collect(Function<UsageCheck, List<String>> question) {
        List<String> usage = new ArrayList<>();
        checks.forEach(check -> usage.addAll(question.apply(check)));
        return usage;
    }

    private static void require(String label, List<String> usage) {
        if (!usage.isEmpty()) {
            throw new ConflictException(label + " cannot be deleted because it is still used by: "
                    + String.join(", ", usage));
        }
    }
}
