package pt.upt.studymatch.service;

import jakarta.persistence.EntityManager;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * An account that owns projects or generated saved groups is still in use: deleting it would
 * leave those without an author, and saved groups must stay as they were generated.
 */
@Component
public class AccountUsageCheck implements UsageCheck {

    private final EntityManager entityManager;

    public AccountUsageCheck(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public List<String> accountUsage(Long accountId) {
        List<String> usage = new ArrayList<>();
        usage.addAll(UsageChecks.count(
                count("select count(c) from GroupingContext c where c.owner.id = :id", accountId),
                "project", "projects"));
        usage.addAll(UsageChecks.count(
                count("select count(g) from GroupSet g where g.generatedBy.id = :id", accountId),
                "saved group generation", "saved group generations"));
        return usage;
    }

    private long count(String query, Long id) {
        return entityManager.createQuery(query, Long.class).setParameter("id", id).getSingleResult();
    }
}
