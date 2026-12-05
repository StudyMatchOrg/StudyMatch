package pt.upt.studymatch.service;

import jakarta.persistence.EntityManager;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * What uses a competency: course-unit weights, teachers' initial assessments of students and
 * projects. Saved groups keep their own copy of the competency's code and name, so they do not
 * count.
 */
@Component
public class CompetencyUsageCheck implements UsageCheck {

    private final EntityManager entityManager;

    public CompetencyUsageCheck(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public List<String> competencyUsage(Long competencyId) {
        List<String> usage = new ArrayList<>();
        usage.addAll(UsageChecks.count(
                count("select count(l) from CourseUnitCompetency l where l.competency.id = :id", competencyId),
                "course-unit weight", "course-unit weights"));
        usage.addAll(UsageChecks.count(
                count("select count(a) from CompetencyAssessment a where a.competency.id = :id", competencyId),
                "initial assessment", "initial assessments"));
        usage.addAll(UsageChecks.count(
                count("select count(distinct c.context) from ContextCompetency c where c.competency.id = :id",
                        competencyId),
                "project", "projects"));
        return usage;
    }

    private long count(String query, Long id) {
        return entityManager.createQuery(query, Long.class).setParameter("id", id).getSingleResult();
    }
}
