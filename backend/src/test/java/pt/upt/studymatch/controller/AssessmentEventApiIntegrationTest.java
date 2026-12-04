package pt.upt.studymatch.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import pt.upt.studymatch.domain.AssessmentEvent;
import pt.upt.studymatch.domain.CourseUnit;
import pt.upt.studymatch.domain.Degree;
import pt.upt.studymatch.domain.Role;
import pt.upt.studymatch.domain.UserAccount;
import pt.upt.studymatch.repository.AssessmentEventRepository;
import pt.upt.studymatch.repository.CourseUnitRepository;
import pt.upt.studymatch.repository.DegreeRepository;
import pt.upt.studymatch.repository.UserAccountRepository;

/**
 * The assessment calendar. "Now" is fixed at 3 December 2026, 10:00 in Lisbon. Marta is in charge
 * of AED (LEI), which Rui also teaches; Rui is in charge of IP and Inês of BD (both LEI and LIG).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(AssessmentEventApiIntegrationTest.FixedClock.class)
@WithMockUser(username = "marta", roles = "TEACHER")
class AssessmentEventApiIntegrationTest {

    private static final String URL = "/api/assessment-events";

    @TestConfiguration
    static class FixedClock {

        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-12-03T10:00:00Z"), ZoneId.of("Europe/Lisbon"));
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserAccountRepository accountRepository;

    @Autowired
    private DegreeRepository degreeRepository;

    @Autowired
    private CourseUnitRepository courseUnitRepository;

    @Autowired
    private AssessmentEventRepository eventRepository;

    private UserAccount marta;
    private Degree lei;
    private Degree lig;
    private CourseUnit aed;
    private CourseUnit ip;
    private CourseUnit bd;

    @BeforeEach
    void createData() {
        marta = accountRepository.save(new UserAccount("marta", "Prof. Marta", "not-used", Role.TEACHER));
        UserAccount rui = accountRepository.save(new UserAccount("rui", "Prof. Rui", "not-used", Role.TEACHER));
        UserAccount ines = accountRepository.save(new UserAccount("ines", "Prof. Inês", "not-used", Role.TEACHER));
        accountRepository.save(new UserAccount("admin", "Administrator", "not-used", Role.ADMIN));
        lei = degreeRepository.save(new Degree("LEI", "Engenharia Informática"));
        lig = degreeRepository.save(new Degree("LIG", "Informática de Gestão"));
        aed = staffed(new CourseUnit("AED", "Algoritmos e Estruturas de Dados", 7.5, 2, 1, Set.of(lei)), marta, rui);
        ip = staffed(new CourseUnit("IP", "Introdução à Programação", 6, 1, 1, Set.of(lei, lig)), rui);
        bd = staffed(new CourseUnit("BD", "Bases de Dados", 6, 2, 1, Set.of(lei, lig)), ines);
    }

    private CourseUnit staffed(CourseUnit unit, UserAccount coordinator, UserAccount... teachers) {
        unit.assignStaff(coordinator, Set.of(teachers));
        return courseUnitRepository.save(unit);
    }

    private static String event(CourseUnit unit, Degree degree, String title, String date, String start, String end) {
        return """
                {"courseUnitId": %d, "degreeId": %s, "title": %s, "date": "%s", "startTime": %s, "endTime": %s,
                 "description": "Chapters 1 to 4"}
                """.formatted(unit.getId(), degree == null ? null : degree.getId(),
                title == null ? null : "\"" + title + "\"", date, quoted(start), quoted(end));
    }

    private static String quoted(String time) {
        return time == null ? "null" : "\"" + time + "\"";
    }

    private String create(String body) throws Exception {
        String response = mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.id").toString();
    }

    private AssessmentEvent saved(CourseUnit unit, String title, LocalDate date, String start, String end) {
        return eventRepository.save(new AssessmentEvent(unit, unit.getDegrees().iterator().next(), title, date,
                start == null ? null : LocalTime.parse(start), end == null ? null : LocalTime.parse(end), null, marta,
                LocalDateTime.of(2026, 11, 1, 9, 0)));
    }

    // Creating

    @Test
    void aTeacherSchedulesAnAssessmentOfHerCourseUnit() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content(event(aed, null, "Teste 1", "2026-12-10", "10:00", "11:00")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Teste 1"))
                .andExpect(jsonPath("$.degree.code").value("LEI"))
                .andExpect(jsonPath("$.courseUnit.code").value("AED"))
                .andExpect(jsonPath("$.date").value("2026-12-10"))
                .andExpect(jsonPath("$.allDay").value(false))
                .andExpect(jsonPath("$.endsAt").value("2026-12-10T11:00:00"))
                .andExpect(jsonPath("$.past").value(false))
                .andExpect(jsonPath("$.createdBy").value("Prof. Marta"))
                .andExpect(jsonPath("$.canEdit").value(true));
        assertThat(eventRepository.count()).isEqualTo(1);
    }

    @Test
    void requiredFieldsAndTimesAreChecked() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content(event(aed, null, null, "2026-12-10", null, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("An assessment needs a title"));
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content(event(aed, null, "Teste 1", "2026-12-10", "10:00", null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("An assessment with a start time needs an end time"));
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"courseUnitId\": " + aed.getId() + ", \"title\": \"Teste\"}"))
                .andExpect(status().isBadRequest());
        assertThat(eventRepository.count()).isZero();
    }

    @Test
    @WithMockUser(username = "rui", roles = "TEACHER")
    void theDegreeMustBeChosenWhenTheCourseUnitHasSeveral() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content(event(ip, null, "Ficha 1", "2026-12-11", null, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("IP is part of several degrees: choose the degree of the assessment"));
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content(event(aed, lig, "Teste 1", "2026-12-11", null, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("LIG is not one of the degrees of AED"));
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content(event(ip, lig, "Ficha 1", "2026-12-11", null, null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.degree.code").value("LIG"))
                .andExpect(jsonPath("$.allDay").value(true));
    }

    @Test
    void onlyTheTeachersOfTheCourseUnitCanScheduleIt() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content(event(bd, lei, "Teste BD", "2026-12-10", "10:00", "11:00")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Only the teachers of BD or an administrator can do this"));
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content(event(aed, null, "Teste", "2026-12-10", "10:00", "11:00").replace(
                                "\"courseUnitId\": " + aed.getId(), "\"courseUnitId\": 9999")))
                .andExpect(status().isNotFound());
    }

    // Overlaps

    @Test
    void assessmentsOfTheSameDegreeCannotOverlap() throws Exception {
        create(event(aed, null, "Teste 1", "2026-12-10", "10:00", "11:00"));

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content(event(aed, null, "Teste 1B", "2026-12-10", "10:30", "11:30")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("It overlaps \"Teste 1\" (AED, LEI) on 10/12/2026 from 10:00 "
                        + "to 11:00. Assessments of the same degree cannot overlap"));
    }

    @Test
    @WithMockUser(username = "ines", roles = "TEACHER")
    void aClashWithAnAssessmentTheTeacherCannotSeeShowsNoDetails() throws Exception {
        saved(aed, "Teste 1", LocalDate.of(2026, 12, 10), "10:00", "11:00");

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content(event(bd, lei, "Teste BD", "2026-12-10", "10:30", "11:30")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("This time is not available: another LEI assessment is already scheduled then"));
    }

    @Test
    @WithMockUser(username = "rui", roles = "TEACHER")
    void touchingTimesAndOtherDegreesAreAllowed() throws Exception {
        create(event(aed, null, "Teste 1", "2026-12-10", "10:00", "11:00"));

        create(event(ip, lei, "Ficha 2", "2026-12-10", "11:00", "12:00"));
        create(event(ip, lig, "Ficha 2 (LIG)", "2026-12-10", "10:00", "11:00"));
        assertThat(eventRepository.count()).isEqualTo(3);
    }

    @Test
    @WithMockUser(username = "rui", roles = "TEACHER")
    void anAssessmentWithoutTimesReservesTheWholeDay() throws Exception {
        create(event(aed, null, "Entrega do projeto", "2026-12-10", null, null));

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content(event(ip, lei, "Ficha 2", "2026-12-10", "18:00", "19:00")))
                .andExpect(status().isConflict());
    }

    @Test
    void editingIgnoresTheAssessmentItselfButNotTheOthers() throws Exception {
        String first = create(event(aed, null, "Teste 1", "2026-12-10", "10:00", "11:00"));
        create(event(aed, null, "Teste 2", "2026-12-10", "12:00", "13:00"));

        mockMvc.perform(put(URL + "/" + first).contentType(MediaType.APPLICATION_JSON)
                        .content(event(aed, null, "Teste 1", "2026-12-10", "10:30", "11:30")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startTime").value("10:30:00"));
        mockMvc.perform(put(URL + "/" + first).contentType(MediaType.APPLICATION_JSON)
                        .content(event(aed, null, "Teste 1", "2026-12-10", "12:30", "13:30")))
                .andExpect(status().isConflict());
        assertThat(eventRepository.findById(Long.valueOf(first)).orElseThrow().getStartTime())
                .isEqualTo(LocalTime.of(10, 30));
    }

    // Reading

    @Test
    void aTeacherOnlySeesTheCourseUnitsSheTeaches() throws Exception {
        saved(aed, "Teste AED", LocalDate.of(2026, 12, 10), "10:00", "11:00");
        AssessmentEvent other = saved(bd, "Teste BD", LocalDate.of(2026, 12, 11), "10:00", "11:00");

        mockMvc.perform(get(URL).param("from", "2026-11-30").param("to", "2027-01-10"))
                .andExpect(jsonPath("$[*].title", contains("Teste AED")));
        mockMvc.perform(get(URL + "/" + other.getId())).andExpect(status().isNotFound());
        mockMvc.perform(put(URL + "/" + other.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content(event(bd, lei, "Changed", "2026-12-11", null, null)))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete(URL + "/" + other.getId())).andExpect(status().isNotFound());
        mockMvc.perform(get(URL + "/course-units")).andExpect(jsonPath("$[*].code", contains("AED")));
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void anAdminSeesEverything() throws Exception {
        saved(aed, "Teste AED", LocalDate.of(2026, 12, 10), "10:00", "11:00");
        saved(bd, "Teste BD", LocalDate.of(2026, 12, 11), "10:00", "11:00");

        mockMvc.perform(get(URL).param("from", "2026-12-01").param("to", "2026-12-31"))
                .andExpect(jsonPath("$[*].title", contains("Teste AED", "Teste BD")));
        mockMvc.perform(get(URL + "/course-units"))
                .andExpect(jsonPath("$[*].code", contains("AED", "BD", "IP")))
                .andExpect(jsonPath("$[2].degrees[*].code", contains("LEI", "LIG")));
    }

    @Test
    void theRangeAndTheFiltersSelectTheAssessments() throws Exception {
        saved(aed, "Teste 1", LocalDate.of(2026, 12, 10), "10:00", "11:00");
        saved(aed, "Projeto", LocalDate.of(2026, 12, 20), null, null);
        saved(aed, "Teste 2", LocalDate.of(2027, 1, 15), "10:00", "11:00");

        mockMvc.perform(get(URL).param("from", "2026-12-10").param("to", "2026-12-20"))
                .andExpect(jsonPath("$[*].title", contains("Teste 1", "Projeto")));
        mockMvc.perform(get(URL).param("from", "2026-12-01").param("to", "2027-01-31").param("q", "TESTE"))
                .andExpect(jsonPath("$[*].title", contains("Teste 1", "Teste 2")));
        mockMvc.perform(get(URL).param("from", "2026-12-01").param("to", "2027-01-31").param("q", "estruturas"))
                .andExpect(jsonPath("$.length()").value(3));
        mockMvc.perform(get(URL).param("from", "2026-12-01").param("to", "2027-01-31")
                        .param("courseUnitId", String.valueOf(bd.getId())))
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get(URL).param("from", "2026-12-01").param("to", "2027-01-31")
                        .param("degreeId", String.valueOf(lei.getId())))
                .andExpect(jsonPath("$.length()").value(3));
    }

    @Test
    void periodsAndLimitsAreChecked() throws Exception {
        mockMvc.perform(get(URL).param("from", "2026-12-10").param("to", "2026-12-01"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get(URL).param("from", "2026-01-01").param("to", "2027-12-31"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("The period can have at most 400 days"));
        mockMvc.perform(get(URL + "/upcoming").param("limit", "0")).andExpect(status().isBadRequest());
        mockMvc.perform(get(URL).param("from", "10/12/2026").param("to", "2026-12-31"))
                .andExpect(status().isBadRequest());
    }

    // Upcoming assessments and history (now: 3 December 2026, 10:00)

    @Test
    void upcomingAssessmentsIncludeTheOnesTakingPlaceAndComeSoonestFirst() throws Exception {
        saved(aed, "Over yesterday", LocalDate.of(2026, 12, 2), "10:00", "11:00");
        saved(aed, "Over this morning", LocalDate.of(2026, 12, 3), "08:00", "09:30");
        saved(aed, "Taking place", LocalDate.of(2026, 12, 3), "09:30", "10:30");
        saved(aed, "All day today", LocalDate.of(2026, 12, 3), null, null);
        saved(aed, "Next week", LocalDate.of(2026, 12, 10), "10:00", "11:00");
        saved(aed, "January", LocalDate.of(2027, 1, 15), "10:00", "11:00");

        mockMvc.perform(get(URL + "/upcoming").param("limit", "10"))
                .andExpect(jsonPath("$[*].title", contains("All day today", "Taking place", "Next week", "January")))
                .andExpect(jsonPath("$[0].past").value(false));
        mockMvc.perform(get(URL + "/upcoming"))
                .andExpect(jsonPath("$.length()").value(4));
        mockMvc.perform(get(URL + "/upcoming").param("limit", "2"))
                .andExpect(jsonPath("$[*].title", contains("All day today", "Taking place")));
        mockMvc.perform(get(URL + "/history"))
                .andExpect(jsonPath("$[*].title", contains("Over this morning", "Over yesterday")))
                .andExpect(jsonPath("$[0].past").value(true));
    }

    @Test
    void reschedulingAPastAssessmentMakesItUpcomingAgain() throws Exception {
        AssessmentEvent past = saved(aed, "Teste 1", LocalDate.of(2026, 11, 20), "10:00", "11:00");
        mockMvc.perform(get(URL + "/history")).andExpect(jsonPath("$[*].title", contains("Teste 1")));

        mockMvc.perform(put(URL + "/" + past.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content(event(aed, null, "Teste 1", "2026-12-15", "10:00", "11:00")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.past").value(false));

        mockMvc.perform(get(URL + "/history")).andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get(URL + "/upcoming")).andExpect(jsonPath("$[*].title", contains("Teste 1")));
    }

    @Test
    void aDeletedAssessmentIsGoneEverywhere() throws Exception {
        String id = create(event(aed, null, "Teste 1", "2026-12-10", "10:00", "11:00"));

        mockMvc.perform(delete(URL + "/" + id)).andExpect(status().isNoContent());

        mockMvc.perform(get(URL + "/" + id)).andExpect(status().isNotFound());
        mockMvc.perform(get(URL + "/upcoming")).andExpect(jsonPath("$.length()").value(0));
        assertThat(eventRepository.count()).isZero();
    }
}
