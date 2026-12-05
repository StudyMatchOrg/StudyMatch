package pt.upt.studymatch.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import pt.upt.studymatch.domain.CourseUnit;
import pt.upt.studymatch.domain.Degree;
import pt.upt.studymatch.domain.GroupingContext;
import pt.upt.studymatch.domain.Role;
import pt.upt.studymatch.domain.UserAccount;
import pt.upt.studymatch.repository.CourseUnitRepository;
import pt.upt.studymatch.repository.DegreeRepository;
import pt.upt.studymatch.repository.GroupingContextRepository;
import pt.upt.studymatch.repository.UserAccountRepository;

/**
 * Admins change and delete accounts. There is always an admin left, nobody deletes their own
 * account or changes their own role, and accounts still in use are kept. Passwords never come back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(username = "boss", roles = "ADMIN")
class AccountManagementApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserAccountRepository accountRepository;

    @Autowired
    private DegreeRepository degreeRepository;

    @Autowired
    private CourseUnitRepository courseUnitRepository;

    @Autowired
    private GroupingContextRepository contextRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private UserAccount boss;
    private UserAccount marta;

    @BeforeEach
    void createAccounts() {
        boss = accountRepository.save(new UserAccount("boss", "The Admin", passwordEncoder.encode("admin-pass"), Role.ADMIN));
        marta = accountRepository.save(
                new UserAccount("marta", "Prof. Marta", passwordEncoder.encode("teacher-pass"), Role.TEACHER));
    }

    private static String update(String displayName, String role, String password) {
        return "{\"displayName\": \"" + displayName + "\", \"role\": \"" + role + "\""
                + (password == null ? "" : ", \"password\": \"" + password + "\"") + "}";
    }

    @Test
    void anAccountCanBeChangedWithoutShowingThePassword() throws Exception {
        mockMvc.perform(put("/api/accounts/" + marta.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content(update("Prof. Marta Lopes", "TEACHER", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("marta"))
                .andExpect(jsonPath("$.displayName").value("Prof. Marta Lopes"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
        assertThat(passwordEncoder.matches("teacher-pass", accountRepository.findById(marta.getId()).orElseThrow()
                .getPasswordHash())).isTrue();
    }

    @Test
    void aNewPasswordReplacesTheOldOne() throws Exception {
        mockMvc.perform(put("/api/accounts/" + marta.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content(update("Prof. Marta", "TEACHER", "new-password")))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"marta\",\"password\":\"new-password\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/accounts/" + marta.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content(update("Prof. Marta", "TEACHER", "short")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("The password needs at least 8 characters"));
    }

    @Test
    void theLastAdminCannotBeMadeATeacherOrDeleted() throws Exception {
        UserAccount other = accountRepository.save(new UserAccount("other", "Other Admin", "not-used", Role.ADMIN));

        mockMvc.perform(put("/api/accounts/" + other.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content(update("Other Admin", "TEACHER", null)))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/accounts/" + boss.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content(update("The Admin", "TEACHER", null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("You cannot change your own role"));
    }

    @Test
    @WithMockUser(username = "marta", roles = "ADMIN")
    void theLastAdminIsProtectedEvenFromAnotherAccount() throws Exception {
        mockMvc.perform(put("/api/accounts/" + boss.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content(update("The Admin", "TEACHER", null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("boss is the last administrator and cannot be made a teacher"));
        mockMvc.perform(delete("/api/accounts/" + boss.getId()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("boss is the last administrator and cannot be deleted"));
    }

    @Test
    void nobodyDeletesTheirOwnAccount() throws Exception {
        mockMvc.perform(delete("/api/accounts/" + boss.getId()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("You cannot delete your own account"));
    }

    @Test
    void anUnusedAccountCanBeDeleted() throws Exception {
        mockMvc.perform(delete("/api/accounts/" + marta.getId())).andExpect(status().isNoContent());
        assertThat(accountRepository.findByUsername("marta")).isEmpty();
        mockMvc.perform(delete("/api/accounts/9999")).andExpect(status().isNotFound());
    }

    @Test
    void anAccountThatTeachesOrOwnsProjectsIsKept() throws Exception {
        Degree lei = degreeRepository.save(new Degree("LEI", "Engenharia Informática"));
        CourseUnit aed = new CourseUnit("AED", "Algoritmos e Estruturas de Dados", 7.5, 2, 1, Set.of(lei));
        aed.assignStaff(marta, Set.of());
        courseUnitRepository.save(aed);
        contextRepository.save(new GroupingContext("Mini-project", null, null, null, 4, marta,
                LocalDateTime.of(2026, 11, 2, 10, 0)));

        mockMvc.perform(delete("/api/accounts/" + marta.getId()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", allOf(
                        startsWith("Account marta cannot be deleted because it is still used by: "),
                        containsString("1 project"), containsString("teacher in charge of AED"))));
    }

    @Test
    @WithMockUser(username = "marta", roles = "TEACHER")
    void teachersCannotManageAccounts() throws Exception {
        mockMvc.perform(put("/api/accounts/" + marta.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content(update("Marta", "ADMIN", null)))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/accounts/" + boss.getId())).andExpect(status().isForbidden());
    }
}
