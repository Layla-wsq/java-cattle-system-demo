package com.chmsts.synthetic;

import com.chmsts.enums.CattleStatus;
import com.chmsts.repository.BreedingRecordRepository;
import com.chmsts.repository.CattleRepository;
import com.chmsts.repository.DeliveryRecordRepository;
import com.chmsts.repository.HealthRecordRepository;
import com.chmsts.repository.HoldingRecordRepository;
import com.chmsts.repository.MeatBatchRepository;
import com.chmsts.repository.MerchantRepository;
import com.chmsts.repository.PenRepository;
import com.chmsts.repository.SlaughterRecordRepository;
import com.chmsts.repository.SupplierRepository;
import com.chmsts.repository.TransportBatchRepository;
import com.chmsts.service.DemoDataService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 合成数据生成器验收测试：数据规模、状态分布、关联完整性、一致性、可复现性。
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:chmsts-gen-test;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "chmsts.demo.enabled=false",
        "chmsts.demo.export-dir=target/test-output/synthetic",
        "chmsts.demo.report-dir=target/test-output/reports"
})
class SyntheticDataGeneratorTest {

    @Autowired
    private DemoDataService demoDataService;
    @Autowired
    private ConsistencyValidator validator;
    @Autowired
    private CattleRepository cattleRepository;
    @Autowired
    private SupplierRepository supplierRepository;
    @Autowired
    private TransportBatchRepository transportBatchRepository;
    @Autowired
    private PenRepository penRepository;
    @Autowired
    private MerchantRepository merchantRepository;
    @Autowired
    private HoldingRecordRepository holdingRecordRepository;
    @Autowired
    private HealthRecordRepository healthRecordRepository;
    @Autowired
    private BreedingRecordRepository breedingRecordRepository;
    @Autowired
    private SlaughterRecordRepository slaughterRecordRepository;
    @Autowired
    private MeatBatchRepository meatBatchRepository;
    @Autowired
    private DeliveryRecordRepository deliveryRecordRepository;

    @Test
    @DisplayName("生成 100 头黄牛及全部关联数据，规模符合任务书")
    void generatesExpectedVolume() {
        GenerationResult result = demoDataService.regenerate(42, 100, false);

        assertThat(result.getCounts().get("cattle")).isEqualTo(100L);
        assertThat(supplierRepository.count()).isEqualTo(8L);
        assertThat(transportBatchRepository.count()).isEqualTo(12L);
        assertThat(penRepository.count()).isEqualTo(8L);
        assertThat(merchantRepository.count()).isEqualTo(12L);
        assertThat(breedingRecordRepository.count()).isEqualTo(5L);

        long slaughtered = slaughterRecordRepository.findAll().stream()
                .filter(s -> s.getStatus() == com.chmsts.enums.SlaughterStatus.COMPLETED).count();
        assertThat(slaughtered).isEqualTo(25L);

        assertThat(meatBatchRepository.count()).isBetween(125L, 200L);
        assertThat(healthRecordRepository.count()).isBetween(100L, 300L);
        assertThat(holdingRecordRepository.count()).isGreaterThan(100L);
        assertThat(deliveryRecordRepository.count()).isGreaterThan(50L);
    }

    @Test
    @DisplayName("状态分布严格为 50/15/5/5/25")
    void statusDistribution() {
        demoDataService.regenerate(42, 100, false);
        assertThat(cattleRepository.countByStatus(CattleStatus.HOLDING)).isEqualTo(50L);
        assertThat(cattleRepository.countByStatus(CattleStatus.PENDING_SLAUGHTER)).isEqualTo(15L);
        assertThat(cattleRepository.countByStatus(CattleStatus.QUARANTINED)).isEqualTo(5L);
        assertThat(cattleRepository.countByStatus(CattleStatus.RESERVED_FOR_BREEDING)).isEqualTo(5L);
        assertThat(cattleRepository.countByStatus(CattleStatus.SLAUGHTERED)).isEqualTo(25L);
    }

    @Test
    @DisplayName("一致性校验全部通过（时间链、重量、容量、场景覆盖）")
    void consistencyValidationPasses() {
        demoDataService.regenerate(42, 100, false);
        ValidationReport report = validator.validate(100);
        List<String> failed = report.getChecks().stream()
                .filter(c -> !c.passed())
                .map(c -> c.name() + " → " + c.detail())
                .toList();
        assertThat(failed).as("未通过的校验项").isEmpty();
        assertThat(report.isPassed()).isTrue();
    }

    @Test
    @DisplayName("相同随机种子生成的数据完全可复现")
    void reproducibleWithSameSeed() {
        demoDataService.regenerate(42, 100, false);
        String first = signature();
        demoDataService.regenerate(42, 100, false);
        String second = signature();
        assertThat(second).isEqualTo(first);
    }

    @Test
    @DisplayName("不同随机种子生成不同数据")
    void differentSeedProducesDifferentData() {
        demoDataService.regenerate(42, 100, false);
        String first = signature();
        demoDataService.regenerate(43, 100, false);
        String second = signature();
        assertThat(second).isNotEqualTo(first);
    }

    @Test
    @DisplayName("依赖注入的导出器可正常导出 CSV/JSON")
    void exportProducesFiles() throws Exception {
        demoDataService.regenerate(42, 100, true);
        var files = demoDataService.export();
        assertThat(files).containsKeys("cattle.csv", "meat_batches.csv", "delivery_records.csv",
                "dataset.json", "dataset_summary.json", "reports/consistency_report.md");
        assertThat(files.get("cattle.csv")).isGreaterThan(1000L);
    }

    /** 数据集指纹：黄牛编号 + 体重 + 采购金额 + 肉品批次号，用于比较可复现性 */
    private String signature() {
        BigDecimal totalWeight = cattleRepository.findAll().stream()
                .map(c -> c.getArrivalWeight().add(c.getPurchasePrice()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        String cattleNos = cattleRepository.findAll().stream()
                .map(c -> c.getCattleNo() + ":" + c.getStatus().name())
                .sorted()
                .reduce("", (a, b) -> a + "|" + b);
        String batchNos = meatBatchRepository.findAll().stream()
                .map(b -> b.getBatchNo() + ":" + b.getWeightKg())
                .sorted()
                .reduce("", (a, b) -> a + "|" + b);
        return totalWeight.toPlainString() + "#" + cattleNos.hashCode() + "#" + batchNos.hashCode();
    }
}
