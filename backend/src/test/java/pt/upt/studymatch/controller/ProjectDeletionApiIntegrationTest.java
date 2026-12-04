package pt.upt.studymatch.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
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
import pt.upt.studymatch.domain.Degree;
import pt.upt.studymatch.domain.GroupingContext;
import pt.upt.studymatch.domain.Role;
import pt.upt.studymatch.domain.Student;
import pt.upt.studymatch.domain.UserAccount;
import pt.upt.studymatch.repository.CompetencyRepository;
import pt.upt.studymatch.repository.DegreeRepository;
import pt.upt.studymatch.repository.GroupingContextRepository;
import pt.upt.studymatch.repository.StudentRepository;
import pt.upt.studymatch.repository.UserAccountRepository;

/**
 * Deleting projects: the owner or an admin can delete a project, but not once its groups were
 * generated, so that saved groups stay consultable. Another teacher's project does not even exist
 * for them (404).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(username = "marta", roles = "TEACHER")
class ProjectDeletionApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserAccountRepository accountRepository;

    @Autowired
    private DegreeRepository degreeRepository;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private CompetencyRepository competencyRepository;

    @Autowired
    private GroupingContextRepository contextRepository;

    private GroupingContext project;

    @BeforeEach
    void createData() {
        UserAccount marta = accountRepository.save(new UserAccount("marta", "Prof. Marta", "not-used", Role.TEACHER));
        accountRepository.save(new UserAccount("rui", "Prof. Rui", "not-used", Role.TEACHER));
        accountRepository.save(new UserAccount("admin", "Administrator", "not-used", Role.ADMIN));
        Degree lei = degreeRepository.save(new Degree("LEI", "Engenharia Informática"));
        Competency programming = competencyRepository.save(new Competency("PROG", "Programming", null));
        project = new GroupingContext("Mini-project", null, null, null, 2, marta, LocalDateTime.of(2026, 11, 2, 10, 0));
        List<Student> students = List.of(
                studentRepository.save(new Student("1", "Ana", "1@alunos.upt.pt", lei, 2025)),
                studentRepository.save(new Student("2", "Bruno", "2@alunos.upt.pt", lei, 2025)),
                studentRepository.save(new Student("3", "Carla", "3@alunos.upt.pt", lei, 2025)),
                studentRepository.save(new Student("4", "Diogo", "4@alunos.upt.pt", lei, 2025)));
        project.replaceStudents(students);
        project.replaceCompetencies(Map.of(programming, 1.0));
        project = contextRepository.save(project);
    }

    private String projectUrl() {
        return "/api/grouping-contexts/" + project.getId();
    }

    @Test
    void theOwnerCanDeleteAProjectWithoutGroups() throws Exception {
        mockMvc.perform(delete(projectUrl())).andExpect(status().isNoContent());

        mockMvc.perform(get(projectUrl())).andExpect(status().isNotFound());
        assertThat(contextRepository.findById(project.getId())).isEmpty();
        assertThat(studentRepository.count()).isEqualTo(4);
    }

    @Test
    void aProjectWithSavedGroupsIsKept() throws Exception {
        mockMvc.perform(post(projectUrl() + "/group-sets").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"strategy\": \"BALANCED\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(delete(projectUrl()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Project Mini-project has 1 saved group generation and "
                        + "cannot be deleted, so that its groups stay consultable"));
        mockMvc.perform(get(projectUrl())).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "rui", roles = "TEACHER")
    void anotherTeachersProjectCannotBeDeleted() throws Exception {
        mockMvc.perform(delete(projectUrl())).andExpect(status().isNotFound());
        assertThat(contextRepository.findById(project.getId())).isPresent();
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void anAdminCanDeleteAnyProject() throws Exception {
        mockMvc.perform(delete(projectUrl())).andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/grouping-contexts/9999")).andExpect(status().isNotFound());
    }
}
