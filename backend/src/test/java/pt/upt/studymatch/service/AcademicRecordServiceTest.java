package pt.upt.studymatch.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pt.upt.studymatch.domain.AcademicRecord;
import pt.upt.studymatch.domain.CourseUnit;
import pt.upt.studymatch.domain.Degree;
import pt.upt.studymatch.domain.RecordStatus;
import pt.upt.studymatch.domain.Role;
import pt.upt.studymatch.domain.Student;
import pt.upt.studymatch.domain.UserAccount;
import pt.upt.studymatch.dto.AcademicRecordRequest;
import pt.upt.studymatch.exception.ConflictException;
import pt.upt.studymatch.exception.ForbiddenException;
import pt.upt.studymatch.exception.NotFoundException;
import pt.upt.studymatch.repository.AcademicRecordRepository;
import pt.upt.studymatch.repository.CourseUnitRepository;
import pt.upt.studymatch.security.CourseUnitAccess;
import pt.upt.studymatch.security.CurrentUser;

@ExtendWith(MockitoExtension.class)
class AcademicRecordServiceTest {

    private static final Degree LEI = new Degree("LEI", "Engenharia Informática");
    private static final Student ANA = new Student("52031", "Ana Sousa", "52031@alunos.upt.pt", LEI, 2025);
    private static final CourseUnit MD = new CourseUnit("MD", "Matemática Discreta", 6, 1, 1, Set.of(LEI));
    private static final UserAccount TEACHER = new UserAccount("marta", "Prof. Marta", "not-used", Role.TEACHER);

    @Mock
    private AcademicRecordRepository recordRepository;

    @Mock
    private CourseUnitRepository courseUnitRepository;

    @Mock
    private StudentService studentService;

    @Mock
    private CourseUnitAccess access;

    @Mock
    private CurrentUser currentUser;

    @InjectMocks
    private AcademicRecordService recordService;

    @Test
    void retakeInALaterYearIsAccepted() {
        when(recordRepository.save(any(AcademicRecord.class))).thenAnswer(call -> call.getArgument(0));

        AcademicRecord failed = recordService.record(ANA, MD, "2025/2026", 8);
        AcademicRecord retake = recordService.record(ANA, MD, "2026/2027", 12);

        assertThat(failed.getStatus()).isEqualTo(RecordStatus.FAILED);
        assertThat(retake.getGrade()).isEqualTo(12);
        assertThat(retake.getStatus()).isEqualTo(RecordStatus.PASSED);
    }

    @Test
    void secondRecordInTheSameYearIsAConflict() {
        when(recordRepository.existsByStudentIdAndCourseUnitIdAndAcademicYear(any(), any(), any())).thenReturn(true);

        assertThatThrownBy(() -> recordService.record(ANA, MD, "2025/2026", 12))
                .isInstanceOf(ConflictException.class)
                .hasMessage("There is already a record for MD in 2025/2026");
        verify(recordRepository, never()).save(any());
    }

    @Test
    void unknownCourseUnitIsNotFound() {
        when(studentService.requireStudent(1L)).thenReturn(ANA);
        when(courseUnitRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> recordService.add(1L, new AcademicRecordRequest(99L, "2025/2026", 12, null, null)))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Course unit 99 does not exist");
    }

    @Test
    void changingAGradeKeepsTheSameRecord() {
        AcademicRecord record = new AcademicRecord(ANA, MD, "2025/2026", 8);
        when(recordRepository.findById(5L)).thenReturn(Optional.of(record));
        when(access.requireCoordinator(MD)).thenReturn(TEACHER);

        recordService.changeGrade(5L, 13);

        assertThat(record.getStatus()).isEqualTo(RecordStatus.PASSED);
        assertThat(record.getGrade()).isEqualTo(13);
    }

    @Test
    void deletingTheGradeMakesTheStudentEnrolledAgain() {
        AcademicRecord record = new AcademicRecord(ANA, MD, "2025/2026", 13);
        when(recordRepository.findById(5L)).thenReturn(Optional.of(record));
        when(access.requireCoordinator(MD)).thenReturn(TEACHER);

        recordService.removeGrade(5L);

        assertThat(record.getGrade()).isNull();
        assertThat(record.getStatus()).isEqualTo(RecordStatus.ENROLLED);
    }

    @Test
    void aTeacherNotInChargeCannotChangeTheGrade() {
        AcademicRecord record = new AcademicRecord(ANA, MD, "2025/2026", 13);
        when(recordRepository.findById(5L)).thenReturn(Optional.of(record));
        when(access.requireCoordinator(MD)).thenThrow(new ForbiddenException("Only the teacher in charge of MD"));

        assertThatThrownBy(() -> recordService.changeGrade(5L, 7)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> recordService.removeGrade(5L)).isInstanceOf(ForbiddenException.class);
        assertThat(record.getGrade()).isEqualTo(13);
    }

    @Test
    void unknownRecordIsNotFound() {
        when(recordRepository.findById(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> recordService.delete(5L))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Academic record 5 does not exist");
    }
}
