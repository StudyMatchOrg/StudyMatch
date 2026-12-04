package pt.upt.studymatch.domain;

import java.text.Normalizer;
import java.util.Locale;

/**
 * How codes and names are written and compared. Extra spaces are removed and codes are written
 * in capitals, so " bd " and "BD" are the same code, and "Bases  de Dados" and "bases de dados"
 * are the same name (names are compared ignoring case).
 */
public final class Names {

    private Names() {
    }

    /** The text without spaces at the ends and with single spaces inside, or {@code null}. */
    public static String clean(String text) {
        return text == null ? null : text.strip().replaceAll("\\s+", " ");
    }

    /** A code as it is stored: cleaned and in capitals. */
    public static String code(String text) {
        return text == null ? null : clean(text).toUpperCase(Locale.ROOT);
    }

    /** A key for searching: cleaned, in lowercase and without accents, so "joão" matches "Joao". */
    public static String searchKey(String text) {
        if (text == null) {
            return "";
        }
        String decomposed = Normalizer.normalize(clean(text), Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }
}
