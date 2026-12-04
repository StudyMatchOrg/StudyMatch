package pt.upt.studymatch.service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.upt.studymatch.domain.CourseUnit;
import pt.upt.studymatch.domain.Degree;
import pt.upt.studymatch.domain.Names;
import pt.upt.studymatch.dto.CourseUnitFilter;
import pt.upt.studymatch.dto.CourseUnitRequest;
import pt.upt.studymatch.dto.CourseUnitResponse;
import pt.upt.studymatch.dto.DegreeRequest;
import pt.upt.studymatch.dto.DegreeResponse;
import pt.upt.studymatch.exception.ConflictException;
import pt.upt.studymatch.exception.NotFoundException;
import pt.upt.studymatch.repository.CourseUnitRepository;
import pt.upt.studymatch.repository.DegreeRepository;

/**
 * Degrees and course units (UC3 to UC6): read by everyone, created, changed and deleted by admins.
 * Codes and names are unique, each on its own, ignoring case and extra spaces. Something still in
 * use (students, academic records, weights, projects...) is never deleted: the deletion is refused
 * with what still uses it.
 */
@Service
public class AcademicStructureService {

    private static final double ECTS_TOLERANCE = 0.001;

    private final DegreeRepository degreeRepository;
    private final CourseUnitRepository courseUnitRepository;
    private final UsageChecks usageChecks;

    public AcademicStructureService(DegreeRepository degreeRepository, CourseUnitRepository courseUnitRepository,
            UsageChecks usageChecks) {
        this.degreeRepository = degreeRepository;
        this.courseUnitRepository = courseUnitRepository;
        this.usageChecks = usageChecks;
    }

    @Transactional(readOnly = true)
    public List<DegreeResponse> findDegrees() {
        return degreeRepository.findAllByOrderByCodeAsc().stream().map(DegreeResponse::from).toList();
    }

    @Transactional
    public DegreeResponse createDegree(DegreeRequest request) {
        String code = Names.code(request.code());
        String name = Names.clean(request.name());
        if (degreeRepository.existsByCode(code)) {
            throw new ConflictException("Degree code " + code + " already exists");
        }
        if (degreeRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("A degree named " + name + " already exists");
        }
        return DegreeResponse.from(degreeRepository.saveAndFlush(new Degree(code, name)));
    }

    @Transactional
    public DegreeResponse updateDegree(Long id, DegreeRequest request) {
        Degree degree = requireDegree(id);
        String code = Names.code(request.code());
        String name = Names.clean(request.name());
        if (degreeRepository.existsByCodeAndIdNot(code, id)) {
            throw new ConflictException("Degree code " + code + " already exists");
        }
        if (degreeRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new ConflictException("A degree named " + name + " already exists");
        }
        degree.change(code, name);
        degreeRepository.flush();
        return DegreeResponse.from(degree);
    }

    @Transactional
    public void deleteDegree(Long id) {
        Degree degree = requireDegree(id);
        usageChecks.requireDegreeUnused(id, "Degree " + degree.getCode());
        degreeRepository.delete(degree);
    }

    @Transactional
    public CourseUnitResponse createCourseUnit(CourseUnitRequest request) {
        String code = Names.code(request.code());
        String name = Names.clean(request.name());
        if (courseUnitRepository.existsByCode(code)) {
            throw new ConflictException("Course unit code " + code + " already exists");
        }
        if (courseUnitRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("A course unit named " + name + " already exists");
        }
        CourseUnit unit = new CourseUnit(code, name, request.ects(), request.curricularYear(), request.semester(),
                degrees(request.degreeIds()));
        return CourseUnitResponse.from(courseUnitRepository.saveAndFlush(unit));
    }

    /**
     * Changes a course unit. A degree can only be taken out of it while nothing needs it there
     * (e.g. academic records of that degree's students). Records keep their own semester.
     */
    @Transactional
    public CourseUnitResponse updateCourseUnit(Long id, CourseUnitRequest request) {
        CourseUnit unit = requireCourseUnit(id);
        String code = Names.code(request.code());
        String name = Names.clean(request.name());
        if (courseUnitRepository.existsByCodeAndIdNot(code, id)) {
            throw new ConflictException("Course unit code " + code + " already exists");
        }
        if (courseUnitRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new ConflictException("A course unit named " + name + " already exists");
        }
        Set<Degree> degrees = degrees(request.degreeIds());
        for (Degree removed : unit.getDegrees()) {
            if (degrees.stream().noneMatch(d -> d.getId().equals(removed.getId()))) {
                usageChecks.requireCourseUnitDegreeUnused(id, removed.getId(), unit.getCode(), removed.getCode());
            }
        }
        unit.change(code, name, request.ects(), request.curricularYear(), request.semester(), degrees);
        courseUnitRepository.flush();
        return CourseUnitResponse.from(unit);
    }

    @Transactional
    public void deleteCourseUnit(Long id) {
        CourseUnit unit = requireCourseUnit(id);
        usageChecks.requireCourseUnitUnused(id, "Course unit " + unit.getCode());
        courseUnitRepository.delete(unit);
    }

    /** The course units that match all the given filters, in curricular order. */
    @Transactional(readOnly = true)
    public List<CourseUnitResponse> findCourseUnits(CourseUnitFilter filter) {
        if (filter.degreeId() != null && !degreeRepository.existsById(filter.degreeId())) {
            throw new NotFoundException("Degree " + filter.degreeId() + " does not exist");
        }
        Predicate<CourseUnit> matches = textMatch(filter.code(), CourseUnit::getCode)
                .and(textMatch(filter.name(), CourseUnit::getName))
                .and(unit -> filter.degreeId() == null
                        || unit.getDegrees().stream().anyMatch(d -> d.getId().equals(filter.degreeId())))
                .and(unit -> filter.ects() == null || Math.abs(unit.getEcts() - filter.ects()) < ECTS_TOLERANCE)
                .and(unit -> filter.curricularYear() == null || unit.getCurricularYear() == filter.curricularYear())
                .and(unit -> filter.semester() == null || unit.getSemester() == filter.semester());
        return courseUnitRepository.findAllInCurricularOrder().stream()
                .filter(matches)
                .map(CourseUnitResponse::from)
                .toList();
    }

    private static Predicate<CourseUnit> textMatch(String search, Function<CourseUnit, String> field) {
        String wanted = Names.searchKey(search);
        return unit -> wanted.isEmpty() || Names.searchKey(field.apply(unit)).contains(wanted);
    }

    private Set<Degree> degrees(List<Long> degreeIds) {
        Set<Degree> degrees = new HashSet<>();
        for (Long degreeId : degreeIds) {
            degrees.add(requireDegree(degreeId));
        }
        return degrees;
    }

    private Degree requireDegree(Long id) {
        return degreeRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Degree " + id + " does not exist"));
    }

    private CourseUnit requireCourseUnit(Long id) {
        return courseUnitRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Course unit " + id + " does not exist"));
    }
}
