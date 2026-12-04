package pt.upt.studymatch.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
import pt.upt.studymatch.domain.Student;
import pt.upt.studymatch.repository.AcademicRecordRepository;
import pt.upt.studymatch.repository.CourseUnitRepository;
import pt.upt.studymatch.repository.DegreeRepository;
import pt.upt.studymatch.repository.StudentRepository;

/**
 * Admins change and delete degrees and course units. Codes and names are each unique on their own
 * (ignoring case and extra spaces), and nothing still in use is deleted.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(roles = "ADMIN")
class StructureEditingApiIntegrationTest {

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

    private Degree lei;
    private Degree lig;
    private CourseUnit ip;
    private CourseUnit md;

    @BeforeEach
    void createData() {
        lei = degreeRepository.save(new Degree("LEI", "Engenharia Informática"));
        lig = degreeRepository.save(new Degree("LIG", "Informática de Gestão"));
        ip = courseUnitRepository.save(new CourseUnit("IP", "Introdução à Programação", 6, 1, 1, Set.of(lei, lig)));
        md = courseUnitRepository.save(new CourseUnit("MD", "Matemática Discreta", 6, 1, 1, Set.of(lei)));
    }

    private static String degree(String code, String name) {
        return "{\"code\": \"" + code + "\", \"name\": \"" + name + "\"}";
    }

    private static String courseUnit(String code, String name, int semester, Degree... degrees) {
        String ids = String.join(", ", java.util.Arrays.stream(degrees).map(d -> String.valueOf(d.getId())).toList());
        return """
                {"code": "%s", "name": "%s", "ects": 6, "curricularYear": 1, "semester": %d, "degreeIds": [%s]}
                """.formatted(code, name, semester, ids);
    }

    // Degrees

    @Test
    void aDegreeCanBeChangedKeepingItsOwnCodeAndName() throws Exception {
        mockMvc.perform(put("/api/degrees/" + lei.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content(degree("lei", "Engenharia Informática")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("LEI"));
        mockMvc.perform(put("/api/degrees/" + lei.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content(degree("LEI", "  Licenciatura em   Engenharia Informática ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Licenciatura em Engenharia Informática"));
    }

    @Test
    void degreeCodesAndNamesAreEachUnique() throws Exception {
        mockMvc.perform(post("/api/degrees").contentType(MediaType.APPLICATION_JSON)
                        .content(degree("LCD", "informática de gestão")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("A degree named informática de gestão already exists"));
        mockMvc.perform(put("/api/degrees/" + lei.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content(degree(" lig ", "Outro nome")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Degree code LIG already exists"));
        mockMvc.perform(put("/api/degrees/" + lei.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content(degree("LEI", "INFORMÁTICA DE GESTÃO")))
                .andExpect(status().isConflict());
    }

    @Test
    void anUnusedDegreeCanBeDeleted() throws Exception {
        Degree lcd = degreeRepository.save(new Degree("LCD", "Ciência de Dados"));

        mockMvc.perform(delete("/api/degrees/" + lcd.getId())).andExpect(status().isNoContent());
        assertThat(degreeRepository.findById(lcd.getId())).isEmpty();
    }

    @Test
    void aDegreeInUseIsKept() throws Exception {
        studentRepository.save(new Student("52031", "Ana Sousa", "52031@alunos.upt.pt", lei, 2025));

        mockMvc.perform(delete("/api/degrees/" + lei.getId()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Degree LEI cannot be deleted because it is still used by: 1 student, 2 course units"));
        mockMvc.perform(delete("/api/degrees/9999")).andExpect(status().isNotFound());
    }

    // Course units

    @Test
    void aCourseUnitCanBeChangedKeepingTheSemesterOfItsRecords() throws Exception {
        Student ana = studentRepository.save(new Student("52031", "Ana Sousa", "52031@alunos.upt.pt", lei, 2025));
        AcademicRecord record = recordRepository.save(new AcademicRecord(ana, md, "2025/2026", 1, RecordStatus.PASSED, 14));

        mockMvc.perform(put("/api/course-units/" + md.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content(courseUnit("MD", "Matemática Discreta I", 2, lei)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Matemática Discreta I"))
                .andExpect(jsonPath("$.semester").value(2));
        assertThat(recordRepository.findById(record.getId()).orElseThrow().getSemester()).isEqualTo(1);
    }

    @Test
    void courseUnitCodesAndNamesAreEachUnique() throws Exception {
        mockMvc.perform(post("/api/course-units").contentType(MediaType.APPLICATION_JSON)
                        .content(courseUnit("MD2", "matemática  discreta", 1, lei)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("A course unit named matemática discreta already exists"));
        mockMvc.perform(put("/api/course-units/" + md.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content(courseUnit("ip", "Matemática Discreta", 1, lei)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Course unit code IP already exists"));
    }

    @Test
    void aDegreeWithStudentRecordsCannotBeTakenOutOfACourseUnit() throws Exception {
        Student carla = studentRepository.save(new Student("53015", "Carla Mendes", "53015@alunos.upt.pt", lig, 2026));
        recordRepository.save(new AcademicRecord(carla, ip, "2026/2027", 1, RecordStatus.ENROLLED, null));

        mockMvc.perform(put("/api/course-units/" + ip.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content(courseUnit("IP", "Introdução à Programação", 1, lei)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("LIG cannot be removed from IP because it is still used by: "
                        + "1 academic record of a student of that degree"));
        mockMvc.perform(put("/api/course-units/" + ip.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content(courseUnit("IP", "Introdução à Programação", 1, lig)))
                .andExpect(status().isOk());
    }

    @Test
    void anUnusedCourseUnitCanBeDeletedButOneWithRecordsIsKept() throws Exception {
        Student ana = studentRepository.save(new Student("52031", "Ana Sousa", "52031@alunos.upt.pt", lei, 2025));
        recordRepository.save(new AcademicRecord(ana, ip, "2025/2026", 1, RecordStatus.PASSED, 15));

        mockMvc.perform(delete("/api/course-units/" + ip.getId()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Course unit IP cannot be deleted because it is still used by: 1 academic record"));
        mockMvc.perform(delete("/api/course-units/" + md.getId())).andExpect(status().isNoContent());
        assertThat(courseUnitRepository.findById(md.getId())).isEmpty();
        assertThat(recordRepository.count()).isEqualTo(1);
    }

    @Test
    @WithMockUser(roles = "TEACHER")
    void teachersCannotChangeOrDeleteTheStructure() throws Exception {
        mockMvc.perform(put("/api/degrees/" + lei.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content(degree("LEI", "Outro")))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/course-units/" + md.getId())).andExpect(status().isForbidden());
        assertThat(courseUnitRepository.findById(md.getId())).isPresent();
    }
}
