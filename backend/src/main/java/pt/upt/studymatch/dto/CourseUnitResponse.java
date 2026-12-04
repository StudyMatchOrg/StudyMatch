package pt.upt.studymatch.dto;

import java.util.Comparator;
import java.util.List;
import pt.upt.studymatch.domain.CourseUnit;
import pt.upt.studymatch.domain.Degree;
import pt.upt.studymatch.domain.UserAccount;

/** A course unit with its degrees and who teaches it: the teacher in charge and the other teachers. */
public record CourseUnitResponse(
        Long id, String code, String name, double ects, int curricularYear, int semester,
        List<String> degreeCodes, List<Long> degreeIds, Teacher coordinator, List<Teacher> teachers) {

    public record Teacher(Long id, String displayName) {

        static Teacher from(UserAccount account) {
            return account == null ? null : new Teacher(account.getId(), account.getDisplayName());
        }
    }

    public static CourseUnitResponse from(CourseUnit unit) {
        List<Degree> degrees = unit.getDegrees().stream().sorted(Comparator.comparing(Degree::getCode)).toList();
        List<Teacher> teachers = unit.getTeachers().stream()
                .sorted(Comparator.comparing(UserAccount::getDisplayName))
                .map(Teacher::from)
                .toList();
        return new CourseUnitResponse(unit.getId(), unit.getCode(), unit.getName(), unit.getEcts(),
                unit.getCurricularYear(), unit.getSemester(), degrees.stream().map(Degree::getCode).toList(),
                degrees.stream().map(Degree::getId).toList(), Teacher.from(unit.getCoordinator()), teachers);
    }
}
