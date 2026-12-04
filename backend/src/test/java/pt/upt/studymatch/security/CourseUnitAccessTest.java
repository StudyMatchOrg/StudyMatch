package pt.upt.studymatch.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import pt.upt.studymatch.domain.CourseUnit;
import pt.upt.studymatch.domain.Degree;
import pt.upt.studymatch.domain.Role;
import pt.upt.studymatch.domain.UserAccount;
import pt.upt.studymatch.exception.ForbiddenException;
import pt.upt.studymatch.repository.CourseUnitRepository;

/** The teacher in charge manages grades and weights; every teacher of the course unit manages its calendar. */
@ExtendWith(MockitoExtension.class)
class CourseUnitAccessTest {

    private static final Degree LEI = new Degree("LEI", "Engenharia Informática");

    @Mock
    private CurrentUser currentUser;

    @Mock
    private CourseUnitRepository courseUnitRepository;

    @InjectMocks
    private CourseUnitAccess access;

    private static UserAccount account(long id, String username, Role role) {
        UserAccount account = new UserAccount(username, username, "not-used", role);
        ReflectionTestUtils.setField(account, "id", id);
        return account;
    }

    private final UserAccount admin = account(1, "admin", Role.ADMIN);
    private final UserAccount marta = account(2, "marta", Role.TEACHER);
    private final UserAccount rui = account(3, "rui", Role.TEACHER);
    private final UserAccount ines = account(4, "ines", Role.TEACHER);

    private CourseUnit aed() {
        CourseUnit aed = new CourseUnit("AED", "Algoritmos e Estruturas de Dados", 7.5, 2, 1, Set.of(LEI));
        aed.assignStaff(marta, Set.of(rui));
        return aed;
    }

    @Test
    void anAdminAndTheTeacherInChargeCanCoordinate() {
        CourseUnit aed = aed();

        assertThat(access.canCoordinate(admin, aed)).isTrue();
        assertThat(access.canCoordinate(marta, aed)).isTrue();
        assertThat(access.canCoordinate(rui, aed)).isFalse();
        assertThat(access.canCoordinate(ines, aed)).isFalse();
    }

    @Test
    void everyTeacherOfTheCourseUnitTeachesIt() {
        CourseUnit aed = aed();

        assertThat(access.teaches(admin, aed)).isTrue();
        assertThat(access.teaches(rui, aed)).isTrue();
        assertThat(access.teaches(ines, aed)).isFalse();
    }

    @Test
    void theCurrentAccountIsCheckedAgainstTheCourseUnit() {
        CourseUnit aed = aed();
        when(currentUser.require()).thenReturn(rui);

        assertThat(access.requireTeacherOf(aed)).isSameAs(rui);
        assertThatThrownBy(() -> access.requireCoordinator(aed))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("Only the teacher in charge of AED or an administrator can do this");
    }

    @Test
    void aTeacherOfAnotherCourseUnitIsRefused() {
        when(currentUser.require()).thenReturn(ines);

        assertThatThrownBy(() -> access.requireTeacherOf(aed()))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("Only the teachers of AED or an administrator can do this");
    }

    @Test
    void anAdminSeesEveryCourseUnitAndATeacherOnlyTheirOwn() {
        when(courseUnitRepository.findIdsTaughtBy(3L)).thenReturn(Set.of(10L));

        assertThat(access.scopeOf(admin).includes(99L)).isTrue();
        TeachingScope scope = access.scopeOf(rui);
        assertThat(scope.includes(10L)).isTrue();
        assertThat(scope.includes(11L)).isFalse();
    }
}
