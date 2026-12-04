package pt.upt.studymatch.controller;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pt.upt.studymatch.dto.CourseUnitResponse;
import pt.upt.studymatch.dto.CourseUnitStaffRequest;
import pt.upt.studymatch.service.CourseUnitStaffService;

// Admin only (see SecurityConfig). The teachers are also shown in GET /api/course-units.
@RestController
@RequestMapping("/api/course-units")
public class CourseUnitStaffController {

    private final CourseUnitStaffService staffService;

    public CourseUnitStaffController(CourseUnitStaffService staffService) {
        this.staffService = staffService;
    }

    @PutMapping("/{id}/staff")
    public CourseUnitResponse assign(@PathVariable Long id, @Valid @RequestBody CourseUnitStaffRequest request) {
        return staffService.assign(id, request);
    }
}
