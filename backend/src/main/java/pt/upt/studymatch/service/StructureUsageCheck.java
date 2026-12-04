package pt.upt.studymatch.service;

import jakarta.persistence.EntityManager;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * What uses degrees and course units: students, course units, academic records, competency
 * weights and projects. Counted with simple queries, so no repository has to change.
 */
@Component
public class StructureUsageCheck implements UsageCheck {

    private final EntityManager entityManager;

    public StructureUsageCheck(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public List<String> degreeUsage(Long degreeId) {
        List<String> usage = new ArrayList<>();
        usage.addAll(UsageChecks.count(
                count("select count(s) from Student s where s.degree.id = :id", degreeId), "student", "students"));
        usage.addAll(UsageChecks.count(
                count("select count(cu) from CourseUnit cu join cu.degrees d where d.id = :id", degreeId),
                "course unit", "course units"));
        return usage;
    }

    @Override
    public List<String> courseUnitUsage(Long courseUnitId) {
        List<String> usage = new ArrayList<>();
        usage.addAll(UsageChecks.count(
                count("select count(r) from AcademicRecord r where r.courseUnit.id = :id", courseUnitId),
                "academic record", "academic records"));
        usage.addAll(UsageChecks.count(
                count("select count(l) from CourseUnitCompetency l where l.courseUnit.id = :id", courseUnitId),
                "competency weight", "competency weights"));
        usage.addAll(UsageChecks.count(
                count("select count(c) from GroupingContext c where c.courseUnit.id = :id", courseUnitId),
                "project", "projects"));
        return usage;
    }

    @Override
    public List<String> courseUnitDegreeUsage(Long courseUnitId, Long degreeId) {
        long records = entityManager.createQuery("""
                        select count(r) from AcademicRecord r
                        where r.courseUnit.id = :unitId and r.student.degree.id = :degreeId
                        """, Long.class)
                .setParameter("unitId", courseUnitId)
                .setParameter("degreeId", degreeId)
                .getSingleResult();
        return UsageChecks.count(records, "academic record of a student of that degree",
                "academic records of students of that degree");
    }

    private long count(String query, Long id) {
        return entityManager.createQuery(query, Long.class).setParameter("id", id).getSingleResult();
    }
}
