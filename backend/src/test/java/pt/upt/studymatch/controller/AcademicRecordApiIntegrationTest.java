package pt.upt.studymatch.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import pt.upt.studymatch.domain.CourseUnit;
import pt.upt.studymatch.domain.Degree;
import pt.upt.studymatch.domain.Role;
import pt.upt.studymatch.domain.Student;
import pt.upt.studymatch.domain.UserAccount;
import pt.upt.studymatch.repository.CourseUnitRepository;
import pt.upt.studymatch.repository.DegreeRepository;
import pt.upt.studymatch.repository.StudentRepository;
import pt.upt.studymatch.repository.UserAccountRepository;

/**
 * The academic history API as used by an admin. The status is calculated from the grade and the
 * semester comes from the course unit; neither can be chosen by the client.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(username = "admin", roles = "ADMIN")
class AcademicRecordApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DegreeRepository degreeRepository;

    @Autowired
    private CourseUnitRepository courseUnitRepository;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private UserAccountRepository accountRepository;

    private Student ana;
    private CourseUnit ip;
    private CourseUnit poo;

    @BeforeEach
    void createData() {
        accountRepository.save(new UserAccount("admin", "Administrator", "not-used", Role.ADMIN));
        Degree lei = degreeRepository.save(new Degree("LEI", "Engenharia Informática"));
        ip = courseUnitRepository.save(new CourseUnit("IP", "Introdução à Programação", 6, 1, 1, Set.of(lei)));
        poo = courseUnitRepository.save(new CourseUnit("POO", "Programação Orientada a Objetos", 7.5, 1, 2, Set.of(lei)));
        ana = studentRepository.save(new Student("52031", "Ana Sousa", "52031@alunos.upt.pt", lei, 2025));
    }

    private String recordsUrl() {
        return "/api/students/" + ana.getId() + "/academic-records";
    }

    private static String body(CourseUnit unit, Integer grade) {
        return """
                {"courseUnitId": %d, "academicYear": "2025/2026", "grade": %s}
                """.formatted(unit.getId(), grade);
    }

    private String add(CourseUnit unit, Integer grade) throws Exception {
        String response = mockMvc.perform(post(recordsUrl()).contentType(MediaType.APPLICATION_JSON)
                        .content(body(unit, grade)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.id").toString();
    }

    @Test
    void recordsAreListedInChronologicalOrder() throws Exception {
        add(poo, 15);
        add(ip, 17);

        mockMvc.perform(get(recordsUrl()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].courseUnit.code").value("IP"))
                .andExpect(jsonPath("$[1].courseUnit.code").value("POO"))
                .andExpect(jsonPath("$[1].courseUnit.ects").value(7.5))
                .andExpect(jsonPath("$[0].canEditGrade").value(true))
                .andExpect(jsonPath("$[0].canRemove").value(true));
    }

    @Test
    void statusIsCalculatedFromTheGrade() throws Exception {
        mockMvc.perform(post(recordsUrl()).contentType(MediaType.APPLICATION_JSON).content(body(ip, 9)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("FAILED"));
        mockMvc.perform(post(recordsUrl()).contentType(MediaType.APPLICATION_JSON).content(body(poo, 10)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PASSED"));
    }

    @Test
    void withoutAGradeTheStudentIsEnrolled() throws Exception {
        mockMvc.perform(post(recordsUrl()).contentType(MediaType.APPLICATION_JSON).content(body(ip, null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ENROLLED"))
                .andExpect(jsonPath("$.grade").doesNotExist());
    }

    @Test
    void semesterComesFromTheCourseUnit() throws Exception {
        mockMvc.perform(post(recordsUrl()).contentType(MediaType.APPLICATION_JSON).content(body(poo, 15)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.semester").value(2));
    }

    @Test
    void aDifferentSemesterOrStatusCannotBeSent() throws Exception {
        String wrongSemester = """
                {"courseUnitId": %d, "academicYear": "2025/2026", "semester": 1, "grade": 15}
                """.formatted(poo.getId());
        mockMvc.perform(post(recordsUrl()).contentType(MediaType.APPLICATION_JSON).content(wrongSemester))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("The semester is taken from the course unit: POO is taught in semester 2, not 1"));
        String wrongStatus = """
                {"courseUnitId": %d, "academicYear": "2025/2026", "status": "PASSED", "grade": 8}
                """.formatted(ip.getId());
        mockMvc.perform(post(recordsUrl()).contentType(MediaType.APPLICATION_JSON).content(wrongStatus))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("A PASSED record needs a grade of at least 10, but was 8"));
        mockMvc.perform(get(recordsUrl())).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void invalidGradeReturnsBadRequestWithTheReason() throws Exception {
        mockMvc.perform(post(recordsUrl()).contentType(MediaType.APPLICATION_JSON).content(body(ip, 21)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Grade must be between 0 and 20, but was 21"));
    }

    @Test
    void sameAttemptTwiceReturnsConflict() throws Exception {
        add(ip, 8);

        mockMvc.perform(post(recordsUrl()).contentType(MediaType.APPLICATION_JSON).content(body(ip, 12)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("There is already a record for IP in 2025/2026"));
    }

    @Test
    void unknownCourseUnitOrStudentIsNotFound() throws Exception {
        mockMvc.perform(post(recordsUrl()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"courseUnitId\": 9999, \"academicYear\": \"2025/2026\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Course unit 9999 does not exist"));
        mockMvc.perform(post("/api/students/9999/academic-records").contentType(MediaType.APPLICATION_JSON)
                        .content(body(ip, 12)))
                .andExpect(status().isNotFound());
    }

    @Test
    void gradeCanBeChangedAndDeletedAndTheStatusFollows() throws Exception {
        String id = add(ip, null);

        mockMvc.perform(put("/api/academic-records/" + id + "/grade").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grade\": 14}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.grade").value(14))
                .andExpect(jsonPath("$.status").value("PASSED"));
        mockMvc.perform(put("/api/academic-records/" + id + "/grade").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grade\": 9}"))
                .andExpect(jsonPath("$.status").value("FAILED"));
        mockMvc.perform(delete("/api/academic-records/" + id + "/grade"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.grade").doesNotExist())
                .andExpect(jsonPath("$.status").value("ENROLLED"));
        mockMvc.perform(get(recordsUrl()))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("ENROLLED"));
    }

    @Test
    void aGradeOutsideTheScaleIsRefusedAndNothingChanges() throws Exception {
        String id = add(ip, 12);

        mockMvc.perform(put("/api/academic-records/" + id + "/grade").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grade\": 25}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(delete("/api/academic-records/9999/grade")).andExpect(status().isNotFound());
        mockMvc.perform(get(recordsUrl())).andExpect(jsonPath("$[0].grade").value(12));
    }

    @Test
    void deletingAGradeThatDoesNotExistIsRefused() throws Exception {
        String id = add(ip, null);

        mockMvc.perform(delete("/api/academic-records/" + id + "/grade"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("The IP record of 2025/2026 has no final grade to delete"));
    }

    @Test
    void anAdminCanRemoveACourseUnitFromTheHistory() throws Exception {
        String id = add(ip, 14);

        mockMvc.perform(delete("/api/academic-records/" + id)).andExpect(status().isNoContent());
        mockMvc.perform(get(recordsUrl())).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void recordsOfUnknownStudentReturnNotFound() throws Exception {
        mockMvc.perform(get("/api/students/9999/academic-records"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Student 9999 does not exist"));
    }
}
