package pt.upt.studymatch.demo;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import pt.upt.studymatch.domain.UserAccount;
import pt.upt.studymatch.repository.CourseUnitRepository;
import pt.upt.studymatch.repository.UserAccountRepository;

/**
 * Who teaches the demo course units, so the demo can show the teacher-in-charge rules: "teacher"
 * is in charge of AED, BD and QS and also teaches IP; "teacher2" is in charge of IP, POO, MD, ES
 * and RC and also teaches AED. Only done while no demo course unit has teachers yet.
 */
@Component
@Order(15)
@ConditionalOnProperty(name = "studymatch.demo-data.enabled", havingValue = "true")
public class CourseUnitStaffDemoData implements ApplicationRunner {

    private final CourseUnitRepository courseUnitRepository;
    private final UserAccountRepository accountRepository;

    public CourseUnitStaffDemoData(CourseUnitRepository courseUnitRepository, UserAccountRepository accountRepository) {
        this.courseUnitRepository = courseUnitRepository;
        this.accountRepository = accountRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        UserAccount marta = accountRepository.findByUsername("teacher").orElse(null);
        UserAccount rui = accountRepository.findByUsername("teacher2").orElse(null);
        boolean alreadyAssigned = courseUnitRepository.findAll().stream()
                .anyMatch(unit -> unit.getCoordinator() != null || !unit.getTeachers().isEmpty());
        if (marta == null || rui == null || alreadyAssigned) {
            return;
        }
        assign("AED", marta, rui);
        assign("BD", marta);
        assign("QS", marta);
        assign("IP", rui, marta);
        assign("POO", rui);
        assign("MD", rui);
        assign("ES", rui);
        assign("RC", rui);
    }

    private void assign(String code, UserAccount coordinator, UserAccount... teachers) {
        Set<UserAccount> others = Arrays.stream(teachers).collect(Collectors.toSet());
        courseUnitRepository.findByCode(code).ifPresent(unit -> unit.assignStaff(coordinator, others));
    }
}
