package pt.upt.studymatch.dto;

/**
 * Optional filters for the assessment calendar: a course unit, a degree and a text that must
 * appear in the title or in the course unit's code or name (ignoring case and accents).
 */
public record CalendarFilter(Long courseUnitId, Long degreeId, String search) {
}
