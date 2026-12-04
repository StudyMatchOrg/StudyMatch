package pt.upt.studymatch.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;
import pt.upt.studymatch.exception.ConflictException;

/** Deletions ask every feature what still uses the data and refuse while anything does. */
class UsageChecksTest {

    private final UsageCheck records = new UsageCheck() {
        @Override
        public List<String> courseUnitUsage(Long courseUnitId) {
            return UsageChecks.count(courseUnitId == 1L ? 12 : 0, "academic record", "academic records");
        }

        @Override
        public List<String> courseUnitDegreeUsage(Long courseUnitId, Long degreeId) {
            return UsageChecks.count(1, "academic record", "academic records");
        }
    };

    private final UsageCheck projects = new UsageCheck() {
        @Override
        public List<String> courseUnitUsage(Long courseUnitId) {
            return UsageChecks.count(courseUnitId == 1L ? 1 : 0, "project", "projects");
        }
    };

    private final UsageChecks checks = new UsageChecks(List.of(records, projects));

    @Test
    void usedDataCannotBeDeletedAndTheMessageSaysWhy() {
        assertThatThrownBy(() -> checks.requireCourseUnitUnused(1L, "Course unit AED"))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Course unit AED cannot be deleted because it is still used by: 12 academic records, 1 project");
        assertThatThrownBy(() -> checks.requireCourseUnitDegreeUnused(1L, 2L, "AED", "LIG"))
                .isInstanceOf(ConflictException.class)
                .hasMessage("LIG cannot be removed from AED because it is still used by: 1 academic record");
    }

    @Test
    void unusedDataCanBeDeleted() {
        assertThatCode(() -> checks.requireCourseUnitUnused(2L, "Course unit QS")).doesNotThrowAnyException();
        assertThatCode(() -> checks.requireDegreeUnused(1L, "Degree LEI")).doesNotThrowAnyException();
        assertThatCode(() -> checks.requireCompetencyUnused(1L, "Competency X")).doesNotThrowAnyException();
        assertThatCode(() -> checks.requireAccountUnused(1L, "Account x")).doesNotThrowAnyException();
    }

    @Test
    void countsUseTheRightWord() {
        assertThat(UsageChecks.count(0, "project", "projects")).isEmpty();
        assertThat(UsageChecks.count(1, "project", "projects")).containsExactly("1 project");
        assertThat(UsageChecks.count(3, "project", "projects")).containsExactly("3 projects");
    }
}
