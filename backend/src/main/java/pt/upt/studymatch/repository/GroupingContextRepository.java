package pt.upt.studymatch.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pt.upt.studymatch.domain.GroupingContext;
import pt.upt.studymatch.domain.Student;

public interface GroupingContextRepository extends JpaRepository<GroupingContext, Long> {

    List<GroupingContext> findAllByOrderByCreatedAtDesc();

    List<GroupingContext> findByOwnerIdOrderByCreatedAtDesc(Long ownerId);

    Optional<GroupingContext> findFirstByName(String name);

    List<GroupingContext> findByStudentsId(Long studentId);

    /**
     * Students enrolled in a course unit in an academic year (with a record of it in that year, whether
     * they already have a final grade or not): the only students who can take part in its projects.
     */
    @Query("""
            select s from Student s
            where exists (
                select r from AcademicRecord r
                where r.student = s and r.courseUnit.id = :courseUnitId and r.academicYear = :academicYear)
            order by s.name
            """)
    List<Student> findEnrolledStudents(@Param("courseUnitId") Long courseUnitId,
            @Param("academicYear") String academicYear);
}
