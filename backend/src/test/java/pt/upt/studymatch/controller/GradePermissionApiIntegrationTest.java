package pt.upt.studymatch.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import pt.upt.studymatch.domain.AcademicRecord;
import pt.upt.studymatch.domain.CourseUnit;
import pt.upt.studymatch.domain.Degree;
import pt.upt.studymatch.domain.RecordStatus;
import pt.upt.studymatch.domain.Role;
import pt.upt.studymatch.domain.Student;
import pt.upt.studymatch.domain.UserAccount;
import pt.upt.studymatch.repository.AcademicRecordRepository;
import pt.upt.studymatch.repository.CourseUnitRepository;
import pt.upt.studymatch.repository.DegreeRepository;
import pt.upt.studymatch.repository.StudentRepository;
import pt.upt.studymatch.repository.UserAccountRepository;

/**
 * Who may change grades: an admin, or the teacher in charge (regente) of the record's course unit.
 * Teaching the course unit without being in charge of it is not enough. Adding course units to a
 * student's history is for admins only.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(username = "marta", roles = "TEACHER")
class GradePermissionApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DegreeRepository degreeRepository;

    @Autowired
    private CourseUnitRepository courseUnitRepository;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private AcademicRecordRepository recordRepository;

    @Autowired
    private UserAccountRepository accountRepository;

    private Student ana;
    private CourseUnit aed;
    private AcademicRecord aedRecord;
    private AcademicRecord bdRecord;

    @BeforeEach
    void createData() {
        UserAccount marta = accountRepository.save(new UserAccount("marta", "Prof. Marta", "not-used", Role.TEACHER));
        UserAccount rui = accountRepository.save(new UserAccount("rui", "Prof. Rui", "not-used", Role.TEACHER));
        accountRepository.save(new UserAccount("admin", "Administrator", "not-used", Role.ADMIN));
        Degree lei = degreeRepository.save(new Degree("LEI", "Engenharia Informática"));
        aed = new CourseUnit("AED", "Algoritmos e Estruturas de Dados", 7.5, 2, 1, Set.of(lei));
        aed.assignStaff(marta, Set.of(rui));
        aed = courseUnitRepository.save(aed);
        CourseUnit bd = new CourseUnit("BD", "Bases de Dados", 6, 2, 1, Set.of(lei));
        bd.assignStaff(rui, Set.of());
        bd = courseUnitRepository.save(bd);
        ana = studentRepository.save(new Student("52031", "Ana Sousa", "52031@alunos.upt.pt", lei, 2025));
        aedRecord = recordRepository.save(new AcademicRecord(ana, aed, "2026/2027", null));
        bdRecord = recordRepository.save(new AcademicRecord(ana, bd, "2026/2027", 12));
    }

    private String gradeUrl(AcademicRecord record) {
        return "/api/academic-records/" + record.getId() + "/grade";
    }

    @Test
    void theTeacherInChargeCanSetChangeAndDeleteGrades() throws Exception {
        mockMvc.perform(put(gradeUrl(aedRecord)).contentType(MediaType.APPLICATION_JSON).content("{\"grade\": 15}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PASSED"));
        mockMvc.perform(delete(gradeUrl(aedRecord)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ENROLLED"));
    }

    @Test
    @WithMockUser(username = "rui", roles = "TEACHER")
    void teachingTheCourseUnitWithoutBeingInChargeIsNotEnough() throws Exception {
        mockMvc.perform(put(gradeUrl(aedRecord)).contentType(MediaType.APPLICATION_JSON).content("{\"grade\": 15}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Only the teacher in charge of AED or an administrator can do this"));
        assertThat(recordRepository.findById(aedRecord.getId()).orElseThrow().getStatus()).isEqualTo(RecordStatus.ENROLLED);
    }

    @Test
    void theGradesOfAnotherCourseUnitCannotBeChanged() throws Exception {
        mockMvc.perform(put(gradeUrl(bdRecord)).contentType(MediaType.APPLICATION_JSON).content("{\"grade\": 18}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete(gradeUrl(bdRecord))).andExpect(status().isForbidden());
        assertThat(recordRepository.findById(bdRecord.getId()).orElseThrow().getGrade()).isEqualTo(12);
    }

    @Test
    void teachersCannotAddOrRemoveCourseUnits() throws Exception {
        mockMvc.perform(post("/api/students/" + ana.getId() + "/academic-records").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"courseUnitId\": " + aed.getId() + ", \"academicYear\": \"2027/2028\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/academic-records/" + aedRecord.getId())).andExpect(status().isForbidden());
        assertThat(recordRepository.count()).isEqualTo(2);
    }

    @Test
    void teachersSeeWhichGradesTheyCanChange() throws Exception {
        mockMvc.perform(get("/api/students/" + ana.getId() + "/academic-records"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].courseUnit.code").value("AED"))
                .andExpect(jsonPath("$[0].canEditGrade").value(true))
                .andExpect(jsonPath("$[0].canRemove").value(false))
                .andExpect(jsonPath("$[1].courseUnit.code").value("BD"))
                .andExpect(jsonPath("$[1].canEditGrade").value(false));
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void anAdminCanChangeAnyGrade() throws Exception {
        mockMvc.perform(put(gradeUrl(bdRecord)).contentType(MediaType.APPLICATION_JSON).content("{\"grade\": 8}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FAILED"));
    }
}
