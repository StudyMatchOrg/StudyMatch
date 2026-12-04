package pt.upt.studymatch.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.upt.studymatch.domain.AcademicRecord;
import pt.upt.studymatch.domain.CourseUnit;
import pt.upt.studymatch.domain.Student;
import pt.upt.studymatch.domain.UserAccount;
import pt.upt.studymatch.dto.AcademicRecordRequest;
import pt.upt.studymatch.dto.AcademicRecordResponse;
import pt.upt.studymatch.exception.BusinessRuleException;
import pt.upt.studymatch.exception.ConflictException;
import pt.upt.studymatch.exception.NotFoundException;
import pt.upt.studymatch.repository.AcademicRecordRepository;
import pt.upt.studymatch.repository.CourseUnitRepository;
import pt.upt.studymatch.security.CourseUnitAccess;
import pt.upt.studymatch.security.CurrentUser;

/**
 * Academic history (UC8). Only an admin adds course units to a student's history or removes them
 * (see SecurityConfig). The final grade of a record can be set, changed or deleted by an admin or
 * by the teacher in charge of its course unit, checked here against the record stored in the
 * database. The status always follows from the grade.
 */
@Service
public class AcademicRecordService {

    private final AcademicRecordRepository recordRepository;
    private final CourseUnitRepository courseUnitRepository;
    private final StudentService studentService;
    private final CourseUnitAccess access;
    private final CurrentUser currentUser;

    public AcademicRecordService(AcademicRecordRepository recordRepository, CourseUnitRepository courseUnitRepository,
            StudentService studentService, CourseUnitAccess access, CurrentUser currentUser) {
        this.recordRepository = recordRepository;
        this.courseUnitRepository = courseUnitRepository;
        this.studentService = studentService;
        this.access = access;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public List<AcademicRecordResponse> findByStudent(Long studentId) {
        studentService.requireStudent(studentId);
        UserAccount account = currentUser.require();
        return recordRepository.findByStudentInOrder(studentId).stream()
                .map(record -> response(record, account))
                .toList();
    }

    @Transactional
    public AcademicRecordResponse add(Long studentId, AcademicRecordRequest request) {
        Student student = studentService.requireStudent(studentId);
        CourseUnit courseUnit = courseUnitRepository.findById(request.courseUnitId())
                .orElseThrow(() -> new NotFoundException("Course unit " + request.courseUnitId() + " does not exist"));
        AcademicRecord.checkClientValues(courseUnit, request.semester(), request.status(), request.grade());
        AcademicRecord record = record(student, courseUnit, request.academicYear(), request.grade());
        return response(record, currentUser.require());
    }

    /**
     * Enrols a student in a course unit in an academic year, applying all academic-history rules.
     * Used by the form and by the CSV import.
     */
    @Transactional
    public AcademicRecord record(Student student, CourseUnit courseUnit, String academicYear, Integer grade) {
        String year = academicYear.trim();
        if (recordRepository.existsByStudentIdAndCourseUnitIdAndAcademicYear(student.getId(), courseUnit.getId(), year)) {
            throw new ConflictException("There is already a record for " + courseUnit.getCode() + " in " + year);
        }
        return recordRepository.save(new AcademicRecord(student, courseUnit, year, grade));
    }

    /** Sets or changes the final grade: an admin, or the teacher in charge of the course unit. */
    @Transactional
    public AcademicRecordResponse changeGrade(Long recordId, int grade) {
        AcademicRecord record = requireRecord(recordId);
        UserAccount account = access.requireCoordinator(record.getCourseUnit());
        record.changeGrade(grade);
        return response(record, account);
    }

    /** Deletes the final grade, so the student is enrolled again without a result. */
    @Transactional
    public AcademicRecordResponse removeGrade(Long recordId) {
        AcademicRecord record = requireRecord(recordId);
        UserAccount account = access.requireCoordinator(record.getCourseUnit());
        if (!record.hasGrade()) {
            throw new BusinessRuleException("The " + record.getCourseUnit().getCode() + " record of "
                    + record.getAcademicYear() + " has no final grade to delete");
        }
        record.removeGrade();
        return response(record, account);
    }

    /** Removes the course unit from the student's history, with its grade (admin only). */
    @Transactional
    public void delete(Long recordId) {
        recordRepository.delete(requireRecord(recordId));
    }

    private AcademicRecordResponse response(AcademicRecord record, UserAccount account) {
        return AcademicRecordResponse.from(record, access.canCoordinate(account, record.getCourseUnit()),
                account.isAdmin());
    }

    private AcademicRecord requireRecord(Long recordId) {
        return recordRepository.findById(recordId)
                .orElseThrow(() -> new NotFoundException("Academic record " + recordId + " does not exist"));
    }
}
