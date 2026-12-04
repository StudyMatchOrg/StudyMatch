package pt.upt.studymatch.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import pt.upt.studymatch.exception.BusinessRuleException;

// Course unit linked to degrees, using ECTS credits to weight student grades
@Entity
public class CourseUnit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String code;

    @Column(nullable = false, unique = true, length = 150)
    private String name;

    @Column(nullable = false)
    private double ects;

    @Column(nullable = false)
    private int curricularYear;

    @Column(nullable = false)
    private int semester;

    @ManyToMany
    @JoinTable(
            name = "course_unit_degree",
            joinColumns = @JoinColumn(name = "course_unit_id"),
            inverseJoinColumns = @JoinColumn(name = "degree_id"))
    private Set<Degree> degrees = new HashSet<>();

    // The teacher in charge (regente): manages the course unit's grades and competency weights.
    @ManyToOne
    @JoinColumn(name = "coordinator_id")
    private UserAccount coordinator;

    // The other teachers (docentes): they teach the course unit, but are not in charge of it.
    @ManyToMany
    @JoinTable(
            name = "course_unit_teacher",
            joinColumns = @JoinColumn(name = "course_unit_id"),
            inverseJoinColumns = @JoinColumn(name = "account_id"))
    private Set<UserAccount> teachers = new HashSet<>();

    protected CourseUnit() {}

    public CourseUnit(String code, String name, double ects, int curricularYear, int semester,
            Set<Degree> degrees) {
        change(code, name, ects, curricularYear, semester, degrees);
    }

    /**
     * Changes the course unit. Academic records keep the semester in which they were taken, so
     * moving a course unit to another semester does not rewrite the students' history.
     */
    public void change(String code, String name, double ects, int curricularYear, int semester,
            Set<Degree> degrees) {
        if (code == null || code.isBlank() || name == null || name.isBlank()) {
            throw new BusinessRuleException("A course unit needs a code and a name");
        }
        if (ects <= 0) {
            throw new BusinessRuleException("ECTS must be greater than 0");
        }
        if (curricularYear < 1) {
            throw new BusinessRuleException("Curricular year must be at least 1");
        }
        if (semester != 1 && semester != 2) {
            throw new BusinessRuleException("Semester must be 1 or 2");
        }
        if (degrees == null || degrees.isEmpty()) {
            throw new BusinessRuleException("A course unit must belong to at least one degree");
        }
        Set<Degree> newDegrees = new HashSet<>(degrees);
        this.code = Names.code(code);
        this.name = Names.clean(name);
        this.ects = ects;
        this.curricularYear = curricularYear;
        this.semester = semester;
        this.degrees.clear();
        this.degrees.addAll(newDegrees);
    }

    public boolean belongsTo(Degree degree) {
        return degrees.stream().anyMatch(d -> d.getCode().equals(degree.getCode()));
    }

    /**
     * Sets who teaches the course unit: the teacher in charge (may be {@code null}) and the other
     * teachers. Only teacher accounts can be assigned; the teacher in charge is not repeated
     * among the other teachers.
     */
    public void assignStaff(UserAccount newCoordinator, Set<UserAccount> newTeachers) {
        Set<UserAccount> others = new HashSet<>(newTeachers);
        if (newCoordinator != null) {
            requireTeacher(newCoordinator);
            others.removeIf(t -> t.getId().equals(newCoordinator.getId()));
        }
        others.forEach(CourseUnit::requireTeacher);
        this.coordinator = newCoordinator;
        this.teachers.clear();
        this.teachers.addAll(others);
    }

    private static void requireTeacher(UserAccount account) {
        if (account.getRole() != Role.TEACHER) {
            throw new BusinessRuleException("Only teacher accounts can teach a course unit, but "
                    + account.getUsername() + " is an administrator");
        }
    }

    /** True if the account is the teacher in charge (regente) of this course unit. */
    public boolean isCoordinatedBy(UserAccount account) {
        return coordinator != null && coordinator.getId().equals(account.getId());
    }

    /** True if the account teaches this course unit, in charge of it or not. */
    public boolean isTaughtBy(UserAccount account) {
        return isCoordinatedBy(account) || teachers.stream().anyMatch(t -> t.getId().equals(account.getId()));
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

    public double getEcts() {
        return ects;
    }

    public int getCurricularYear() {
        return curricularYear;
    }

    public int getSemester() {
        return semester;
    }

    public Set<Degree> getDegrees() {
        return Collections.unmodifiableSet(degrees);
    }

    public UserAccount getCoordinator() {
        return coordinator;
    }

    public Set<UserAccount> getTeachers() {
        return Collections.unmodifiableSet(teachers);
    }
}
