package pt.upt.studymatch.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.text.Normalizer;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import pt.upt.studymatch.domain.AssessmentEvent;
import pt.upt.studymatch.domain.CourseUnit;
import pt.upt.studymatch.domain.Degree;
import pt.upt.studymatch.domain.UserAccount;
import pt.upt.studymatch.dto.AssessmentEventRequest;
import pt.upt.studymatch.dto.AssessmentEventResponse;
import pt.upt.studymatch.dto.CalendarFilter;
import pt.upt.studymatch.dto.SchedulableCourseUnitResponse;
import pt.upt.studymatch.exception.BusinessRuleException;
import pt.upt.studymatch.exception.ConflictException;
import pt.upt.studymatch.exception.NotFoundException;
import pt.upt.studymatch.repository.AssessmentEventRepository;
import pt.upt.studymatch.repository.CourseUnitRepository;
import pt.upt.studymatch.repository.DegreeRepository;
import pt.upt.studymatch.security.CourseUnitAccess;
import pt.upt.studymatch.security.CurrentUser;
import pt.upt.studymatch.security.TeachingScope;

/**
 * The assessment calendar (UC17). A teacher sees and manages the assessments of the course units
 * they teach; an admin, all of them. Assessments of the same degree cannot overlap, whoever
 * scheduled them and whatever their course unit.
 *
 * <p>Two requests at the same time could both find a free slot and then save overlapping
 * assessments. To prevent that, every change first locks the degree's row, so changes to the same
 * degree's calendar happen one after the other, and reads committed data, so the second change sees
 * what the first one saved.
 */
@Service
public class AssessmentEventService {

    static final int MAX_RANGE_DAYS = 400;
    static final int MAX_LIMIT = 200;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final AssessmentEventRepository eventRepository;
    private final CourseUnitRepository courseUnitRepository;
    private final DegreeRepository degreeRepository;
    private final CourseUnitAccess access;
    private final CurrentUser currentUser;
    private final EntityManager entityManager;
    private final Clock clock;

    public AssessmentEventService(AssessmentEventRepository eventRepository, CourseUnitRepository courseUnitRepository,
            DegreeRepository degreeRepository, CourseUnitAccess access, CurrentUser currentUser,
            EntityManager entityManager, Clock clock) {
        this.eventRepository = eventRepository;
        this.courseUnitRepository = courseUnitRepository;
        this.degreeRepository = degreeRepository;
        this.access = access;
        this.currentUser = currentUser;
        this.entityManager = entityManager;
        this.clock = clock;
    }

    /** The visible assessments between two dates (both included), in chronological order. */
    @Transactional(readOnly = true)
    public List<AssessmentEventResponse> findBetween(LocalDate from, LocalDate to, CalendarFilter filter) {
        if (to.isBefore(from)) {
            throw new BusinessRuleException("The end of the period must not be before its start");
        }
        if (ChronoUnit.DAYS.between(from, to) > MAX_RANGE_DAYS) {
            throw new BusinessRuleException("The period can have at most " + MAX_RANGE_DAYS + " days");
        }
        LocalDateTime now = now();
        return visible(eventRepository.findBetween(from, to).stream(), filter)
                .sorted(Comparator.comparing(AssessmentEvent::startsAt).thenComparing(AssessmentEvent::getTitle))
                .map(event -> response(event, now))
                .toList();
    }

    /** Assessments that have not ended yet (including those taking place now), soonest first. */
    @Transactional(readOnly = true)
    public List<AssessmentEventResponse> upcoming(int limit, CalendarFilter filter) {
        LocalDateTime now = now();
        return visible(eventRepository.findFrom(now.toLocalDate()).stream(), filter)
                .filter(event -> !event.hasEndedAt(now))
                .sorted(Comparator.comparing(AssessmentEvent::startsAt).thenComparing(AssessmentEvent::getTitle))
                .limit(checkLimit(limit))
                .map(event -> response(event, now))
                .toList();
    }

    /** Assessments that are over, most recent first. They are kept: the history is never deleted. */
    @Transactional(readOnly = true)
    public List<AssessmentEventResponse> history(int limit, CalendarFilter filter) {
        LocalDateTime now = now();
        return visible(eventRepository.findUntil(now.toLocalDate()).stream(), filter)
                .filter(event -> event.hasEndedAt(now))
                .sorted(Comparator.comparing(AssessmentEvent::endsAt).reversed().thenComparing(AssessmentEvent::getTitle))
                .limit(checkLimit(limit))
                .map(event -> response(event, now))
                .toList();
    }

    @Transactional(readOnly = true)
    public AssessmentEventResponse findById(Long id) {
        return response(requireVisible(id), now());
    }

    /** The course units the current account can schedule assessments for, with their degrees. */
    @Transactional(readOnly = true)
    public List<SchedulableCourseUnitResponse> schedulableCourseUnits() {
        TeachingScope scope = access.scopeOf(currentUser.require());
        return courseUnitRepository.findAllInCurricularOrder().stream()
                .filter(unit -> scope.includes(unit.getId()))
                .sorted(Comparator.comparing(CourseUnit::getCode))
                .map(SchedulableCourseUnitResponse::from)
                .toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AssessmentEventResponse create(AssessmentEventRequest request) {
        CourseUnit unit = requireCourseUnit(request.courseUnitId());
        UserAccount account = access.requireTeacherOf(unit);
        Degree degree = degreeFor(unit, request.degreeId());
        LocalDateTime now = now();
        AssessmentEvent event = new AssessmentEvent(unit, degree, request.title(), request.date(), request.startTime(),
                request.endTime(), request.description(), account, now);
        lock(degree);
        checkOverlaps(event, null, account);
        return response(eventRepository.save(event), now);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AssessmentEventResponse update(Long id, AssessmentEventRequest request) {
        AssessmentEvent event = requireVisible(id);
        access.requireTeacherOf(event.getCourseUnit());
        CourseUnit unit = requireCourseUnit(request.courseUnitId());
        UserAccount account = access.requireTeacherOf(unit);
        Degree degree = degreeFor(unit, request.degreeId());
        LocalDateTime now = now();
        // The new values are checked on a copy first, so a refused change leaves the assessment as it was.
        AssessmentEvent changed = new AssessmentEvent(unit, degree, request.title(), request.date(),
                request.startTime(), request.endTime(), request.description(), event.getCreatedBy(), now);
        lock(event.getDegree(), degree);
        checkOverlaps(changed, event.getId(), account);
        event.change(unit, degree, request.title(), request.date(), request.startTime(), request.endTime(),
                request.description(), now);
        return response(event, now);
    }

    @Transactional
    public void delete(Long id) {
        AssessmentEvent event = requireVisible(id);
        access.requireTeacherOf(event.getCourseUnit());
        eventRepository.delete(event);
    }

    // Refuses the assessment if it overlaps another one of the same degree (ignoring the one being
    // changed). If the user cannot see that other assessment, only says that the time is taken,
    // without showing its details.
    private void checkOverlaps(AssessmentEvent event, Long changedId, UserAccount account) {
        for (AssessmentEvent other : eventRepository.findByDegreeAndDate(event.getDegree().getId(), event.getDate())) {
            if (!Objects.equals(other.getId(), changedId) && event.overlaps(other)) {
                if (access.teaches(account, other.getCourseUnit())) {
                    throw new ConflictException("It overlaps " + describe(other)
                            + ". Assessments of the same degree cannot overlap");
                }
                throw new ConflictException("This time is not available: another " + event.getDegree().getCode()
                        + " assessment is already scheduled then");
            }
        }
    }

    private static String describe(AssessmentEvent event) {
        String when = event.getDate().format(DAY) + (event.isAllDay() ? " (all day)"
                : " from " + event.getStartTime() + " to " + event.getEndTime());
        return "\"" + event.getTitle() + "\" (" + event.getCourseUnit().getCode() + ", "
                + event.getDegree().getCode() + ") on " + when;
    }

    // Locks the degrees in a fixed order, so two changes never wait for each other forever.
    private void lock(Degree... degrees) {
        Stream.of(degrees).map(Degree::getId).distinct().sorted()
                .forEach(id -> entityManager.find(Degree.class, id, LockModeType.PESSIMISTIC_WRITE));
    }

    // The degree chosen for the assessment, which must be one of the course unit's. It can be left
    // out when the course unit belongs to a single degree.
    private Degree degreeFor(CourseUnit unit, Long degreeId) {
        if (degreeId == null) {
            if (unit.getDegrees().size() != 1) {
                throw new BusinessRuleException(unit.getCode() + " is part of several degrees: choose the degree of the assessment");
            }
            return unit.getDegrees().iterator().next();
        }
        Degree degree = degreeRepository.findById(degreeId)
                .orElseThrow(() -> new NotFoundException("Degree " + degreeId + " does not exist"));
        if (!unit.belongsTo(degree)) {
            throw new BusinessRuleException(degree.getCode() + " is not one of the degrees of " + unit.getCode());
        }
        return degree;
    }

    private Stream<AssessmentEvent> visible(Stream<AssessmentEvent> events, CalendarFilter filter) {
        TeachingScope scope = access.scopeOf(currentUser.require());
        String search = searchKey(filter.search());
        Predicate<AssessmentEvent> matches = event -> scope.includes(event.getCourseUnit().getId())
                && (filter.courseUnitId() == null || filter.courseUnitId().equals(event.getCourseUnit().getId()))
                && (filter.degreeId() == null || filter.degreeId().equals(event.getDegree().getId()))
                && (search.isEmpty() || searchKey(event.getTitle() + " " + event.getCourseUnit().getCode() + " "
                        + event.getCourseUnit().getName()).contains(search));
        return events.filter(matches);
    }

    private AssessmentEvent requireVisible(Long id) {
        AssessmentEvent event = eventRepository.findById(id).orElse(null);
        if (event == null || !access.scopeOf(currentUser.require()).includes(event.getCourseUnit().getId())) {
            throw new NotFoundException("Assessment " + id + " does not exist");
        }
        return event;
    }

    private CourseUnit requireCourseUnit(Long id) {
        return courseUnitRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Course unit " + id + " does not exist"));
    }

    private AssessmentEventResponse response(AssessmentEvent event, LocalDateTime now) {
        return AssessmentEventResponse.from(event, now, true);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    }

    private static int checkLimit(int limit) {
        if (limit < 1 || limit > MAX_LIMIT) {
            throw new BusinessRuleException("The limit must be between 1 and " + MAX_LIMIT);
        }
        return limit;
    }

    private static String searchKey(String text) {
        if (text == null) {
            return "";
        }
        String decomposed = Normalizer.normalize(text.strip(), Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }
}
