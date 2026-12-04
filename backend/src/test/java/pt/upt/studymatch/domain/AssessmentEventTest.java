package pt.upt.studymatch.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pt.upt.studymatch.exception.BusinessRuleException;

class AssessmentEventTest {

    private static final Degree LEI = new Degree("LEI", "Engenharia Informática");
    private static final Degree LIG = new Degree("LIG", "Informática de Gestão");
    private static final CourseUnit AED = new CourseUnit("AED", "Algoritmos e Estruturas de Dados", 7.5, 2, 1, Set.of(LEI));
    private static final CourseUnit BD = new CourseUnit("BD", "Bases de Dados", 6, 2, 1, Set.of(LEI, LIG));
    private static final LocalDate DAY = LocalDate.of(2026, 12, 10);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 9, 0);

    private static AssessmentEvent event(CourseUnit unit, Degree degree, LocalDate date, String start, String end) {
        return new AssessmentEvent(unit, degree, "Test", date, start == null ? null : LocalTime.parse(start),
                end == null ? null : LocalTime.parse(end), null, null, NOW);
    }

    // Validation

    @Test
    void anAssessmentNeedsATitleAndADate() {
        assertThatThrownBy(() -> new AssessmentEvent(AED, LEI, "  ", DAY, null, null, null, null, NOW))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("An assessment needs a title");
        assertThatThrownBy(() -> new AssessmentEvent(AED, LEI, "Test 1", null, null, null, null, null, NOW))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("An assessment needs a date");
        assertThatThrownBy(() -> new AssessmentEvent(AED, LEI, "x".repeat(101), DAY, null, null, null, null, NOW))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("The title can have at most 100 characters");
    }

    @ParameterizedTest
    @CsvSource(nullValues = "none", value = {
        "10:00, none, An assessment with a start time needs an end time",
        "none, 11:00, An end time needs a start time",
        "11:00, 10:00, The end time must be after the start time",
        "10:00, 10:00, The end time must be after the start time"})
    void timesMustMakeSense(String start, String end, String message) {
        assertThatThrownBy(() -> event(AED, LEI, DAY, start, end))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(message);
    }

    @Test
    void theDegreeMustBeOneOfTheCourseUnits() {
        assertThatThrownBy(() -> event(AED, LIG, DAY, null, null))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("LIG is not one of the degrees of AED");
    }

    @Test
    void anEmptyDescriptionIsNotKept() {
        AssessmentEvent event = new AssessmentEvent(AED, LEI, " Test 1 ", DAY, null, null, "  ", null, NOW);

        assertThat(event.getTitle()).isEqualTo("Test 1");
        assertThat(event.getDescription()).isNull();
        assertThat(event.isAllDay()).isTrue();
    }

    // Overlaps (inicioA < fimB and inicioB < fimA)

    @Test
    void overlappingTimesOfTheSameDegreeClash() {
        AssessmentEvent first = event(AED, LEI, DAY, "10:00", "11:00");

        assertThat(first.overlaps(event(BD, LEI, DAY, "10:30", "11:30"))).isTrue();
        assertThat(first.overlaps(event(BD, LEI, DAY, "09:00", "12:00"))).isTrue();
    }

    @Test
    void oneThatStartsWhenTheOtherEndsDoesNotClash() {
        AssessmentEvent first = event(AED, LEI, DAY, "10:00", "11:00");

        assertThat(first.overlaps(event(BD, LEI, DAY, "11:00", "12:00"))).isFalse();
        assertThat(first.overlaps(event(BD, LEI, DAY, "08:00", "10:00"))).isFalse();
    }

    @Test
    void otherDegreesAndOtherDaysDoNotClash() {
        AssessmentEvent first = event(BD, LEI, DAY, "10:00", "11:00");

        assertThat(first.overlaps(event(BD, LIG, DAY, "10:00", "11:00"))).isFalse();
        assertThat(first.overlaps(event(AED, LEI, DAY.plusDays(1), "10:00", "11:00"))).isFalse();
    }

    @Test
    void anAssessmentWithoutTimesTakesTheWholeDay() {
        AssessmentEvent allDay = event(AED, LEI, DAY, null, null);

        assertThat(allDay.overlaps(event(BD, LEI, DAY, "18:00", "19:00"))).isTrue();
        assertThat(event(BD, LEI, DAY, "08:00", "09:00").overlaps(allDay)).isTrue();
        assertThat(allDay.overlaps(event(BD, LEI, DAY, null, null))).isTrue();
    }

    // Upcoming or history

    @Test
    void aTimedAssessmentIsOverAfterItsEndTime() {
        AssessmentEvent event = event(AED, LEI, DAY, "10:00", "11:00");

        assertThat(event.hasEndedAt(DAY.atTime(10, 30))).isFalse();
        assertThat(event.hasEndedAt(DAY.atTime(10, 59, 59))).isFalse();
        assertThat(event.hasEndedAt(DAY.atTime(11, 0))).isTrue();
    }

    @Test
    void anAssessmentWithoutTimesIsOverWhenItsDayEnds() {
        AssessmentEvent event = event(AED, LEI, DAY, null, null);

        assertThat(event.startsAt()).isEqualTo(DAY.atStartOfDay());
        assertThat(event.hasEndedAt(DAY.atTime(23, 59))).isFalse();
        assertThat(event.hasEndedAt(DAY.plusDays(1).atStartOfDay())).isTrue();
    }

    @Test
    void reschedulingToTheFutureMakesItUpcomingAgain() {
        AssessmentEvent event = event(AED, LEI, LocalDate.of(2026, 11, 20), "10:00", "11:00");
        assertThat(event.hasEndedAt(NOW)).isTrue();

        event.change(AED, LEI, "Test", DAY, LocalTime.of(10, 0), LocalTime.of(11, 0), null, NOW);

        assertThat(event.hasEndedAt(NOW)).isFalse();
    }
}
