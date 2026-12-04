package pt.upt.studymatch.dto;

import pt.upt.studymatch.domain.AcademicRecord;
import pt.upt.studymatch.domain.CourseUnit;
import pt.upt.studymatch.domain.RecordStatus;

/**
 * A record of a student's history. {@code canEditGrade} and {@code canRemove} tell the page which
 * actions the logged-in account may use; the backend checks them again on every change.
 */
public record AcademicRecordResponse(
        Long id, CourseUnitSummary courseUnit, String academicYear, int semester, RecordStatus status,
        Integer grade, boolean canEditGrade, boolean canRemove) {

    public record CourseUnitSummary(Long id, String code, String name, double ects) {
    }

    public static AcademicRecordResponse from(AcademicRecord record, boolean canEditGrade, boolean canRemove) {
        CourseUnit unit = record.getCourseUnit();
        return new AcademicRecordResponse(record.getId(),
                new CourseUnitSummary(unit.getId(), unit.getCode(), unit.getName(), unit.getEcts()),
                record.getAcademicYear(), record.getSemester(), record.getStatus(), record.getGrade(),
                canEditGrade, canRemove);
    }
}
