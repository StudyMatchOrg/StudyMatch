package pt.upt.studymatch.controller;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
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
import pt.upt.studymatch.dto.AssessmentEventRequest;
import pt.upt.studymatch.dto.AssessmentEventResponse;
import pt.upt.studymatch.dto.CalendarFilter;
import pt.upt.studymatch.dto.SchedulableCourseUnitResponse;
import pt.upt.studymatch.service.AssessmentEventService;

/** The assessment calendar. Who may see and change what is checked by AssessmentEventService. */
@RestController
@RequestMapping("/api/assessment-events")
public class AssessmentEventController {

    private final AssessmentEventService eventService;

    public AssessmentEventController(AssessmentEventService eventService) {
        this.eventService = eventService;
    }

    /** The assessments between two dates (both included), e.g. the weeks shown by the month view. */
    @GetMapping
    public List<AssessmentEventResponse> findBetween(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long courseUnitId,
            @RequestParam(required = false) Long degreeId,
            @RequestParam(required = false) String q) {
        return eventService.findBetween(from, to, new CalendarFilter(courseUnitId, degreeId, q));
    }

    @GetMapping("/upcoming")
    public List<AssessmentEventResponse> upcoming(
            @RequestParam(defaultValue = "5") int limit,
            @RequestParam(required = false) Long courseUnitId,
            @RequestParam(required = false) Long degreeId,
            @RequestParam(required = false) String q) {
        return eventService.upcoming(limit, new CalendarFilter(courseUnitId, degreeId, q));
    }

    @GetMapping("/history")
    public List<AssessmentEventResponse> history(
            @RequestParam(defaultValue = "50") int limit,
            @RequestParam(required = false) Long courseUnitId,
            @RequestParam(required = false) Long degreeId,
            @RequestParam(required = false) String q) {
        return eventService.history(limit, new CalendarFilter(courseUnitId, degreeId, q));
    }

    /** The course units the logged-in account can schedule assessments for. */
    @GetMapping("/course-units")
    public List<SchedulableCourseUnitResponse> schedulableCourseUnits() {
        return eventService.schedulableCourseUnits();
    }

    @GetMapping("/{id}")
    public AssessmentEventResponse findById(@PathVariable Long id) {
        return eventService.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AssessmentEventResponse create(@Valid @RequestBody AssessmentEventRequest request) {
        return eventService.create(request);
    }

    // Used both by the form and when an assessment is dragged to another day or time
    @PutMapping("/{id}")
    public AssessmentEventResponse update(@PathVariable Long id, @Valid @RequestBody AssessmentEventRequest request) {
        return eventService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        eventService.delete(id);
    }
}
