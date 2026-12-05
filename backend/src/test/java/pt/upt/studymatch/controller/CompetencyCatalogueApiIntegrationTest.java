package pt.upt.studymatch.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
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
import pt.upt.studymatch.domain.Competency;
import pt.upt.studymatch.domain.CompetencyAssessment;
import pt.upt.studymatch.domain.CourseUnit;
import pt.upt.studymatch.domain.CourseUnitCompetency;
import pt.upt.studymatch.domain.Degree;
import pt.upt.studymatch.domain.Role;
import pt.upt.studymatch.domain.Student;
import pt.upt.studymatch.domain.UserAccount;
import pt.upt.studymatch.repository.CompetencyAssessmentRepository;
import pt.upt.studymatch.repository.CompetencyRepository;
import pt.upt.studymatch.repository.CourseUnitCompetencyRepository;
import pt.upt.studymatch.repository.CourseUnitRepository;
import pt.upt.studymatch.repository.DegreeRepository;
import pt.upt.studymatch.repository.StudentRepository;
import pt.upt.studymatch.repository.UserAccountRepository;

/**
 * The competency catalogue is read by everyone but changed only by admins, with unique codes and
 * names. A course unit's weights are changed by its teacher in charge or an admin.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(username = "admin", roles = "ADMIN")
class CompetencyCatalogueApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserAccountRepository accountRepository;

    @Autowired
    private DegreeRepository degreeRepository;

    @Autowired
    private CourseUnitRepository courseUnitRepository;

    @Autowired
    private CompetencyRepository competencyRepository;

    @Autowired
    private CourseUnitCompetencyRepository linkRepository;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private CompetencyAssessmentRepository assessmentRepository;

    private Competency programming;
    private Competency databases;
    private CourseUnit aed;
    private CourseUnit bd;
    private CourseUnitCompetency aedProgramming;

    @BeforeEach
    void createData() {
        accountRepository.save(new UserAccount("admin", "Administrator", "not-used", Role.ADMIN));
        UserAccount marta = accountRepository.save(new UserAccount("marta", "Prof. Marta", "not-used", Role.TEACHER));
        UserAccount rui = accountRepository.save(new UserAccount("rui", "Prof. Rui", "not-used", Role.TEACHER));
        Degree lei = degreeRepository.save(new Degree("LEI", "Engenharia Informática"));
        aed = new CourseUnit("AED", "Algoritmos e Estruturas de Dados", 7.5, 2, 1, Set.of(lei));
        aed.assignStaff(marta, Set.of(rui));
        aed = courseUnitRepository.save(aed);
        bd = new CourseUnit("BD", "Bases de Dados", 6, 2, 1, Set.of(lei));
        bd.assignStaff(rui, Set.of());
        bd = courseUnitRepository.save(bd);
        programming = competencyRepository.save(new Competency("PROG", "Programming", null));
        databases = competencyRepository.save(new Competency("DB", "Databases", null));
        aedProgramming = linkRepository.save(new CourseUnitCompetency(aed, programming, 1.0));
    }

    private static String competency(String code, String name) {
        return "{\"code\": \"" + code + "\", \"name\": \"" + name + "\"}";
    }

    @Test
    void anAdminCanChangeTheCodeAndName() throws Exception {
        mockMvc.perform(put("/api/competencies/" + databases.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content(competency("data", "Data   Management")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("DATA"))
                .andExpect(jsonPath("$.name").value("Data Management"));
        mockMvc.perform(put("/api/competencies/" + databases.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content(competency("DATA", "Data Management")))
                .andExpect(status().isOk());
    }

    @Test
    void codesAndNamesAreEachUnique() throws Exception {
        mockMvc.perform(post("/api/competencies").contentType(MediaType.APPLICATION_JSON)
                        .content(competency("PROG2", "  PROGRAMMING ")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("A competency named PROGRAMMING already exists"));
        mockMvc.perform(put("/api/competencies/" + databases.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content(competency("prog", "Databases")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Competency code PROG already exists"));
        mockMvc.perform(put("/api/competencies/" + databases.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content(competency("DB", "programming")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("A competency named programming already exists"));
    }

    @Test
    void anUnusedCompetencyCanBeDeletedButAUsedOneIsKept() throws Exception {
        Student ana = studentRepository.save(new Student("52031", "Ana Sousa", "52031@alunos.upt.pt",
                degreeRepository.findByCode("LEI").orElseThrow(), 2025));
        assessmentRepository.save(new CompetencyAssessment(ana, programming, 0.6, LocalDate.of(2026, 10, 1)));

        mockMvc.perform(delete("/api/competencies/" + programming.getId()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Competency Programming cannot be deleted because it is "
                        + "still used by: 1 course-unit weight, 1 initial assessment"));
        mockMvc.perform(delete("/api/competencies/" + databases.getId())).andExpect(status().isNoContent());
        assertThat(competencyRepository.findById(databases.getId())).isEmpty();
        mockMvc.perform(delete("/api/competencies/9999")).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(username = "marta", roles = "TEACHER")
    void teachersCanReadTheCatalogueButNotChangeIt() throws Exception {
        mockMvc.perform(get("/api/competencies")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
        mockMvc.perform(post("/api/competencies").contentType(MediaType.APPLICATION_JSON).content(competency("QA", "Quality")))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/competencies/" + databases.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content(competency("DB", "Data")))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/competencies/" + databases.getId())).andExpect(status().isForbidden());
        assertThat(competencyRepository.count()).isEqualTo(2);
    }

    @Test
    @WithMockUser(username = "marta", roles = "TEACHER")
    void theTeacherInChargeChangesTheWeightsOfHerCourseUnit() throws Exception {
        mockMvc.perform(put("/api/course-unit-competencies/" + aedProgramming.getId())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"weight\": 0.5}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/course-unit-competencies").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"courseUnitId\": %d, \"competencyId\": %d, \"weight\": 0.5}"
                                .formatted(bd.getId(), databases.getId())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Only the teacher in charge of BD or an administrator can do this"));
    }

    @Test
    @WithMockUser(username = "rui", roles = "TEACHER")
    void teachingTheCourseUnitIsNotEnoughToChangeItsWeights() throws Exception {
        mockMvc.perform(put("/api/course-unit-competencies/" + aedProgramming.getId())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"weight\": 0.3}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/course-unit-competencies/" + aedProgramming.getId()))
                .andExpect(status().isForbidden());
        assertThat(linkRepository.findById(aedProgramming.getId()).orElseThrow().getWeight()).isEqualTo(1.0);
    }
}
