package com.chmsts.synthetic;

import com.chmsts.entity.BreedingRecord;
import com.chmsts.entity.Cattle;
import com.chmsts.entity.DeliveryRecord;
import com.chmsts.entity.HealthRecord;
import com.chmsts.entity.HoldingRecord;
import com.chmsts.entity.MeatBatch;
import com.chmsts.entity.Merchant;
import com.chmsts.entity.Pen;
import com.chmsts.entity.SlaughterRecord;
import com.chmsts.entity.Supplier;
import com.chmsts.entity.SupplyOrder;
import com.chmsts.entity.SupplyOrderItem;
import com.chmsts.entity.TransportBatch;
import com.chmsts.entity.WeightRecord;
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
import com.chmsts.repository.SupplyOrderItemRepository;
import com.chmsts.repository.SupplyOrderRepository;
import com.chmsts.repository.TransportBatchRepository;
import com.chmsts.repository.WeightRecordRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.BufferedWriter;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 数据集导出器：CSV（UTF-8 带 BOM，Excel 可直接打开中文）+ dataset.json + dataset_summary.json
 * + 一致性校验报告。
 */
@Component
public class DatasetExporter {

    private static final Logger log = LoggerFactory.getLogger(DatasetExporter.class);
    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final SupplierRepository supplierRepository;
    private final TransportBatchRepository transportBatchRepository;
    private final PenRepository penRepository;
    private final MerchantRepository merchantRepository;
    private final CattleRepository cattleRepository;
    private final HoldingRecordRepository holdingRecordRepository;
    private final HealthRecordRepository healthRecordRepository;
    private final WeightRecordRepository weightRecordRepository;
    private final BreedingRecordRepository breedingRecordRepository;
    private final SlaughterRecordRepository slaughterRecordRepository;
    private final MeatBatchRepository meatBatchRepository;
    private final DeliveryRecordRepository deliveryRecordRepository;
    private final SupplyOrderRepository supplyOrderRepository;
    private final SupplyOrderItemRepository orderItemRepository;

    public DatasetExporter(SupplierRepository supplierRepository,
                           TransportBatchRepository transportBatchRepository,
                           PenRepository penRepository,
                           MerchantRepository merchantRepository,
                           CattleRepository cattleRepository,
                           HoldingRecordRepository holdingRecordRepository,
                           HealthRecordRepository healthRecordRepository,
                           WeightRecordRepository weightRecordRepository,
                           BreedingRecordRepository breedingRecordRepository,
                           SlaughterRecordRepository slaughterRecordRepository,
                           MeatBatchRepository meatBatchRepository,
                           DeliveryRecordRepository deliveryRecordRepository,
                           SupplyOrderRepository supplyOrderRepository,
                           SupplyOrderItemRepository orderItemRepository) {
        this.supplierRepository = supplierRepository;
        this.transportBatchRepository = transportBatchRepository;
        this.penRepository = penRepository;
        this.merchantRepository = merchantRepository;
        this.cattleRepository = cattleRepository;
        this.holdingRecordRepository = holdingRecordRepository;
        this.healthRecordRepository = healthRecordRepository;
        this.weightRecordRepository = weightRecordRepository;
        this.breedingRecordRepository = breedingRecordRepository;
        this.slaughterRecordRepository = slaughterRecordRepository;
        this.meatBatchRepository = meatBatchRepository;
        this.deliveryRecordRepository = deliveryRecordRepository;
        this.supplyOrderRepository = supplyOrderRepository;
        this.orderItemRepository = orderItemRepository;
    }

    /**
     * 导出全部数据文件。
     *
     * @return 文件名 → 字节数
     */
    public Map<String, Long> exportAll(Path exportDir, Path reportDir,
                                       GenerationResult result, ValidationReport report) throws IOException {
        Files.createDirectories(exportDir);
        Files.createDirectories(reportDir);
        Map<String, Long> written = new LinkedHashMap<>();

        written.put("cattle.csv", writeCsv(exportDir, "cattle.csv",
                new String[]{"id", "cattleNo", "earTag", "breed", "originProvince", "originCity",
                        "supplierCode", "transportBatchNo", "sex", "ageMonths", "arrivalWeight", "currentWeight",
                        "purchasePrice", "arrivalTime", "quarantineNo", "penNo", "status", "intendedUse", "remarks"},
                cattleRows()));

        written.put("suppliers.csv", writeCsv(exportDir, "suppliers.csv",
                new String[]{"id", "code", "name", "province", "city", "contactName", "phone"},
                supplierRows()));

        written.put("transport_batches.csv", writeCsv(exportDir, "transport_batches.csv",
                new String[]{"id", "batchNo", "supplierCode", "originProvince", "originCity", "vehicleNo",
                        "departTime", "arriveTime"},
                batchRows()));

        written.put("pens.csv", writeCsv(exportDir, "pens.csv",
                new String[]{"id", "penNo", "name", "capacity", "location", "status", "occupancy"},
                penRows()));

        written.put("holding_records.csv", writeCsv(exportDir, "holding_records.csv",
                new String[]{"id", "cattleNo", "penNo", "recordKind", "recordDate", "feedType", "feedKg",
                        "feedCost", "careCost", "otherCost", "totalCost"},
                holdingRows()));

        written.put("health_records.csv", writeCsv(exportDir, "health_records.csv",
                new String[]{"id", "cattleNo", "recordTime", "recordType", "temperature", "conditionDesc", "handler"},
                healthRows()));

        written.put("breeding_records.csv", writeCsv(exportDir, "breeding_records.csv",
                new String[]{"id", "cattleNo", "decisionDate", "reason", "evaluation", "plannedMate", "followUpNote"},
                breedingRows()));

        written.put("merchants.csv", writeCsv(exportDir, "merchants.csv",
                new String[]{"id", "code", "name", "category", "contactName", "phone", "address"},
                merchantRows()));

        written.put("orders.csv", writeCsv(exportDir, "orders.csv",
                new String[]{"id", "orderNo", "merchantCode", "orderTime", "requiredTime", "status",
                        "totalAmount", "itemCount"},
                orderRows()));

        written.put("slaughter_records.csv", writeCsv(exportDir, "slaughter_records.csv",
                new String[]{"id", "recordNo", "cattleNo", "planTime", "status", "anteMortemTime",
                        "anteMortemResult", "slaughterTime", "carcassWeight", "operator"},
                slaughterRows()));

        written.put("meat_batches.csv", writeCsv(exportDir, "meat_batches.csv",
                new String[]{"id", "batchNo", "cattleNo", "recordNo", "cutType", "weightKg", "unitPrice",
                        "merchantName", "splitTime", "outboundTime", "status"},
                meatRows()));

        written.put("delivery_records.csv", writeCsv(exportDir, "delivery_records.csv",
                new String[]{"id", "deliveryNo", "batchNo", "merchantName", "dispatchTime", "signedTime",
                        "servedTime", "receiverName", "status"},
                deliveryRows()));

        // dataset.json：结构与 CSV 一致的表数据全集
        Map<String, Object> dataset = new LinkedHashMap<>();
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("generatedAt", result.getReferenceTime() == null ? LocalDateTime.now().format(DT)
                : result.getReferenceTime().format(DT));
        meta.put("seed", result.getSeed());
        meta.put("requestedCattleCount", result.getRequestedCattleCount());
        meta.put("notice", "本数据集由 SyntheticDataGenerator 程序生成，仅用于课程演示，不代表任何真实产业统计");
        dataset.put("metadata", meta);
        dataset.put("cattle", cattleMaps());
        dataset.put("suppliers", supplierMaps());
        dataset.put("transport_batches", batchMaps());
        dataset.put("pens", penMaps());
        dataset.put("merchants", merchantMaps());
        dataset.put("slaughter_records", slaughterMaps());
        dataset.put("meat_batches", meatMaps());
        dataset.put("delivery_records", deliveryMaps());
        Path datasetFile = exportDir.resolve("dataset.json");
        objectMapper().writerWithDefaultPrettyPrinter().writeValue(datasetFile.toFile(), dataset);
        written.put("dataset.json", Files.size(datasetFile));

        // dataset_summary.json
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("generatedAt", meta.get("generatedAt"));
        summary.put("seed", result.getSeed());
        summary.put("elapsedMillis", result.getElapsedMillis());
        summary.put("counts", result.getCounts());
        summary.put("statusDistribution", result.getStatusCounts());
        summary.put("scenarios", result.getScenarios());
        summary.put("consistencyPassed", report.isPassed());
        summary.put("consistencyChecks", report.getChecks());
        Path summaryFile = exportDir.resolve("dataset_summary.json");
        objectMapper().writerWithDefaultPrettyPrinter().writeValue(summaryFile.toFile(), summary);
        written.put("dataset_summary.json", Files.size(summaryFile));

        // 校验报告
        Path reportJson = reportDir.resolve("consistency_report.json");
        objectMapper().writerWithDefaultPrettyPrinter().writeValue(reportJson.toFile(), report);
        written.put("reports/consistency_report.json", Files.size(reportJson));

        Path reportMd = reportDir.resolve("consistency_report.md");
        Files.writeString(reportMd, renderMarkdown(report, result), StandardCharsets.UTF_8);
        written.put("reports/consistency_report.md", Files.size(reportMd));

        log.info("数据集导出完成：{} 个文件，输出目录 {}", written.size(), exportDir.toAbsolutePath());
        return written;
    }

    private String renderMarkdown(ValidationReport report, GenerationResult result) {
        StringBuilder sb = new StringBuilder();
        sb.append("# 合成数据一致性校验报告\n\n");
        sb.append("- 生成时间：").append(report.getGeneratedAt()).append("\n");
        sb.append("- 随机种子：").append(result.getSeed()).append("\n");
        sb.append("- 总体结论：").append(report.isPassed() ? "**通过**" : "**未通过**").append("\n");
        sb.append("- 检查项：通过 ").append(report.passedCount())
                .append(" 项，失败 ").append(report.failedCount()).append(" 项\n\n");
        sb.append("| # | 校验项 | 结果 | 说明 |\n|---|---|---|---|\n");
        int i = 1;
        for (ValidationReport.CheckResult check : report.getChecks()) {
            sb.append("| ").append(i++).append(" | ").append(check.name()).append(" | ")
                    .append(check.passed() ? "通过" : "**失败**").append(" | ")
                    .append(check.detail().replace("|", "\\|")).append(" |\n");
        }
        sb.append("\n## 数据规模\n\n| 数据表 | 行数 |\n|---|---:|\n");
        result.getCounts().forEach((k, v) -> sb.append("| ").append(k).append(" | ").append(v).append(" |\n"));
        sb.append("\n## 演示场景覆盖\n\n| 场景 | 数量 |\n|---|---:|\n");
        result.getScenarios().forEach((k, v) -> sb.append("| ").append(k).append(" | ").append(v).append(" |\n"));
        return sb.toString();
    }

    // ------------------------------------------------------------------ CSV 行构造

    private List<String[]> cattleRows() {
        List<String[]> rows = new ArrayList<>();
        for (Cattle c : cattleRepository.findAll()) {
            rows.add(new String[]{str(c.getId()), c.getCattleNo(), c.getEarTag(), c.getBreed(),
                    c.getOriginProvince(), c.getOriginCity(),
                    c.getSupplier() == null ? "" : c.getSupplier().getCode(),
                    c.getTransportBatch() == null ? "" : c.getTransportBatch().getBatchNo(),
                    c.getSex().name(), str(c.getAgeMonths()), dec(c.getArrivalWeight()), dec(c.getCurrentWeight()),
                    dec(c.getPurchasePrice()), dt(c.getArrivalTime()), c.getQuarantineNo(),
                    c.getPen() == null ? "" : c.getPen().getPenNo(),
                    c.getStatus().name(), c.getIntendedUse().name(), nz(c.getRemarks())});
        }
        return rows;
    }

    private List<String[]> supplierRows() {
        List<String[]> rows = new ArrayList<>();
        for (Supplier s : supplierRepository.findAll()) {
            rows.add(new String[]{str(s.getId()), s.getCode(), s.getName(), s.getProvince(), s.getCity(),
                    nz(s.getContactName()), nz(s.getPhone())});
        }
        return rows;
    }

    private List<String[]> batchRows() {
        List<String[]> rows = new ArrayList<>();
        for (TransportBatch b : transportBatchRepository.findAll()) {
            rows.add(new String[]{str(b.getId()), b.getBatchNo(), b.getSupplier().getCode(),
                    b.getOriginProvince(), b.getOriginCity(), nz(b.getVehicleNo()),
                    dt(b.getDepartTime()), dt(b.getArriveTime())});
        }
        return rows;
    }

    private List<String[]> penRows() {
        List<String[]> rows = new ArrayList<>();
        for (Pen p : penRepository.findAllByOrderByPenNoAsc()) {
            rows.add(new String[]{str(p.getId()), p.getPenNo(), p.getName(), str(p.getCapacity()),
                    nz(p.getLocation()), p.getStatus().name(),
                    str(penRepository.countOccupancy(p.getId()))});
        }
        return rows;
    }

    private List<String[]> holdingRows() {
        List<String[]> rows = new ArrayList<>();
        for (HoldingRecord r : holdingRecordRepository.findAll()) {
            rows.add(new String[]{str(r.getId()), r.getCattle().getCattleNo(),
                    r.getPen() == null ? "" : r.getPen().getPenNo(),
                    r.getRecordKind() == null ? "" : r.getRecordKind().name(),
                    str(r.getRecordDate()), nz(r.getFeedType()), dec(r.getFeedKg()),
                    dec(r.getFeedCost()), dec(r.getCareCost()), dec(r.getOtherCost()),
                    dec(r.totalCost())});
        }
        return rows;
    }

    private List<String[]> healthRows() {
        List<String[]> rows = new ArrayList<>();
        for (HealthRecord r : healthRecordRepository.findAll()) {
            rows.add(new String[]{str(r.getId()), r.getCattle().getCattleNo(), dt(r.getRecordTime()),
                    r.getRecordType().name(), r.getTemperature() == null ? "" : dec(r.getTemperature()),
                    nz(r.getConditionDesc()), nz(r.getHandler())});
        }
        return rows;
    }

    private List<String[]> breedingRows() {
        List<String[]> rows = new ArrayList<>();
        for (BreedingRecord r : breedingRecordRepository.findAll()) {
            rows.add(new String[]{str(r.getId()), r.getCattle().getCattleNo(), str(r.getDecisionDate()),
                    nz(r.getReason()), nz(r.getEvaluation()), nz(r.getPlannedMate()), nz(r.getFollowUpNote())});
        }
        return rows;
    }

    private List<String[]> merchantRows() {
        List<String[]> rows = new ArrayList<>();
        for (Merchant m : merchantRepository.findAllByOrderByCodeAsc()) {
            rows.add(new String[]{str(m.getId()), m.getCode(), m.getName(), nz(m.getCategory()),
                    nz(m.getContactName()), nz(m.getPhone()), nz(m.getAddress())});
        }
        return rows;
    }

    private List<String[]> orderRows() {
        List<String[]> rows = new ArrayList<>();
        for (SupplyOrder o : supplyOrderRepository.findAll()) {
            long items = orderItemRepository.findByOrderIdOrderByIdAsc(o.getId()).size();
            rows.add(new String[]{str(o.getId()), o.getOrderNo(), o.getMerchant().getCode(),
                    dt(o.getOrderTime()), dt(o.getRequiredTime()), o.getStatus().name(),
                    dec(o.getTotalAmount()), str(items)});
        }
        return rows;
    }

    private List<String[]> slaughterRows() {
        List<String[]> rows = new ArrayList<>();
        for (SlaughterRecord s : slaughterRecordRepository.findAll()) {
            rows.add(new String[]{str(s.getId()), s.getRecordNo(), s.getCattle().getCattleNo(),
                    dt(s.getPlanTime()), s.getStatus().name(), dt(s.getAnteMortemTime()),
                    nz(s.getAnteMortemResult()), dt(s.getSlaughterTime()),
                    s.getCarcassWeight() == null ? "" : dec(s.getCarcassWeight()), nz(s.getOperator())});
        }
        return rows;
    }

    private List<String[]> meatRows() {
        List<String[]> rows = new ArrayList<>();
        for (MeatBatch m : meatBatchRepository.findAll()) {
            rows.add(new String[]{str(m.getId()), m.getBatchNo(), m.getCattle().getCattleNo(),
                    m.getSlaughterRecord().getRecordNo(), m.getCutType().name(), dec(m.getWeightKg()),
                    dec(m.getUnitPrice()), m.getMerchant() == null ? "" : m.getMerchant().getName(),
                    dt(m.getSplitTime()), dt(m.getOutboundTime()), m.getStatus().name()});
        }
        return rows;
    }

    private List<String[]> deliveryRows() {
        List<String[]> rows = new ArrayList<>();
        for (DeliveryRecord d : deliveryRecordRepository.findAll()) {
            rows.add(new String[]{str(d.getId()), d.getDeliveryNo(), d.getMeatBatch().getBatchNo(),
                    d.getMerchant().getName(), dt(d.getDispatchTime()), dt(d.getSignedTime()),
                    dt(d.getServedTime()), nz(d.getReceiverName()), d.getStatus().name()});
        }
        return rows;
    }

    // ------------------------------------------------------------------ JSON 行构造

    private List<Map<String, Object>> cattleMaps() {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Cattle c : cattleRepository.findAll()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("cattleNo", c.getCattleNo());
            m.put("earTag", c.getEarTag());
            m.put("breed", c.getBreed());
            m.put("originProvince", c.getOriginProvince());
            m.put("originCity", c.getOriginCity());
            m.put("supplierCode", c.getSupplier() == null ? null : c.getSupplier().getCode());
            m.put("transportBatchNo", c.getTransportBatch() == null ? null : c.getTransportBatch().getBatchNo());
            m.put("sex", c.getSex().name());
            m.put("ageMonths", c.getAgeMonths());
            m.put("arrivalWeight", c.getArrivalWeight());
            m.put("currentWeight", c.getCurrentWeight());
            m.put("purchasePrice", c.getPurchasePrice());
            m.put("arrivalTime", dt(c.getArrivalTime()));
            m.put("quarantineNo", c.getQuarantineNo());
            m.put("penNo", c.getPen() == null ? null : c.getPen().getPenNo());
            m.put("status", c.getStatus().name());
            m.put("intendedUse", c.getIntendedUse().name());
            list.add(m);
        }
        return list;
    }

    private List<Map<String, Object>> supplierMaps() {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Supplier s : supplierRepository.findAll()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("code", s.getCode());
            m.put("name", s.getName());
            m.put("province", s.getProvince());
            m.put("city", s.getCity());
            list.add(m);
        }
        return list;
    }

    private List<Map<String, Object>> batchMaps() {
        List<Map<String, Object>> list = new ArrayList<>();
        for (TransportBatch b : transportBatchRepository.findAll()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("batchNo", b.getBatchNo());
            m.put("supplierCode", b.getSupplier().getCode());
            m.put("originProvince", b.getOriginProvince());
            m.put("originCity", b.getOriginCity());
            m.put("departTime", dt(b.getDepartTime()));
            m.put("arriveTime", dt(b.getArriveTime()));
            list.add(m);
        }
        return list;
    }

    private List<Map<String, Object>> penMaps() {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Pen p : penRepository.findAllByOrderByPenNoAsc()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("penNo", p.getPenNo());
            m.put("name", p.getName());
            m.put("capacity", p.getCapacity());
            m.put("occupancy", penRepository.countOccupancy(p.getId()));
            list.add(m);
        }
        return list;
    }

    private List<Map<String, Object>> merchantMaps() {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Merchant m : merchantRepository.findAllByOrderByCodeAsc()) {
            Map<String, Object> mm = new LinkedHashMap<>();
            mm.put("code", m.getCode());
            mm.put("name", m.getName());
            mm.put("category", m.getCategory());
            list.add(mm);
        }
        return list;
    }

    private List<Map<String, Object>> slaughterMaps() {
        List<Map<String, Object>> list = new ArrayList<>();
        for (SlaughterRecord s : slaughterRecordRepository.findAll()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("recordNo", s.getRecordNo());
            m.put("cattleNo", s.getCattle().getCattleNo());
            m.put("planTime", dt(s.getPlanTime()));
            m.put("status", s.getStatus().name());
            m.put("slaughterTime", dt(s.getSlaughterTime()));
            m.put("carcassWeight", s.getCarcassWeight());
            list.add(m);
        }
        return list;
    }

    private List<Map<String, Object>> meatMaps() {
        List<Map<String, Object>> list = new ArrayList<>();
        for (MeatBatch b : meatBatchRepository.findAll()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("batchNo", b.getBatchNo());
            m.put("cattleNo", b.getCattle().getCattleNo());
            m.put("recordNo", b.getSlaughterRecord().getRecordNo());
            m.put("cutType", b.getCutType().name());
            m.put("weightKg", b.getWeightKg());
            m.put("status", b.getStatus().name());
            list.add(m);
        }
        return list;
    }

    private List<Map<String, Object>> deliveryMaps() {
        List<Map<String, Object>> list = new ArrayList<>();
        for (DeliveryRecord d : deliveryRecordRepository.findAll()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("deliveryNo", d.getDeliveryNo());
            m.put("batchNo", d.getMeatBatch().getBatchNo());
            m.put("merchantName", d.getMerchant().getName());
            m.put("dispatchTime", dt(d.getDispatchTime()));
            m.put("signedTime", dt(d.getSignedTime()));
            m.put("servedTime", dt(d.getServedTime()));
            m.put("status", d.getStatus().name());
            list.add(m);
        }
        return list;
    }

    // ------------------------------------------------------------------ 工具

    private long writeCsv(Path dir, String filename, String[] headers, List<String[]> rows) throws IOException {
        Path file = dir.resolve(filename);
        try (BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            writer.write('\uFEFF');   // BOM，保证 Excel 正确识别中文
            writer.write(String.join(",", headers));
            writer.write("\r\n");
            for (String[] row : rows) {
                for (int i = 0; i < row.length; i++) {
                    if (i > 0) {
                        writer.write(',');
                    }
                    writer.write(escapeCsv(row[i]));
                }
                writer.write("\r\n");
            }
        }
        return Files.size(file);
    }

    private String escapeCsv(String value) {
        if (value == null) {
            return "";
        }
        boolean needQuote = value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r");
        String escaped = value.replace("\"", "\"\"");
        return needQuote ? "\"" + escaped + "\"" : escaped;
    }

    private String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private String nz(String value) {
        return value == null ? "" : value;
    }

    private String dec(BigDecimal value) {
        return value == null ? "" : value.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
    }

    private String dt(LocalDateTime value) {
        return value == null ? "" : value.format(DT);
    }

    private String str(LocalDate value) {
        return value == null ? "" : value.toString();
    }

    private ObjectMapper objectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        return mapper;
    }
}
