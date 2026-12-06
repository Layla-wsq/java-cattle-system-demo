package com.chmsts.service;

import com.chmsts.config.ChmstsProperties;
import com.chmsts.repository.BreedingRecordRepository;
import com.chmsts.repository.CattleRepository;
import com.chmsts.repository.CattleStatusLogRepository;
import com.chmsts.repository.DeliveryRecordRepository;
import com.chmsts.repository.HealthRecordRepository;
import com.chmsts.repository.HoldingRecordRepository;
import com.chmsts.repository.MeatBatchRepository;
import com.chmsts.repository.MerchantRepository;
import com.chmsts.repository.PenRepository;
import com.chmsts.repository.SlaughterRecordRepository;
import com.chmsts.repository.SupplierRepository;
import com.chmsts.repository.SupplyOrderItemRepository;
import com.chmsts.repository.SupplyOrderRepository;
import com.chmsts.repository.TransportBatchRepository;
import com.chmsts.repository.WeightRecordRepository;
import com.chmsts.synthetic.ConsistencyValidator;
import com.chmsts.synthetic.DatasetExporter;
import com.chmsts.synthetic.GenerationResult;
import com.chmsts.synthetic.SyntheticDataGenerator;
import com.chmsts.synthetic.ValidationReport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Demo 数据管理：状态查询、显式重置、导出、一致性校验。
 *
 * <p>重置会清空全部业务数据并重新生成，仅允许在 Demo 环境执行，界面侧必须二次确认。</p>
 */
@Service
public class DemoDataService {

    private static final Logger log = LoggerFactory.getLogger(DemoDataService.class);
    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final SyntheticDataGenerator generator;
    private final ConsistencyValidator validator;
    private final DatasetExporter exporter;
    private final ConfigService configService;
    private final ChmstsProperties properties;

    private final DeliveryRecordRepository deliveryRecordRepository;
    private final MeatBatchRepository meatBatchRepository;
    private final SlaughterRecordRepository slaughterRecordRepository;
    private final BreedingRecordRepository breedingRecordRepository;
    private final CattleStatusLogRepository statusLogRepository;
    private final WeightRecordRepository weightRecordRepository;
    private final HealthRecordRepository healthRecordRepository;
    private final HoldingRecordRepository holdingRecordRepository;
    private final SupplyOrderItemRepository orderItemRepository;
    private final SupplyOrderRepository supplyOrderRepository;
    private final CattleRepository cattleRepository;
    private final TransportBatchRepository transportBatchRepository;
    private final SupplierRepository supplierRepository;
    private final PenRepository penRepository;
    private final MerchantRepository merchantRepository;

    public DemoDataService(SyntheticDataGenerator generator,
                           ConsistencyValidator validator,
                           DatasetExporter exporter,
                           ConfigService configService,
                           ChmstsProperties properties,
                           DeliveryRecordRepository deliveryRecordRepository,
                           MeatBatchRepository meatBatchRepository,
                           SlaughterRecordRepository slaughterRecordRepository,
                           BreedingRecordRepository breedingRecordRepository,
                           CattleStatusLogRepository statusLogRepository,
                           WeightRecordRepository weightRecordRepository,
                           HealthRecordRepository healthRecordRepository,
                           HoldingRecordRepository holdingRecordRepository,
                           SupplyOrderItemRepository orderItemRepository,
                           SupplyOrderRepository supplyOrderRepository,
                           CattleRepository cattleRepository,
                           TransportBatchRepository transportBatchRepository,
                           SupplierRepository supplierRepository,
                           PenRepository penRepository,
                           MerchantRepository merchantRepository) {
        this.generator = generator;
        this.validator = validator;
        this.exporter = exporter;
        this.configService = configService;
        this.properties = properties;
        this.deliveryRecordRepository = deliveryRecordRepository;
        this.meatBatchRepository = meatBatchRepository;
        this.slaughterRecordRepository = slaughterRecordRepository;
        this.breedingRecordRepository = breedingRecordRepository;
        this.statusLogRepository = statusLogRepository;
        this.weightRecordRepository = weightRecordRepository;
        this.healthRecordRepository = healthRecordRepository;
        this.holdingRecordRepository = holdingRecordRepository;
        this.orderItemRepository = orderItemRepository;
        this.supplyOrderRepository = supplyOrderRepository;
        this.cattleRepository = cattleRepository;
        this.transportBatchRepository = transportBatchRepository;
        this.supplierRepository = supplierRepository;
        this.penRepository = penRepository;
        this.merchantRepository = merchantRepository;
    }

    @Transactional(readOnly = true)
    public boolean isEmpty() {
        return cattleRepository.count() == 0;
    }

    @Transactional(readOnly = true)
    public Map<String, Long> tableCounts() {
        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("黄牛档案 cattle", cattleRepository.count());
        counts.put("供应商 supplier", supplierRepository.count());
        counts.put("调运批次 transport_batch", transportBatchRepository.count());
        counts.put("栏舍 pen", penRepository.count());
        counts.put("蓄养记录 holding_record", holdingRecordRepository.count());
        counts.put("健康记录 health_record", healthRecordRepository.count());
        counts.put("体重记录 weight_record", weightRecordRepository.count());
        counts.put("状态变更 cattle_status_log", statusLogRepository.count());
        counts.put("留种记录 breeding_record", breedingRecordRepository.count());
        counts.put("餐饮商户 merchant", merchantRepository.count());
        counts.put("供货订单 supply_order", supplyOrderRepository.count());
        counts.put("订单明细 supply_order_item", orderItemRepository.count());
        counts.put("屠宰记录 slaughter_record", slaughterRecordRepository.count());
        counts.put("肉品批次 meat_batch", meatBatchRepository.count());
        counts.put("配送记录 delivery_record", deliveryRecordRepository.count());
        return counts;
    }

    /** 清空全部业务数据（顺序遵循外键依赖） */
    @Transactional
    public void wipeAll() {
        deliveryRecordRepository.deleteAllInBatch();
        meatBatchRepository.deleteAllInBatch();
        slaughterRecordRepository.deleteAllInBatch();
        breedingRecordRepository.deleteAllInBatch();
        statusLogRepository.deleteAllInBatch();
        weightRecordRepository.deleteAllInBatch();
        healthRecordRepository.deleteAllInBatch();
        holdingRecordRepository.deleteAllInBatch();
        orderItemRepository.deleteAllInBatch();
        supplyOrderRepository.deleteAllInBatch();
        cattleRepository.deleteAllInBatch();
        transportBatchRepository.deleteAllInBatch();
        supplierRepository.deleteAllInBatch();
        penRepository.deleteAllInBatch();
        merchantRepository.deleteAllInBatch();
        log.warn("已清空全部 Demo 业务数据");
    }

    /**
     * 重新生成数据集。
     *
     * @param seed        随机种子
     * @param cattleCount 黄牛数量
     * @param export      是否导出 CSV/JSON
     */
    @Transactional
    public GenerationResult regenerate(long seed, int cattleCount, boolean export) {
        if (cattleCount < 10 || cattleCount > 500) {
            throw new com.chmsts.exception.BusinessException("生成数量必须介于 10 与 500 之间");
        }
        wipeAll();
        GenerationResult result = generator.generate(seed, cattleCount);

        configService.ensureDefaults();
        configService.set(ConfigService.KEY_DEMO_SEED, String.valueOf(seed), "合成数据随机种子");
        configService.set(ConfigService.KEY_DEMO_CATTLE_COUNT, String.valueOf(cattleCount), "合成黄牛数量");
        configService.set(ConfigService.KEY_DEMO_GENERATED_AT,
                LocalDateTime.now().format(DT), "最近一次数据生成时间");

        ValidationReport report = validator.validate(cattleCount);
        if (!report.isPassed()) {
            log.error("合成数据一致性校验未通过，失败 {} 项", report.failedCount());
        }
        if (export) {
            try {
                exporter.exportAll(exportDir(), reportDir(), result, report);
            } catch (IOException e) {
                log.error("数据集导出失败", e);
            }
        }
        return result;
    }

    @Transactional(readOnly = true)
    public ValidationReport validate() {
        int expected = configService.getInt(ConfigService.KEY_DEMO_CATTLE_COUNT,
                properties.getDemo().getCattleCount());
        return validator.validate(expected);
    }

    @Transactional(readOnly = true)
    public Map<String, Long> export() throws IOException {
        GenerationResult result = new GenerationResult();
        result.setSeed(configService.getInt(ConfigService.KEY_DEMO_SEED, (int) properties.getDemo().getSeed()));
        result.setRequestedCattleCount(configService.getInt(ConfigService.KEY_DEMO_CATTLE_COUNT,
                properties.getDemo().getCattleCount()));
        result.setReferenceTime(LocalDateTime.now());
        result.getCounts().putAll(tableCounts());
        ValidationReport report = validate();
        return exporter.exportAll(exportDir(), reportDir(), result, report);
    }

    @Transactional(readOnly = true)
    public String generatedAt() {
        return configService.get(ConfigService.KEY_DEMO_GENERATED_AT, "尚未生成");
    }

    public Path exportDir() {
        return Paths.get(properties.getDemo().getExportDir()).toAbsolutePath().normalize();
    }

    public Path reportDir() {
        return Paths.get(properties.getDemo().getReportDir()).toAbsolutePath().normalize();
    }
}
