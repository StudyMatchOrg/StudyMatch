package pt.upt.studymatch.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import pt.upt.studymatch.domain.AcademicRecord;
import pt.upt.studymatch.domain.Competency;
import pt.upt.studymatch.domain.CourseUnit;
import pt.upt.studymatch.domain.Degree;
import pt.upt.studymatch.domain.GroupingContext;
import pt.upt.studymatch.domain.RecordStatus;
import pt.upt.studymatch.domain.Role;
import pt.upt.studymatch.domain.Student;
import pt.upt.studymatch.domain.UserAccount;
import pt.upt.studymatch.repository.AcademicRecordRepository;
import pt.upt.studymatch.repository.CompetencyRepository;
import pt.upt.studymatch.repository.CourseUnitRepository;
import pt.upt.studymatch.repository.DegreeRepository;
import pt.upt.studymatch.repository.GroupingContextRepository;
import pt.upt.studymatch.repository.StudentRepository;
import pt.upt.studymatch.repository.UserAccountRepository;

/**
 * Projects (grouping contexts) through the API, logged in as the teacher "marta", who teaches AED.
 * A project belongs to a course unit the teacher teaches, and only students enrolled in it that
 * year can take part.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(username = "marta", roles = "TEACHER")
class GroupingContextApiIntegrationTest {

    private static final String URL = "/api/grouping-contexts";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DegreeRepository degreeRepository;

    @Autowired
    private CourseUnitRepository courseUnitRepository;

    @Autowired
    private CompetencyRepository competencyRepository;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private AcademicRecordRepository recordRepository;

    @Autowired
    private UserAccountRepository accountRepository;

    @Autowired
    private GroupingContextRepository contextRepository;

    private CourseUnit aed;
    private CourseUnit bd;
    private Student gil;
    private Competency programming;
    private Competency maths;
    private UserAccount rui;
    private final List<Student> students = new ArrayList<>();

    @BeforeEach
    void createData() {
        Degree lei = degreeRepository.save(new Degree("LEI", "Engenharia Informática"));
        UserAccount marta = accountRepository.save(new UserAccount("marta", "Prof. Marta", "hash", Role.TEACHER));
        rui = accountRepository.save(new UserAccount("rui", "Prof. Rui", "hash", Role.TEACHER));
        aed = new CourseUnit("AED", "Algoritmos e Estruturas de Dados", 7.5, 2, 1, Set.of(lei));
        aed.assignStaff(marta, Set.of());
        aed = courseUnitRepository.save(aed);
        bd = new CourseUnit("BD", "Bases de Dados", 6, 2, 1, Set.of(lei));
        bd.assignStaff(rui, Set.of());
        bd = courseUnitRepository.save(bd);
        programming = competencyRepository.save(new Competency("PROG", "Programming", null));
        maths = competencyRepository.save(new Competency("MATH", "Mathematical Reasoning", null));
        accountRepository.save(new UserAccount("boss", "The Admin", "hash", Role.ADMIN));
        String[] names = {"Filipa", "Ana", "Eva", "Bruno", "Duarte", "Carla"};
        for (int i = 0; i < names.length; i++) {
            Student student = studentRepository.save(
                    new Student("5200" + i, names[i], "5200" + i + "@alunos.upt.pt", lei, 2025));
            students.add(student);
            recordRepository.save(new AcademicRecord(student, aed, "2026/2027", 1, RecordStatus.ENROLLED, null));
        }
        // Gil took AED the year before, so he is not enrolled in it in 2026/2027.
        gil = studentRepository.save(new Student("52010", "Gil", "52010@alunos.upt.pt", lei, 2024));
        recordRepository.save(new AcademicRecord(gil, aed, "2025/2026", 1, RecordStatus.PASSED, 14));
    }

    private String projectFor(CourseUnit unit, List<Student> chosen) {
        return project("Project", 3, chosen, Map.of(programming, 1.0))
                .replace("\"courseUnitId\": " + aed.getId(), "\"courseUnitId\": " + unit.getId());
    }

    private String project(String name, int groupSize, List<Student> chosen, Map<Competency, Double> importance) {
        String studentIds = chosen.stream().map(s -> String.valueOf(s.getId())).collect(Collectors.joining(","));
        String competencies = importance.entrySet().stream()
                .map(e -> "{\"competencyId\":" + e.getKey().getId() + ",\"importance\":" + e.getValue() + "}")
                .collect(Collectors.joining(","));
        return """
                {"name": "%s", "description": "Practical project", "courseUnitId": %d, "academicYear": "2026/2027",
                 "groupSize": %d, "studentIds": [%s], "competencies": [%s]}
                """.formatted(name, aed.getId(), groupSize, studentIds, competencies);
    }

    private String sixStudentsInGroupsOfThree() {
        return project("AED project", 3, students, Map.of(programming, 1.0, maths, 0.5));
    }

    @Test
    void createProjectAndPreviewItsGroups() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(sixStudentsInGroupsOfThree()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("AED project"))
                .andExpect(jsonPath("$.courseUnit.code").value("AED"))
                .andExpect(jsonPath("$.ownerName").value("Prof. Marta"))
                .andExpect(jsonPath("$.students.length()").value(6))
                .andExpect(jsonPath("$.students[0].name").value("Ana"))
                .andExpect(jsonPath("$.competencies[0].competency.code").value("PROG"))
                .andExpect(jsonPath("$.competencies[1].importance").value(0.5))
                .andExpect(jsonPath("$.plannedSizes.length()").value(2))
                .andExpect(jsonPath("$.plannedSizes[0]").value(3))
                .andExpect(jsonPath("$.warnings.length()").value(0));
    }

    @Test
    void candidatesAreTheStudentsEnrolledInTheCourseUnitThatYear() throws Exception {
        mockMvc.perform(get(URL + "/candidates").param("courseUnitId", aed.getId().toString())
                        .param("academicYear", "2026/2027"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(6))
                .andExpect(jsonPath("$[0].name").value("Ana"))
                .andExpect(jsonPath("$[5].name").value("Filipa"));
    }

    @Test
    void onlyStudentsEnrolledInTheCourseUnitThatYearCanTakePart() throws Exception {
        List<Student> withGil = new ArrayList<>(students);
        withGil.add(gil);

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(projectFor(aed, withGil)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Only students enrolled in AED in 2026/2027 can take part in "
                        + "this project, and these are not: Gil (52010)"));
        mockMvc.perform(get(URL)).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void aTeacherOnlyMakesProjectsForTheCourseUnitsSheTeaches() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(projectFor(bd, List.of())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message")
                        .value("You do not teach BD: projects can only be made for the course units you teach"));
        mockMvc.perform(get(URL + "/candidates").param("courseUnitId", bd.getId().toString())
                        .param("academicYear", "2026/2027"))
                .andExpect(status().isForbidden());
    }

    @Test
    void aProjectCannotBeMovedToACourseUnitTheTeacherDoesNotTeach() throws Exception {
        String created = mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content(sixStudentsInGroupsOfThree()))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number id = com.jayway.jsonpath.JsonPath.read(created, "$.id");

        mockMvc.perform(put(URL + "/" + id).contentType(MediaType.APPLICATION_JSON).content(projectFor(bd, List.of())))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(URL + "/" + id)).andExpect(jsonPath("$.courseUnit.code").value("AED"));
    }

    @Test
    @WithMockUser(username = "boss", roles = "ADMIN")
    void anAdminMakesProjectsForAnyCourseUnitButStillWithEnrolledStudents() throws Exception {
        Student enrolledInBd = students.getFirst();
        recordRepository.save(new AcademicRecord(enrolledInBd, bd, "2026/2027", 1, RecordStatus.ENROLLED, null));

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(projectFor(bd, List.of(enrolledInBd))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.courseUnit.code").value("BD"));
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(projectFor(bd, students)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void aStudentChosenTwiceIsRejected() throws Exception {
        List<Student> twice = new ArrayList<>(students);
        twice.add(students.getFirst());

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content(project("AED project", 3, twice, Map.of(programming, 1.0))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Student 52000 is selected twice"));
    }

    @Test
    void invalidProjectsAreRejected() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content(project("AED project", 1, students, Map.of(programming, 1.0))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Group size must be between 2 and 10, but was 1"));
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content(project("AED project", 3, students, Map.of())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("At least one competency must be relevant for the project"));
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content(project("AED project", 3, students, Map.of(programming, 0.0))))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"groupSize\": 3, \"studentIds\": [], \"competencies\": []}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "academicYear must not be blank; courseUnitId must not be null; name must not be blank"));
    }

    @Test
    void anUnknownStudentIsReported() throws Exception {
        String body = project("AED project", 3, students, Map.of(programming, 1.0))
                .replace("\"studentIds\": [", "\"studentIds\": [999999,");

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Student 999999 does not exist"));
    }

    @Test
    void updatingTheGroupSizeChangesThePlannedGroups() throws Exception {
        String created = mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content(sixStudentsInGroupsOfThree()))
                .andReturn().getResponse().getContentAsString();
        Number id = com.jayway.jsonpath.JsonPath.read(created, "$.id");

        mockMvc.perform(put(URL + "/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content(project("AED project", 5, students, Map.of(programming, 1.0))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.groupSize").value(5))
                .andExpect(jsonPath("$.plannedSizes.length()").value(2))
                .andExpect(jsonPath("$.warnings[0]").value(
                        "6 students cannot all be placed in groups of 4 or 5, so the groups are 3 + 3."));
    }

    @Test
    void aTeacherCannotSeeAnotherTeachersProject() throws Exception {
        GroupingContext ruiProject = contextRepository.save(
                new GroupingContext("Rui's project", null, null, null, 4, rui, LocalDateTime.now()));

        mockMvc.perform(get(URL + "/" + ruiProject.getId()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Project " + ruiProject.getId() + " does not exist"));
        mockMvc.perform(get(URL)).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @WithMockUser(username = "boss", roles = "ADMIN")
    void anAdminSeesEveryProject() throws Exception {
        GroupingContext ruiProject = contextRepository.save(
                new GroupingContext("Rui's project", null, null, null, 4, rui, LocalDateTime.now()));

        mockMvc.perform(get(URL)).andExpect(jsonPath("$[0].name").value("Rui's project"));
        mockMvc.perform(get(URL + "/" + ruiProject.getId())).andExpect(status().isOk());
    }
}
