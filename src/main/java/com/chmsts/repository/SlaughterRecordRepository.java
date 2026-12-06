package com.chmsts.repository;

import com.chmsts.entity.SlaughterRecord;
import com.chmsts.enums.SlaughterStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface SlaughterRecordRepository extends JpaRepository<SlaughterRecord, Long> {

    Optional<SlaughterRecord> findByRecordNo(String recordNo);

    List<SlaughterRecord> findAllByOrderByPlanTimeDescIdDesc();

    List<SlaughterRecord> findByStatusOrderByPlanTimeAsc(SlaughterStatus status);

    List<SlaughterRecord> findByCattleIdOrderByPlanTimeDesc(Long cattleId);

    boolean existsByCattleIdAndStatus(Long cattleId, SlaughterStatus status);

    long countByStatus(SlaughterStatus status);

    Optional<SlaughterRecord> findFirstByCattleIdAndStatusOrderByPlanTimeDesc(Long cattleId, SlaughterStatus status);

    /** 屠宰时间落在区间内的记录（趋势统计） */
    @Query("""
            select s from SlaughterRecord s
            where s.status = com.chmsts.enums.SlaughterStatus.COMPLETED
              and s.slaughterTime >= :from and s.slaughterTime < :to
            """)
    List<SlaughterRecord> findCompletedBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("""
            select count(s) from SlaughterRecord s
            where s.status = com.chmsts.enums.SlaughterStatus.COMPLETED
              and s.slaughterTime >= :from and s.slaughterTime < :to
            """)
    long countCompletedBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("""
            select s.slaughterTime from SlaughterRecord s
            where s.status = com.chmsts.enums.SlaughterStatus.COMPLETED
            """)
    List<LocalDateTime> findAllCompletedTimes();
}
