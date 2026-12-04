package pt.upt.studymatch.service;

import java.util.HashSet;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.upt.studymatch.domain.CourseUnit;
import pt.upt.studymatch.domain.UserAccount;
import pt.upt.studymatch.dto.CourseUnitResponse;
import pt.upt.studymatch.dto.CourseUnitStaffRequest;
import pt.upt.studymatch.exception.NotFoundException;
import pt.upt.studymatch.repository.CourseUnitRepository;
import pt.upt.studymatch.repository.UserAccountRepository;

/**
 * Who teaches each course unit (admin only, see SecurityConfig). The teacher in charge (regente)
 * manages the course unit's grades and competency weights; all its teachers manage its
 * assessment calendar.
 */
@Service
public class CourseUnitStaffService {

    private final CourseUnitRepository courseUnitRepository;
    private final UserAccountRepository accountRepository;

    public CourseUnitStaffService(CourseUnitRepository courseUnitRepository, UserAccountRepository accountRepository) {
        this.courseUnitRepository = courseUnitRepository;
        this.accountRepository = accountRepository;
    }

    @Transactional
    public CourseUnitResponse assign(Long courseUnitId, CourseUnitStaffRequest request) {
        CourseUnit unit = courseUnitRepository.findById(courseUnitId)
                .orElseThrow(() -> new NotFoundException("Course unit " + courseUnitId + " does not exist"));
        UserAccount coordinator = request.coordinatorId() == null ? null : requireAccount(request.coordinatorId());
        Set<UserAccount> teachers = new HashSet<>();
        Set<Long> seen = new HashSet<>();
        for (Long teacherId : request.teacherIds()) {
            if (seen.add(teacherId)) {
                teachers.add(requireAccount(teacherId));
            }
        }
        unit.assignStaff(coordinator, teachers);
        return CourseUnitResponse.from(unit);
    }

    private UserAccount requireAccount(Long id) {
        return accountRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Account " + id + " does not exist"));
    }
}
