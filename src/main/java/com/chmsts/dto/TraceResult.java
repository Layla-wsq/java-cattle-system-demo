package com.chmsts.dto;

import com.chmsts.entity.BreedingRecord;
import com.chmsts.entity.Cattle;
import com.chmsts.entity.CattleStatusLog;
import com.chmsts.entity.DeliveryRecord;
import com.chmsts.entity.HealthRecord;
import com.chmsts.entity.HoldingRecord;
import com.chmsts.entity.MeatBatch;
import com.chmsts.entity.SlaughterRecord;
import com.chmsts.entity.WeightRecord;
import com.chmsts.service.FreshnessService;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 溯源结果：产地 → 供应商 → 入场 → 蓄养 → 屠宰 → 肉品批次 → 配送去向 → 消费时效。
 */
@Getter
@Setter
@NoArgsConstructor
public class TraceResult {

    private Cattle cattle;
    private SlaughterRecord slaughter;
    private BreedingRecord breeding;

    private List<HoldingRecord> holdingRecords = new ArrayList<>();
    private List<HealthRecord> healthRecords = new ArrayList<>();
    private List<WeightRecord> weightRecords = new ArrayList<>();
    private List<CattleStatusLog> statusLogs = new ArrayList<>();
    private List<MeatBatch> meatBatches = new ArrayList<>();

    /** 肉品批次 id → 配送记录 */
    private Map<Long, DeliveryRecord> deliveryByBatch = new LinkedHashMap<>();
    /** 肉品批次 id → 鲜度快照 */
    private Map<Long, FreshnessService.FreshnessView> freshnessByBatch = new LinkedHashMap<>();

    private String searchType;
    private String searchValue;
}
