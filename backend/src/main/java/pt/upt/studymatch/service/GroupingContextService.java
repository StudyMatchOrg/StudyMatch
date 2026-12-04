package pt.upt.studymatch.service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.upt.studymatch.domain.Competency;
import pt.upt.studymatch.domain.CourseUnit;
import pt.upt.studymatch.domain.GroupingContext;
import pt.upt.studymatch.domain.Student;
import pt.upt.studymatch.domain.UserAccount;
import pt.upt.studymatch.dto.GroupingContextRequest;
import pt.upt.studymatch.dto.GroupingContextResponse;
import pt.upt.studymatch.dto.GroupingContextSummaryResponse;
import pt.upt.studymatch.dto.StudentResponse;
import pt.upt.studymatch.exception.BusinessRuleException;
import pt.upt.studymatch.exception.ConflictException;
import pt.upt.studymatch.exception.ForbiddenException;
import pt.upt.studymatch.exception.NotFoundException;
import pt.upt.studymatch.repository.CompetencyRepository;
import pt.upt.studymatch.repository.CourseUnitRepository;
import pt.upt.studymatch.repository.GroupSetRepository;
import pt.upt.studymatch.repository.GroupingContextRepository;
import pt.upt.studymatch.security.CourseUnitAccess;
import pt.upt.studymatch.security.CurrentUser;

/**
 * Projects (grouping contexts, UC14): where groups are formed, with which students, group size and
 * competencies. A teacher only sees, changes and deletes their own projects; an admin can do it
 * for all of them.
 *
 * <p>A project belongs to a course unit in an academic year. A teacher can only make projects for the
 * course units they teach (in charge or not), and only students enrolled in that course unit in that
 * year can take part; both are checked here, against the database.
 */
@Service
public class GroupingContextService {

    private final GroupingContextRepository contextRepository;
    private final CourseUnitRepository courseUnitRepository;
    private final CompetencyRepository competencyRepository;
    private final GroupSetRepository groupSetRepository;
    private final StudentService studentService;
    private final CurrentUser currentUser;
    private final CourseUnitAccess access;

    public GroupingContextService(GroupingContextRepository contextRepository,
            CourseUnitRepository courseUnitRepository, CompetencyRepository competencyRepository,
            GroupSetRepository groupSetRepository, StudentService studentService, CurrentUser currentUser,
            CourseUnitAccess access) {
        this.contextRepository = contextRepository;
        this.courseUnitRepository = courseUnitRepository;
        this.competencyRepository = competencyRepository;
        this.groupSetRepository = groupSetRepository;
        this.studentService = studentService;
        this.currentUser = currentUser;
        this.access = access;
    }

    @Transactional(readOnly = true)
    public List<GroupingContextSummaryResponse> findAll() {
        UserAccount account = currentUser.require();
        List<GroupingContext> contexts = account.isAdmin()
                ? contextRepository.findAllByOrderByCreatedAtDesc()
                : contextRepository.findByOwnerIdOrderByCreatedAtDesc(account.getId());
        return contexts.stream().map(GroupingContextSummaryResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public GroupingContextResponse findById(Long id) {
        return GroupingContextResponse.from(requireVisible(id));
    }

    /**
     * Returns the project if the current user may see it. A project of another teacher is
     * reported as not existing, so its existence is not revealed.
     */
    @Transactional(readOnly = true)
    public GroupingContext requireVisible(Long id) {
        GroupingContext context = contextRepository.findById(id).orElse(null);
        if (context == null || !context.isVisibleTo(currentUser.require())) {
            throw new NotFoundException("Project " + id + " does not exist");
        }
        return context;
    }

    @Transactional
    public GroupingContextResponse create(GroupingContextRequest request) {
        UserAccount account = currentUser.require();
        GroupingContext context = new GroupingContext(request.name(), request.description(),
                courseUnitTaughtBy(account, request.courseUnitId()), request.academicYear(), request.groupSize(),
                account, LocalDateTime.now());
        fill(context, request);
        return GroupingContextResponse.from(contextRepository.save(context));
    }

    @Transactional
    public GroupingContextResponse update(Long id, GroupingContextRequest request) {
        GroupingContext context = requireVisible(id);
        context.change(request.name(), request.description(),
                courseUnitTaughtBy(currentUser.require(), request.courseUnitId()), request.academicYear(),
                request.groupSize());
        fill(context, request);
        return GroupingContextResponse.from(context);
    }

    /**
     * Deletes a project of the current teacher (or any project, for an admin). A project whose
     * groups were already generated is kept, so that its saved groups stay consultable (brief
     * section 3.1); it can only be deleted while it has no saved generations.
     */
    @Transactional
    public void delete(Long id) {
        GroupingContext context = requireVisible(id);
        long generations = groupSetRepository.countByContextId(id);
        if (generations > 0) {
            throw new ConflictException("Project " + context.getName() + " has " + generations
                    + (generations == 1 ? " saved group generation" : " saved group generations")
                    + " and cannot be deleted, so that its groups stay consultable");
        }
        contextRepository.delete(context);
    }

    /**
     * The students who can take part in a project of a course unit in an academic year: those enrolled
     * in it that year. Only for the course unit's teachers (or an admin).
     */
    @Transactional(readOnly = true)
    public List<StudentResponse> candidates(Long courseUnitId, String academicYear) {
        courseUnitTaughtBy(currentUser.require(), courseUnitId);
        return contextRepository.findEnrolledStudents(courseUnitId, academicYear).stream()
                .map(StudentResponse::from)
                .toList();
    }

    private void fill(GroupingContext context, GroupingContextRequest request) {
        List<Student> students = request.studentIds().stream().map(studentService::requireStudent).toList();
        context.replaceStudents(students);
        requireEnrolled(students, context.getCourseUnit(), context.getAcademicYear());
        Map<Competency, Double> importance = new LinkedHashMap<>();
        for (GroupingContextRequest.CompetencyImportance item : request.competencies()) {
            Competency competency = competencyRepository.findById(item.competencyId())
                    .orElseThrow(() -> new NotFoundException("Competency " + item.competencyId() + " does not exist"));
            if (importance.put(competency, item.importance()) != null) {
                throw new BusinessRuleException("Competency " + competency.getName() + " is listed twice");
            }
        }
        context.replaceCompetencies(importance);
    }

    // Every student of the project must be enrolled in its course unit in its academic year.
    private void requireEnrolled(List<Student> students, CourseUnit unit, String academicYear) {
        Set<Long> enrolled = contextRepository.findEnrolledStudents(unit.getId(), academicYear).stream()
                .map(Student::getId)
                .collect(Collectors.toSet());
        String notEnrolled = students.stream()
                .filter(student -> !enrolled.contains(student.getId()))
                .map(student -> student.getName() + " (" + student.getStudentNumber() + ")")
                .collect(Collectors.joining(", "));
        if (!notEnrolled.isEmpty()) {
            throw new BusinessRuleException("Only students enrolled in " + unit.getCode() + " in " + academicYear
                    + " can take part in this project, and these are not: " + notEnrolled);
        }
    }

    // The project's course unit, which the account must teach (an admin may choose any).
    private CourseUnit courseUnitTaughtBy(UserAccount account, Long id) {
        CourseUnit unit = courseUnitRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Course unit " + id + " does not exist"));
        if (!access.teaches(account, unit)) {
            throw new ForbiddenException("You do not teach " + unit.getCode()
                    + ": projects can only be made for the course units you teach");
        }
        return unit;
    }
}
