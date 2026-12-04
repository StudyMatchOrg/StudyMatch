package pt.upt.studymatch.repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pt.upt.studymatch.domain.CourseUnit;

public interface CourseUnitRepository extends JpaRepository<CourseUnit, Long> {

    Optional<CourseUnit> findByCode(String code);

    boolean existsByCode(String code);

    boolean existsByCodeAndIdNot(String code, Long id);

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    @Query("select cu from CourseUnit cu order by cu.curricularYear, cu.semester, cu.code")
    List<CourseUnit> findAllInCurricularOrder();

    @Query("""
            select cu from CourseUnit cu join cu.degrees d
            where d.id = :degreeId
            order by cu.curricularYear, cu.semester, cu.code
            """)
    List<CourseUnit> findByDegreeInCurricularOrder(@Param("degreeId") Long degreeId);

    /** The course units an account teaches, in charge of them or not. */
    @Query("""
            select cu.id from CourseUnit cu left join cu.teachers t
            where cu.coordinator.id = :accountId or t.id = :accountId
            """)
    Set<Long> findIdsTaughtBy(@Param("accountId") Long accountId);

    @Query("select cu.code from CourseUnit cu where cu.coordinator.id = :accountId order by cu.code")
    List<String> findCodesCoordinatedBy(@Param("accountId") Long accountId);

    @Query("select cu.code from CourseUnit cu join cu.teachers t where t.id = :accountId order by cu.code")
    List<String> findCodesTaughtBy(@Param("accountId") Long accountId);
}
