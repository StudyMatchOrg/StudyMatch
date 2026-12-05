package pt.upt.studymatch.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pt.upt.studymatch.domain.Competency;
import pt.upt.studymatch.domain.CourseUnit;
import pt.upt.studymatch.domain.CourseUnitCompetency;
import pt.upt.studymatch.domain.Names;
import pt.upt.studymatch.dto.CompetencyChange;
import pt.upt.studymatch.dto.CompetencyRequest;
import pt.upt.studymatch.dto.CompetencyResponse;
import pt.upt.studymatch.dto.CourseUnitCompetencyRequest;
import pt.upt.studymatch.dto.CourseUnitCompetencyResponse;
import pt.upt.studymatch.dto.WeightChange;
import pt.upt.studymatch.exception.ConflictException;
import pt.upt.studymatch.exception.NotFoundException;
import pt.upt.studymatch.repository.CompetencyRepository;
import pt.upt.studymatch.repository.CourseUnitCompetencyRepository;
import pt.upt.studymatch.repository.CourseUnitRepository;
import pt.upt.studymatch.security.CourseUnitAccess;

/**
 * Competencies and how much each course unit develops them (UC11). The catalogue of competencies
 * is the same for the whole application and only admins change it (see SecurityConfig); everyone
 * can read it. The weights of a course unit belong to that course unit, so they are changed by an
 * admin or by the course unit's teacher in charge.
 */
@Service
public class CompetencyService {

    private final CompetencyRepository competencyRepository;
    private final CourseUnitCompetencyRepository courseUnitCompetencyRepository;
    private final CourseUnitRepository courseUnitRepository;
    private final CourseUnitAccess access;
    private final UsageChecks usageChecks;

    public CompetencyService(CompetencyRepository competencyRepository,
            CourseUnitCompetencyRepository courseUnitCompetencyRepository, CourseUnitRepository courseUnitRepository,
            CourseUnitAccess access, UsageChecks usageChecks) {
        this.competencyRepository = competencyRepository;
        this.courseUnitCompetencyRepository = courseUnitCompetencyRepository;
        this.courseUnitRepository = courseUnitRepository;
        this.access = access;
        this.usageChecks = usageChecks;
    }

    @Transactional(readOnly = true)
    public List<CompetencyResponse> findCompetencies() {
        return competencyRepository.findAllByOrderByNameAsc().stream().map(CompetencyResponse::from).toList();
    }

    @Transactional
    public CompetencyResponse create(CompetencyRequest request) {
        String code = Names.code(request.code());
        String name = Names.clean(request.name());
        if (competencyRepository.existsByCode(code)) {
            throw new ConflictException("Competency code " + code + " already exists");
        }
        if (competencyRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("A competency named " + name + " already exists");
        }
        return CompetencyResponse.from(competencyRepository.saveAndFlush(
                new Competency(code, name, request.description())));
    }

    @Transactional
    public CompetencyResponse change(Long id, CompetencyChange change) {
        Competency competency = requireCompetency(id);
        String code = Names.code(change.code());
        String name = Names.clean(change.name());
        if (competencyRepository.existsByCodeAndIdNot(code, id)) {
            throw new ConflictException("Competency code " + code + " already exists");
        }
        if (competencyRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new ConflictException("A competency named " + name + " already exists");
        }
        competency.change(code, name, change.description());
        competencyRepository.flush();
        return CompetencyResponse.from(competency);
    }

    /** Refused (409) while course units, initial assessments or projects still use the competency. */
    @Transactional
    public void delete(Long id) {
        Competency competency = requireCompetency(id);
        usageChecks.requireCompetencyUnused(id, "Competency " + competency.getName());
        competencyRepository.delete(competency);
    }

    @Transactional
    public CourseUnitCompetencyResponse link(CourseUnitCompetencyRequest request) {
        CourseUnit unit = courseUnitRepository.findById(request.courseUnitId())
                .orElseThrow(() -> new NotFoundException("Course unit " + request.courseUnitId() + " does not exist"));
        access.requireCoordinator(unit);
        Competency competency = requireCompetency(request.competencyId());
        if (courseUnitCompetencyRepository.existsByCourseUnitIdAndCompetencyId(unit.getId(), competency.getId())) {
            throw new ConflictException(unit.getCode() + " is already linked to " + competency.getName());
        }
        return CourseUnitCompetencyResponse.from(courseUnitCompetencyRepository.save(
                new CourseUnitCompetency(unit, competency, request.weight())));
    }

    @Transactional
    public CourseUnitCompetencyResponse changeWeight(Long linkId, WeightChange change) {
        CourseUnitCompetency link = requireLink(linkId);
        access.requireCoordinator(link.getCourseUnit());
        link.changeWeight(change.weight());
        return CourseUnitCompetencyResponse.from(link);
    }

    @Transactional
    public void unlink(Long linkId) {
        CourseUnitCompetency link = requireLink(linkId);
        access.requireCoordinator(link.getCourseUnit());
        courseUnitCompetencyRepository.delete(link);
    }

    private Competency requireCompetency(Long id) {
        return competencyRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Competency " + id + " does not exist"));
    }

    private CourseUnitCompetency requireLink(Long id) {
        return courseUnitCompetencyRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Course unit weight " + id + " does not exist"));
    }

    /** All course-unit weights, or only those of one course unit. */
    @Transactional(readOnly = true)
    public List<CourseUnitCompetencyResponse> findWeights(Long courseUnitId) {
        if (courseUnitId == null) {
            return courseUnitCompetencyRepository.findAllInCurricularOrder().stream()
                    .map(CourseUnitCompetencyResponse::from)
                    .toList();
        }
        if (!courseUnitRepository.existsById(courseUnitId)) {
            throw new NotFoundException("Course unit " + courseUnitId + " does not exist");
        }
        return courseUnitCompetencyRepository.findByCourseUnit(courseUnitId).stream()
                .map(CourseUnitCompetencyResponse::from)
                .toList();
    }
}
