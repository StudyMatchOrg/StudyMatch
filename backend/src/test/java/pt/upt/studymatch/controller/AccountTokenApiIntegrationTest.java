package pt.upt.studymatch.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import pt.upt.studymatch.domain.Role;
import pt.upt.studymatch.domain.UserAccount;
import pt.upt.studymatch.repository.UserAccountRepository;

/**
 * A login token is valid for hours, but the account behind it is read on every request: deleting
 * an account or changing its role applies at once.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AccountTokenApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserAccountRepository accountRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    private UserAccount marta;

    @BeforeEach
    void createAccount() {
        marta = accountRepository.save(
                new UserAccount("marta", "Prof. Marta", passwordEncoder.encode("teacher-pass"), Role.TEACHER));
    }

    private String login() throws Exception {
        String body = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"marta\",\"password\":\"teacher-pass\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(body, "$.token");
    }

    @Test
    void aDeletedAccountLosesAccessAtOnce() throws Exception {
        String token = login();
        mockMvc.perform(get("/api/degrees").header(HttpHeaders.AUTHORIZATION, token)).andExpect(status().isOk());

        accountRepository.delete(marta);
        accountRepository.flush();

        mockMvc.perform(get("/api/degrees").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Your login is invalid or has expired. Log in again."));
    }

    @Test
    void aChangedRoleAppliesAtOnce() throws Exception {
        String token = login();
        mockMvc.perform(get("/api/accounts").header(HttpHeaders.AUTHORIZATION, token)).andExpect(status().isForbidden());

        jdbcTemplate.update("update user_account set role = 'ADMIN' where username = 'marta'");
        // Each real request reads the account afresh; this test shares one persistence context.
        entityManager.clear();

        mockMvc.perform(get("/api/accounts").header(HttpHeaders.AUTHORIZATION, token)).andExpect(status().isOk());
    }
}
