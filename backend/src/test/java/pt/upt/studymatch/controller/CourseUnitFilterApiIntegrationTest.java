package pt.upt.studymatch.controller;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import pt.upt.studymatch.domain.CourseUnit;
import pt.upt.studymatch.domain.Degree;
import pt.upt.studymatch.repository.CourseUnitRepository;
import pt.upt.studymatch.repository.DegreeRepository;

/** Course-unit filters: each one alone, and all together (a course unit must match every one). */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(roles = "ADMIN")
class CourseUnitFilterApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DegreeRepository degreeRepository;

    @Autowired
    private CourseUnitRepository courseUnitRepository;

    private Degree lei;
    private Degree lig;

    @BeforeEach
    void createData() {
        lei = degreeRepository.save(new Degree("LEI", "Engenharia Informática"));
        lig = degreeRepository.save(new Degree("LIG", "Informática de Gestão"));
        courseUnitRepository.save(new CourseUnit("IP", "Introdução à Programação", 6, 1, 1, Set.of(lei, lig)));
        courseUnitRepository.save(new CourseUnit("POO", "Programação Orientada a Objetos", 7.5, 1, 2, Set.of(lei, lig)));
        courseUnitRepository.save(new CourseUnit("AED", "Algoritmos e Estruturas de Dados", 7.5, 2, 1, Set.of(lei)));
        courseUnitRepository.save(new CourseUnit("BD", "Bases de Dados", 6, 2, 1, Set.of(lei, lig)));
        courseUnitRepository.save(new CourseUnit("SI", "Sistemas de Informação", 6, 2, 2, Set.of(lig)));
    }

    @Test
    void withoutFiltersEveryCourseUnitIsListedInCurricularOrder() throws Exception {
        mockMvc.perform(get("/api/course-units"))
                .andExpect(jsonPath("$[*].code", contains("IP", "POO", "AED", "BD", "SI")));
    }

    @Test
    void eachFilterWorksAlone() throws Exception {
        mockMvc.perform(get("/api/course-units").param("code", "o"))
                .andExpect(jsonPath("$[*].code", contains("POO")));
        mockMvc.perform(get("/api/course-units").param("name", "PROGRAMACAO"))
                .andExpect(jsonPath("$[*].code", contains("IP", "POO")));
        mockMvc.perform(get("/api/course-units").param("degreeId", String.valueOf(lig.getId())))
                .andExpect(jsonPath("$[*].code", contains("IP", "POO", "BD", "SI")));
        mockMvc.perform(get("/api/course-units").param("ects", "7.5"))
                .andExpect(jsonPath("$[*].code", contains("POO", "AED")));
        mockMvc.perform(get("/api/course-units").param("curricularYear", "2"))
                .andExpect(jsonPath("$[*].code", contains("AED", "BD", "SI")));
        mockMvc.perform(get("/api/course-units").param("semester", "2"))
                .andExpect(jsonPath("$[*].code", contains("POO", "SI")));
    }

    @Test
    void filtersAreCombined() throws Exception {
        mockMvc.perform(get("/api/course-units")
                        .param("degreeId", String.valueOf(lei.getId()))
                        .param("ects", "6")
                        .param("curricularYear", "2")
                        .param("semester", "1"))
                .andExpect(jsonPath("$[*].code", contains("BD")));
    }

    @Test
    void noMatchGivesAnEmptyListAndEmptyFiltersAreIgnored() throws Exception {
        mockMvc.perform(get("/api/course-units").param("name", "redes").param("semester", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/course-units").param("code", "").param("name", " "))
                .andExpect(jsonPath("$.length()").value(5));
    }

    @Test
    void anUnknownDegreeIsNotFound() throws Exception {
        mockMvc.perform(get("/api/course-units").param("degreeId", "9999")).andExpect(status().isNotFound());
    }
}
