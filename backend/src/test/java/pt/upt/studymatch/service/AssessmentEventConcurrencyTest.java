package pt.upt.studymatch.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import pt.upt.studymatch.domain.CourseUnit;
import pt.upt.studymatch.domain.Degree;
import pt.upt.studymatch.domain.Role;
import pt.upt.studymatch.domain.UserAccount;
import pt.upt.studymatch.dto.AssessmentEventRequest;
import pt.upt.studymatch.exception.ConflictException;
import pt.upt.studymatch.repository.AssessmentEventRepository;
import pt.upt.studymatch.repository.CourseUnitRepository;
import pt.upt.studymatch.repository.DegreeRepository;
import pt.upt.studymatch.repository.UserAccountRepository;

/**
 * Two teachers book overlapping assessments for the same degree at the same moment. Exactly one
 * of them must be saved: the other one waits for the degree's lock, then sees the first one and is
 * refused. Not transactional, so each request really runs in its own transaction.
 */
@SpringBootTest
class AssessmentEventConcurrencyTest {

    private static final int REQUESTS = 4;

    @Autowired
    private AssessmentEventService eventService;

    @Autowired
    private AssessmentEventRepository eventRepository;

    @Autowired
    private CourseUnitRepository courseUnitRepository;

    @Autowired
    private DegreeRepository degreeRepository;

    @Autowired
    private UserAccountRepository accountRepository;

    private UserAccount marta;
    private Degree degree;
    private CourseUnit aed;

    @BeforeEach
    void createData() {
        marta = accountRepository.save(new UserAccount("race-marta", "Prof. Marta", "not-used", Role.TEACHER));
        degree = degreeRepository.save(new Degree("RACE", "Race Degree"));
        CourseUnit unit = new CourseUnit("RACE1", "Race Unit", 6, 1, 1, Set.of(degree));
        unit.assignStaff(marta, Set.of());
        aed = courseUnitRepository.save(unit);
    }

    @AfterEach
    void removeData() {
        eventRepository.deleteAll();
        courseUnitRepository.delete(aed);
        degreeRepository.delete(degree);
        accountRepository.delete(marta);
    }

    @Test
    void onlyOneOfSeveralSimultaneousOverlappingAssessmentsIsSaved() throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(REQUESTS);
        List<Future<Boolean>> results = new ArrayList<>();
        for (int i = 0; i < REQUESTS; i++) {
            LocalTime begin = LocalTime.of(10, 0).plusMinutes(10L * i);
            results.add(pool.submit(bookAt(begin, start)));
        }
        start.countDown();

        int saved = 0;
        for (Future<Boolean> result : results) {
            if (result.get(30, TimeUnit.SECONDS)) {
                saved++;
            }
        }
        pool.shutdown();

        assertThat(saved).isEqualTo(1);
        assertThat(eventRepository.count()).isEqualTo(1);
    }

    // Each request starts 10 minutes after the previous one and lasts an hour, so they all overlap.
    private Callable<Boolean> bookAt(LocalTime begin, CountDownLatch start) {
        return () -> {
            SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                    "race-marta", null, List.of(new SimpleGrantedAuthority("ROLE_TEACHER"))));
            try {
                start.await();
                eventService.create(new AssessmentEventRequest(aed.getId(), null, "Teste " + begin,
                        LocalDate.of(2030, 1, 15), begin, begin.plusHours(1), null));
                return true;
            } catch (ConflictException | PessimisticLockingFailureException ex) {
                // Refused because it overlaps the saved one (or, on a very slow machine, because it
                // waited too long for the lock): either way it was not saved.
                return false;
            } finally {
                SecurityContextHolder.clearContext();
            }
        };
    }
}
