package pt.upt.studymatch.service;

import java.util.List;
import org.springframework.stereotype.Component;
import pt.upt.studymatch.repository.AssessmentEventRepository;

/**
 * Degrees and course units with assessments in the calendar are still in use. Accounts are not:
 * an assessment just loses its author when that account is deleted.
 */
@Component
public class CalendarUsageCheck implements UsageCheck {

    private final AssessmentEventRepository eventRepository;

    public CalendarUsageCheck(AssessmentEventRepository eventRepository) {
        this.eventRepository = eventRepository;
    }

    @Override
    public List<String> degreeUsage(Long degreeId) {
        return calendarAssessments(eventRepository.countByDegreeId(degreeId));
    }

    @Override
    public List<String> courseUnitUsage(Long courseUnitId) {
        return calendarAssessments(eventRepository.countByCourseUnitId(courseUnitId));
    }

    @Override
    public List<String> courseUnitDegreeUsage(Long courseUnitId, Long degreeId) {
        return calendarAssessments(eventRepository.countByCourseUnitIdAndDegreeId(courseUnitId, degreeId));
    }

    private static List<String> calendarAssessments(long count) {
        return UsageChecks.count(count, "calendar assessment", "calendar assessments");
    }
}
