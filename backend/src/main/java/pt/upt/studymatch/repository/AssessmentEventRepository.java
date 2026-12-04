package pt.upt.studymatch.repository;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pt.upt.studymatch.domain.AssessmentEvent;

public interface AssessmentEventRepository extends JpaRepository<AssessmentEvent, Long> {

    @Query("""
            select e from AssessmentEvent e join fetch e.courseUnit join fetch e.degree left join fetch e.createdBy
            where e.date between :from and :to
            """)
    List<AssessmentEvent> findBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("""
            select e from AssessmentEvent e join fetch e.courseUnit join fetch e.degree left join fetch e.createdBy
            where e.date >= :from
            """)
    List<AssessmentEvent> findFrom(@Param("from") LocalDate from);

    @Query("""
            select e from AssessmentEvent e join fetch e.courseUnit join fetch e.degree left join fetch e.createdBy
            where e.date <= :to
            """)
    List<AssessmentEvent> findUntil(@Param("to") LocalDate to);

    /** The assessments that could overlap a new one: same degree, same day. */
    @Query("select e from AssessmentEvent e where e.degree.id = :degreeId and e.date = :date")
    List<AssessmentEvent> findByDegreeAndDate(@Param("degreeId") Long degreeId, @Param("date") LocalDate date);

    long countByCourseUnitId(Long courseUnitId);

    long countByDegreeId(Long degreeId);

    long countByCourseUnitIdAndDegreeId(Long courseUnitId, Long degreeId);
}
