package com.chmsts.repository;

import com.chmsts.entity.Pen;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PenRepository extends JpaRepository<Pen, Long> {

    Optional<Pen> findByPenNo(String penNo);

    List<Pen> findAllByOrderByPenNoAsc();

    /** 各栏舍当前占用头数（只统计未屠宰黄牛） */
    @Query("""
            select p.id, count(c)
            from Pen p left join Cattle c on c.pen = p and c.status <> com.chmsts.enums.CattleStatus.SLAUGHTERED
            group by p.id
            """)
    List<Object[]> countOccupancyPerPen();

    @Query("""
            select count(c) from Cattle c
            where c.pen.id = :penId and c.status <> com.chmsts.enums.CattleStatus.SLAUGHTERED
            """)
    long countOccupancy(@Param("penId") Long penId);

    @Query("""
            select count(c) from Cattle c
            where c.pen.id = :penId and c.status <> com.chmsts.enums.CattleStatus.SLAUGHTERED
              and c.id <> :excludeCattleId
            """)
    long countOccupancyExcluding(@Param("penId") Long penId, @Param("excludeCattleId") Long excludeCattleId);
}
