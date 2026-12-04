package pt.upt.studymatch.controller;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pt.upt.studymatch.dto.CourseUnitFilter;
import pt.upt.studymatch.dto.CourseUnitRequest;
import pt.upt.studymatch.dto.CourseUnitResponse;
import pt.upt.studymatch.dto.DegreeRequest;
import pt.upt.studymatch.dto.DegreeResponse;
import pt.upt.studymatch.service.AcademicStructureService;

@RestController
@RequestMapping("/api")
public class AcademicStructureController {

    private final AcademicStructureService academicStructureService;

    public AcademicStructureController(AcademicStructureService academicStructureService) {
        this.academicStructureService = academicStructureService;
    }

    @GetMapping("/degrees")
    public List<DegreeResponse> findDegrees() {
        return academicStructureService.findDegrees();
    }

    /** All course units, or those matching every filter given (code and name match a part). */
    @GetMapping("/course-units")
    public List<CourseUnitResponse> findCourseUnits(
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) Long degreeId,
            @RequestParam(required = false) Double ects,
            @RequestParam(required = false) Integer curricularYear,
            @RequestParam(required = false) Integer semester) {
        return academicStructureService.findCourseUnits(
                new CourseUnitFilter(code, name, degreeId, ects, curricularYear, semester));
    }

    // Admin only (see SecurityConfig)
    @PostMapping("/degrees")
    @ResponseStatus(HttpStatus.CREATED)
    public DegreeResponse createDegree(@Valid @RequestBody DegreeRequest request) {
        return academicStructureService.createDegree(request);
    }

    // Admin only (see SecurityConfig)
    @PutMapping("/degrees/{id}")
    public DegreeResponse updateDegree(@PathVariable Long id, @Valid @RequestBody DegreeRequest request) {
        return academicStructureService.updateDegree(id, request);
    }

    // Admin only (see SecurityConfig). Refused (409) while students or course units use the degree.
    @DeleteMapping("/degrees/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDegree(@PathVariable Long id) {
        academicStructureService.deleteDegree(id);
    }

    // Admin only (see SecurityConfig)
    @PostMapping("/course-units")
    @ResponseStatus(HttpStatus.CREATED)
    public CourseUnitResponse createCourseUnit(@Valid @RequestBody CourseUnitRequest request) {
        return academicStructureService.createCourseUnit(request);
    }

    // Admin only (see SecurityConfig)
    @PutMapping("/course-units/{id}")
    public CourseUnitResponse updateCourseUnit(@PathVariable Long id, @Valid @RequestBody CourseUnitRequest request) {
        return academicStructureService.updateCourseUnit(id, request);
    }

    // Admin only (see SecurityConfig). Refused (409) while records, weights or projects use it.
    @DeleteMapping("/course-units/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCourseUnit(@PathVariable Long id) {
        academicStructureService.deleteCourseUnit(id);
    }
}
