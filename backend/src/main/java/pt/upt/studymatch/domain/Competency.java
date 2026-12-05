package pt.upt.studymatch.domain;

import java.util.regex.Pattern;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import pt.upt.studymatch.exception.BusinessRuleException;

/**
 * Something a student can be good at, e.g. Programming or Databases. Competencies are data,
 * not hard-coded, so new ones can be added without changing the code. They form one catalogue
 * for the whole application, managed by admins; codes and names are unique.
 */
@Entity
public class Competency {

    private static final Pattern CODE_FORMAT = Pattern.compile("[A-Z0-9_]{2,20}");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String code;

    @Column(nullable = false, unique = true, length = 100)
    private String name;

    @Column(length = 300)
    private String description;

    protected Competency() {
        // required by JPA
    }

    public Competency(String code, String name, String description) {
        change(code, name, description);
    }

    /**
     * Changes the code, name and description. Saved groups keep a copy of the competency's code
     * and name, so earlier generations still show what they were generated with.
     */
    public void change(String code, String name, String description) {
        String cleanCode = code == null ? null : code.strip();
        if (cleanCode == null || !CODE_FORMAT.matcher(cleanCode).matches()) {
            throw new BusinessRuleException(
                    "Competency code must have 2 to 20 characters: capital letters, digits or '_', but was " + code);
        }
        if (name == null || name.isBlank()) {
            throw new BusinessRuleException("A competency needs a name");
        }
        this.code = cleanCode;
        this.name = Names.clean(name);
        this.description = description == null || description.isBlank() ? null : description.trim();
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }
}
