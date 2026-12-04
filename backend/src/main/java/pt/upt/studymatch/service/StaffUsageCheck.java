package pt.upt.studymatch.service;

import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;
import pt.upt.studymatch.repository.CourseUnitRepository;

/** An account that teaches course units is still in use: reassign them before deleting it. */
@Component
public class StaffUsageCheck implements UsageCheck {

    private final CourseUnitRepository courseUnitRepository;

    public StaffUsageCheck(CourseUnitRepository courseUnitRepository) {
        this.courseUnitRepository = courseUnitRepository;
    }

    @Override
    public List<String> accountUsage(Long accountId) {
        List<String> usage = new ArrayList<>();
        List<String> coordinated = courseUnitRepository.findCodesCoordinatedBy(accountId);
        if (!coordinated.isEmpty()) {
            usage.add("teacher in charge of " + String.join(", ", coordinated));
        }
        List<String> taught = courseUnitRepository.findCodesTaughtBy(accountId);
        if (!taught.isEmpty()) {
            usage.add("teacher of " + String.join(", ", taught));
        }
        return usage;
    }
}
