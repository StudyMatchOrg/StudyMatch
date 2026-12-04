package pt.upt.studymatch.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class NamesTest {

    @Test
    void namesLoseExtraSpaces() {
        assertThat(Names.clean("  Bases   de\tDados ")).isEqualTo("Bases de Dados");
        assertThat(Names.clean(null)).isNull();
    }

    @Test
    void codesAreCleanedAndInCapitals() {
        assertThat(Names.code(" bd ")).isEqualTo("BD");
        assertThat(Names.code(null)).isNull();
    }

    @Test
    void searchKeysIgnoreCaseAndAccents() {
        assertThat(Names.searchKey(" Introdução à  PROGRAMAÇÃO")).isEqualTo("introducao a programacao");
        assertThat(Names.searchKey(null)).isEmpty();
    }

    @Test
    void degreesAndCourseUnitsAreStoredClean() {
        Degree degree = new Degree(" lei ", " Engenharia   Informática ");
        assertThat(degree.getCode()).isEqualTo("LEI");
        assertThat(degree.getName()).isEqualTo("Engenharia Informática");

        CourseUnit unit = new CourseUnit(" bd", "Bases  de Dados ", 6, 2, 1, java.util.Set.of(degree));
        assertThat(unit.getCode()).isEqualTo("BD");
        assertThat(unit.getName()).isEqualTo("Bases de Dados");
    }
}
