package com.chmsts.repository;

import com.chmsts.entity.CattleStatusLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CattleStatusLogRepository extends JpaRepository<CattleStatusLog, Long> {

    List<CattleStatusLog> findByCattleIdOrderByChangeTimeAscIdAsc(Long cattleId);

    long countByCattleId(Long cattleId);
}
