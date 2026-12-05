package pt.upt.studymatch.security;

import org.springframework.stereotype.Component;
import pt.upt.studymatch.domain.CourseUnit;
import pt.upt.studymatch.domain.UserAccount;
import pt.upt.studymatch.exception.ForbiddenException;
import pt.upt.studymatch.repository.CourseUnitRepository;

/**
 * Permissions that depend on the course unit, not only on the role. They are checked against
 * the logged-in account and the course unit stored in the database, never against ids sent by
 * the browser:
 *
 * <ul>
 *   <li>Its grades and competency weights: an admin or the teacher in charge (regente).</li>
 *   <li>Its teaching data, such as the assessment calendar: an admin or any of its teachers.</li>
 * </ul>
 */
@Component
public class CourseUnitAccess {

    private final CurrentUser currentUser;
    private final CourseUnitRepository courseUnitRepository;

    public CourseUnitAccess(CurrentUser currentUser, CourseUnitRepository courseUnitRepository) {
        this.currentUser = currentUser;
        this.courseUnitRepository = courseUnitRepository;
    }

    /** True if the account may manage the course unit's grades and competency weights. */
    public boolean canCoordinate(UserAccount account, CourseUnit unit) {
        return account.isAdmin() || unit.isCoordinatedBy(account);
    }

    /** True if the account may manage the course unit's teaching data, such as its assessments. */
    public boolean teaches(UserAccount account, CourseUnit unit) {
        return account.isAdmin() || unit.isTaughtBy(account);
    }

    /** The current account, if it is an admin or the teacher in charge of the course unit; otherwise 403. */
    public UserAccount requireCoordinator(CourseUnit unit) {
        UserAccount account = currentUser.require();
        if (!canCoordinate(account, unit)) {
            throw new ForbiddenException("Only the teacher in charge of " + unit.getCode()
                    + " or an administrator can do this");
        }
        return account;
    }

    /** The current account, if it is an admin or one of the course unit's teachers; otherwise 403. */
    public UserAccount requireTeacherOf(CourseUnit unit) {
        UserAccount account = currentUser.require();
        if (!teaches(account, unit)) {
            throw new ForbiddenException("Only the teachers of " + unit.getCode() + " or an administrator can do this");
        }
        return account;
    }

    /** The course units whose teaching data the account can see. */
    public TeachingScope scopeOf(UserAccount account) {
        return account.isAdmin() ? TeachingScope.EVERY_COURSE_UNIT
                : new TeachingScope(false, courseUnitRepository.findIdsTaughtBy(account.getId()));
    }
}
