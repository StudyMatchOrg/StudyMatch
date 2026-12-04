package pt.upt.studymatch.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import pt.upt.studymatch.exception.BusinessRuleException;

class CourseUnitStaffTest {

    private static final Degree LEI = new Degree("LEI", "Engenharia Informática");

    private static UserAccount account(long id, String username, Role role) {
        UserAccount account = new UserAccount(username, username, "not-used", role);
        ReflectionTestUtils.setField(account, "id", id);
        return account;
    }

    private final UserAccount marta = account(1, "marta", Role.TEACHER);
    private final UserAccount rui = account(2, "rui", Role.TEACHER);
    private final UserAccount ines = account(3, "ines", Role.TEACHER);
    private final CourseUnit aed = new CourseUnit("AED", "Algoritmos e Estruturas de Dados", 7.5, 2, 1, Set.of(LEI));

    @Test
    void theTeacherInChargeAlsoTeachesTheCourseUnit() {
        aed.assignStaff(marta, Set.of(rui));

        assertThat(aed.isCoordinatedBy(marta)).isTrue();
        assertThat(aed.isTaughtBy(marta)).isTrue();
        assertThat(aed.isCoordinatedBy(rui)).isFalse();
        assertThat(aed.isTaughtBy(rui)).isTrue();
        assertThat(aed.isTaughtBy(ines)).isFalse();
    }

    @Test
    void theTeacherInChargeIsNotRepeatedAmongTheOthers() {
        aed.assignStaff(marta, Set.of(marta, rui));

        assertThat(aed.getTeachers()).containsExactly(rui);
    }

    @Test
    void aCourseUnitCanHaveNoTeacherInCharge() {
        aed.assignStaff(null, Set.of(rui));

        assertThat(aed.getCoordinator()).isNull();
        assertThat(aed.isCoordinatedBy(rui)).isFalse();
        assertThat(aed.isTaughtBy(rui)).isTrue();
    }

    @Test
    void administratorsCannotBeAssigned() {
        UserAccount admin = account(9, "admin", Role.ADMIN);

        assertThatThrownBy(() -> aed.assignStaff(admin, Set.of())).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> aed.assignStaff(marta, Set.of(admin))).isInstanceOf(BusinessRuleException.class);
        assertThat(aed.getCoordinator()).isNull();
    }
}
