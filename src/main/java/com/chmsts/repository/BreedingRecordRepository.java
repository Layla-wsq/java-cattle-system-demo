package com.chmsts.repository;

import com.chmsts.entity.BreedingRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BreedingRecordRepository extends JpaRepository<BreedingRecord, Long> {

    List<BreedingRecord> findAllByOrderByDecisionDateDescIdDesc();

    List<BreedingRecord> findByCattleIdOrderByDecisionDateDesc(Long cattleId);

    Optional<BreedingRecord> findFirstByCattleIdOrderByDecisionDateDescIdDesc(Long cattleId);

    boolean existsByCattleId(Long cattleId);

    long countByCattleId(Long cattleId);
}
