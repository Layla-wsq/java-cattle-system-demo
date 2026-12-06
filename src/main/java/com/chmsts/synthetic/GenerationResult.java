package com.chmsts.synthetic;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/** 一次合成数据生成的结果摘要 */
@Getter
@Setter
public class GenerationResult {

    private long seed;
    private int requestedCattleCount;
    private LocalDateTime referenceTime;
    private long elapsedMillis;

    /** 各表生成行数 */
    private Map<String, Long> counts = new LinkedHashMap<>();

    /** 状态分布 */
    private Map<String, Long> statusCounts = new LinkedHashMap<>();

    /** 场景覆盖情况 */
    private Map<String, Long> scenarios = new LinkedHashMap<>();

    public void put(String table, long count) {
        counts.put(table, count);
    }

    public void scenario(String name, long count) {
        scenarios.put(name, count);
    }
}
