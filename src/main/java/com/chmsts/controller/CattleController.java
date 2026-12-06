package com.chmsts.controller;

import com.chmsts.dto.CattleFilter;
import com.chmsts.dto.CattleForm;
import com.chmsts.dto.StatusChangeForm;
import com.chmsts.entity.Cattle;
import com.chmsts.entity.DeliveryRecord;
import com.chmsts.entity.MeatBatch;
import com.chmsts.entity.SlaughterRecord;
import com.chmsts.enums.CattleStatus;
import com.chmsts.enums.SlaughterStatus;
import com.chmsts.service.CattleService;
import com.chmsts.service.CattleStatusService;
import com.chmsts.service.DeliveryService;
import com.chmsts.service.FreshnessService;
import com.chmsts.service.MeatService;
import com.chmsts.service.PenService;
import com.chmsts.service.ReferenceDataService;
import com.chmsts.service.SlaughterService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 黄牛档案：列表筛选、新增、编辑、详情时间轴、状态转换、栏舍分配。
 */
@Controller
@RequestMapping("/cattle")
public class CattleController {

    private final CattleService cattleService;
    private final CattleStatusService cattleStatusService;
    private final ReferenceDataService referenceDataService;
    private final PenService penService;
    private final MeatService meatService;
    private final DeliveryService deliveryService;
    private final SlaughterService slaughterService;

    public CattleController(CattleService cattleService,
                            CattleStatusService cattleStatusService,
                            ReferenceDataService referenceDataService,
                            PenService penService,
                            MeatService meatService,
                            DeliveryService deliveryService,
                            SlaughterService slaughterService) {
        this.cattleService = cattleService;
        this.cattleStatusService = cattleStatusService;
        this.referenceDataService = referenceDataService;
        this.penService = penService;
        this.meatService = meatService;
        this.deliveryService = deliveryService;
        this.slaughterService = slaughterService;
    }

    // ------------------------------------------------------------------ 列表

    @GetMapping
    public String list(@ModelAttribute("filter") CattleFilter filter,
                       @RequestParam(defaultValue = "0") int page,
                       @RequestParam(defaultValue = "20") int size,
                       Model model) {
        Page<Cattle> result = cattleService.search(filter, page, size);
        model.addAttribute("page", result);
        model.addAttribute("filter", filter);
        model.addAttribute("active", "cattle");
        addOptions(model);
        return "cattle/list";
    }

    // ------------------------------------------------------------------ 新增

    @GetMapping("/new")
    public String createForm(Model model) {
        CattleForm form = new CattleForm();
        form.setArrivalTime(java.time.LocalDateTime.now().withSecond(0).withNano(0));
        form.setQuarantineNo("SYN" + java.time.LocalDate.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd")) + "001");
        model.addAttribute("form", form);
        model.addAttribute("mode", "create");
        model.addAttribute("active", "cattle");
        addOptions(model);
        return "cattle/form";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("form") CattleForm form,
                         BindingResult bindingResult,
                         Model model,
                         RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("mode", "create");
            model.addAttribute("active", "cattle");
            addOptions(model);
            return "cattle/form";
        }
        try {
            Cattle cattle = cattleService.create(form);
            redirectAttributes.addFlashAttribute("successMessage",
                    "黄牛 " + cattle.getCattleNo() + " 入场登记成功");
            return "redirect:/cattle/" + cattle.getId();
        } catch (RuntimeException ex) {
            model.addAttribute("mode", "create");
            model.addAttribute("active", "cattle");
            model.addAttribute("errorMessage", ex.getMessage());
            addOptions(model);
            return "cattle/form";
        }
    }

    // ------------------------------------------------------------------ 详情

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id,
                         @RequestParam(defaultValue = "desc") String order,
                         Model model) {
        boolean ascending = "asc".equalsIgnoreCase(order);
        Cattle cattle = cattleService.require(id);
        Map<Long, DeliveryRecord> deliveryByBatch = new HashMap<>();
        Map<Long, FreshnessService.FreshnessView> freshnessByBatch = new HashMap<>();
        List<MeatBatch> batches = meatService.findByCattle(id);
        for (MeatBatch batch : batches) {
            DeliveryRecord delivery = deliveryService.findByMeatBatch(batch.getId());
            if (delivery != null) {
                deliveryByBatch.put(batch.getId(), delivery);
                freshnessByBatch.put(batch.getId(), deliveryService.freshnessOf(delivery));
            }
        }
        SlaughterRecord slaughter = slaughterService.findByCattle(id).stream()
                .filter(s -> s.getStatus() == SlaughterStatus.COMPLETED)
                .findFirst().orElse(null);

        model.addAttribute("cattle", cattle);
        model.addAttribute("timeline", cattleService.timeline(id, ascending));
        model.addAttribute("timelineAscending", ascending);
        model.addAttribute("summary", cattleService.holdingSummary(cattle));
        model.addAttribute("statusLogs", cattleStatusService.logsOf(id));
        model.addAttribute("slaughter", slaughter);
        model.addAttribute("meatBatches", batches);
        model.addAttribute("deliveryByBatch", deliveryByBatch);
        model.addAttribute("freshnessByBatch", freshnessByBatch);
        model.addAttribute("allowedTargets", new ArrayList<>(cattle.getStatus().allowedTargets()));
        model.addAttribute("pens", referenceDataService.enabledPens());
        model.addAttribute("statusForm", new StatusChangeForm());
        model.addAttribute("active", "cattle");
        return "cattle/detail";
    }

    // ------------------------------------------------------------------ 编辑

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        Cattle cattle = cattleService.require(id);
        CattleForm form = new CattleForm();
        form.setId(cattle.getId());
        form.setEarTag(cattle.getEarTag());
        form.setBreed(cattle.getBreed());
        form.setOriginProvince(cattle.getOriginProvince());
        form.setOriginCity(cattle.getOriginCity());
        form.setSupplierId(cattle.getSupplier() == null ? null : cattle.getSupplier().getId());
        form.setTransportBatchId(cattle.getTransportBatch() == null ? null : cattle.getTransportBatch().getId());
        form.setSex(cattle.getSex());
        form.setAgeMonths(cattle.getAgeMonths());
        form.setArrivalWeight(cattle.getArrivalWeight());
        form.setPurchasePrice(cattle.getPurchasePrice());
        form.setArrivalTime(cattle.getArrivalTime());
        form.setQuarantineNo(cattle.getQuarantineNo());
        form.setPenId(cattle.getPen() == null ? null : cattle.getPen().getId());
        form.setIntendedUse(cattle.getIntendedUse());
        form.setRemarks(cattle.getRemarks());

        model.addAttribute("form", form);
        model.addAttribute("mode", "edit");
        model.addAttribute("cattleId", id);
        model.addAttribute("active", "cattle");
        addOptions(model);
        return "cattle/form";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id,
                         @Valid @ModelAttribute("form") CattleForm form,
                         BindingResult bindingResult,
                         Model model,
                         RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("mode", "edit");
            model.addAttribute("cattleId", id);
            model.addAttribute("active", "cattle");
            addOptions(model);
            return "cattle/form";
        }
        try {
            cattleService.update(id, form);
            redirectAttributes.addFlashAttribute("successMessage", "黄牛档案已更新");
            return "redirect:/cattle/" + id;
        } catch (RuntimeException ex) {
            model.addAttribute("mode", "edit");
            model.addAttribute("cattleId", id);
            model.addAttribute("active", "cattle");
            model.addAttribute("errorMessage", ex.getMessage());
            addOptions(model);
            return "cattle/form";
        }
    }

    // ------------------------------------------------------------------ 操作

    @PostMapping("/{id}/status")
    public String changeStatus(@PathVariable Long id,
                               @RequestParam CattleStatus targetStatus,
                               @RequestParam(required = false) String reason,
                               @RequestParam(required = false, defaultValue = "经营者") String operator,
                               RedirectAttributes redirectAttributes) {
        Cattle cattle = cattleStatusService.changeStatus(id, targetStatus, reason, operator);
        redirectAttributes.addFlashAttribute("successMessage",
                "黄牛 " + cattle.getCattleNo() + " 状态已变更为「" + targetStatus.getLabel() + "」");
        return "redirect:/cattle/" + id;
    }

    @PostMapping("/{id}/pen")
    public String assignPen(@PathVariable Long id,
                            @RequestParam(required = false) Long penId,
                            RedirectAttributes redirectAttributes) {
        Cattle cattle = penService.assignPen(id, penId, null);
        redirectAttributes.addFlashAttribute("successMessage",
                penId == null ? "已释放 " + cattle.getCattleNo() + " 的栏舍占用"
                        : "已将 " + cattle.getCattleNo() + " 分配到栏舍 " + cattle.getPen().getPenNo());
        return "redirect:/cattle/" + id;
    }

    private void addOptions(Model model) {
        model.addAttribute("suppliers", referenceDataService.suppliers());
        model.addAttribute("batches", referenceDataService.batches());
        model.addAttribute("pens", referenceDataService.enabledPens());
        model.addAttribute("penViews", penService.listPenViews());
        model.addAttribute("provinces", referenceDataService.provinces());
        model.addAttribute("breeds", referenceDataService.breeds());
        model.addAttribute("statuses", referenceDataService.statuses());
        model.addAttribute("sexes", com.chmsts.enums.CattleSex.values());
        model.addAttribute("intendedUses", com.chmsts.enums.IntendedUse.values());
    }
}
