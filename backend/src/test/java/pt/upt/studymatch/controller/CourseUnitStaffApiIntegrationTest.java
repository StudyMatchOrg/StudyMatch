package pt.upt.studymatch.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import pt.upt.studymatch.domain.CourseUnit;
import pt.upt.studymatch.domain.Degree;
import pt.upt.studymatch.domain.Role;
import pt.upt.studymatch.domain.UserAccount;
import pt.upt.studymatch.repository.CourseUnitRepository;
import pt.upt.studymatch.repository.DegreeRepository;
import pt.upt.studymatch.repository.UserAccountRepository;

/** An admin chooses who teaches each course unit: the teacher in charge (regente) and the others. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(username = "admin", roles = "ADMIN")
class CourseUnitStaffApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DegreeRepository degreeRepository;

    @Autowired
    private CourseUnitRepository courseUnitRepository;

    @Autowired
    private UserAccountRepository accountRepository;

    private CourseUnit aed;
    private UserAccount admin;
    private UserAccount marta;
    private UserAccount rui;

    @BeforeEach
    void createData() {
        admin = accountRepository.save(new UserAccount("admin", "Administrator", "not-used", Role.ADMIN));
        marta = accountRepository.save(new UserAccount("marta", "Prof. Marta Lopes", "not-used", Role.TEACHER));
        rui = accountRepository.save(new UserAccount("rui", "Prof. Rui Almeida", "not-used", Role.TEACHER));
        Degree lei = degreeRepository.save(new Degree("LEI", "Engenharia Informática"));
        aed = courseUnitRepository.save(new CourseUnit("AED", "Algoritmos e Estruturas de Dados", 7.5, 2, 1, Set.of(lei)));
    }

    private String staffUrl() {
        return "/api/course-units/" + aed.getId() + "/staff";
    }

    private static String staff(Long coordinatorId, Long... teacherIds) {
        String ids = String.join(", ", java.util.Arrays.stream(teacherIds).map(String::valueOf).toList());
        return "{\"coordinatorId\": " + coordinatorId + ", \"teacherIds\": [" + ids + "]}";
    }

    @Test
    void theTeacherInChargeAndTheOtherTeachersAreSavedAndListed() throws Exception {
        mockMvc.perform(put(staffUrl()).contentType(MediaType.APPLICATION_JSON)
                        .content(staff(marta.getId(), rui.getId(), marta.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coordinator.displayName").value("Prof. Marta Lopes"))
                .andExpect(jsonPath("$.teachers.length()").value(1))
                .andExpect(jsonPath("$.teachers[0].displayName").value("Prof. Rui Almeida"));

        mockMvc.perform(get("/api/course-units"))
                .andExpect(jsonPath("$[0].coordinator.id").value(marta.getId()))
                .andExpect(jsonPath("$[0].teachers[0].id").value(rui.getId()))
                .andExpect(jsonPath("$[0].degreeCodes[0]").value("LEI"));
    }

    @Test
    void theStaffCanBeCleared() throws Exception {
        mockMvc.perform(put(staffUrl()).contentType(MediaType.APPLICATION_JSON).content(staff(marta.getId(), rui.getId())))
                .andExpect(status().isOk());

        mockMvc.perform(put(staffUrl()).contentType(MediaType.APPLICATION_JSON).content(staff(null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coordinator").doesNotExist())
                .andExpect(jsonPath("$.teachers.length()").value(0));
    }

    @Test
    void onlyTeacherAccountsCanTeach() throws Exception {
        mockMvc.perform(put(staffUrl()).contentType(MediaType.APPLICATION_JSON).content(staff(admin.getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("Only teacher accounts can teach a course unit, but admin is an administrator"));
    }

    @Test
    void unknownAccountsAndCourseUnitsAreNotFound() throws Exception {
        mockMvc.perform(put(staffUrl()).contentType(MediaType.APPLICATION_JSON).content(staff(9999L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Account 9999 does not exist"));
        mockMvc.perform(put("/api/course-units/9999/staff").contentType(MediaType.APPLICATION_JSON).content(staff(null)))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(username = "marta", roles = "TEACHER")
    void teachersCannotChooseWhoTeaches() throws Exception {
        mockMvc.perform(put(staffUrl()).contentType(MediaType.APPLICATION_JSON).content(staff(marta.getId())))
                .andExpect(status().isForbidden());
    }
}
