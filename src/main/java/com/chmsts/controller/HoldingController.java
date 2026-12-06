package com.chmsts.controller;

import com.chmsts.dto.HealthRecordForm;
import com.chmsts.dto.HoldingRecordForm;
import com.chmsts.dto.WeightRecordForm;
import com.chmsts.entity.Cattle;
import com.chmsts.enums.CattleStatus;
import com.chmsts.enums.HealthRecordType;
import com.chmsts.enums.WeightSource;
import com.chmsts.service.CattleService;
import com.chmsts.service.HoldingService;
import com.chmsts.service.PenService;
import com.chmsts.service.ReferenceDataService;
import jakarta.validation.Valid;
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

import java.math.BigDecimal;
import java.util.List;

/**
 * 蓄养管理（系统核心模块）：栏舍占用、每日饲喂、健康观察、体重、隔离登记、转栏、成本。
 */
@Controller
@RequestMapping("/holding")
public class HoldingController {

    private final HoldingService holdingService;
    private final CattleService cattleService;
    private final PenService penService;
    private final ReferenceDataService referenceDataService;

    public HoldingController(HoldingService holdingService,
                             CattleService cattleService,
                             PenService penService,
                             ReferenceDataService referenceDataService) {
        this.holdingService = holdingService;
        this.cattleService = cattleService;
        this.penService = penService;
        this.referenceDataService = referenceDataService;
    }

    @GetMapping
    public String index(Model model) {
        model.addAttribute("penViews", holdingService.penViews());
        model.addAttribute("aliveCattle", referenceDataService.aliveCattle());
        model.addAttribute("quarantined", cattleService.findByStatus(CattleStatus.QUARANTINED));
        model.addAttribute("pending", cattleService.findByStatus(CattleStatus.PENDING_SLAUGHTER));
        model.addAttribute("pens", referenceDataService.enabledPens());

        if (!model.containsAttribute("feedingForm")) {
            HoldingRecordForm form = new HoldingRecordForm();
            form.setFeedCost(new BigDecimal("32.00"));
            form.setCareCost(new BigDecimal("10.00"));
            model.addAttribute("feedingForm", form);
        }
        if (!model.containsAttribute("healthForm")) {
            model.addAttribute("healthForm", new HealthRecordForm());
        }
        if (!model.containsAttribute("weightForm")) {
            model.addAttribute("weightForm", new WeightRecordForm());
        }
        model.addAttribute("healthTypes", HealthRecordType.values());
        model.addAttribute("weightSources", WeightSource.values());
        model.addAttribute("active", "holding");
        return "holding/index";
    }

    @GetMapping("/cattle/{id}")
    public String cattleDetail(@PathVariable Long id, Model model) {
        Cattle cattle = cattleService.require(id);
        model.addAttribute("cattle", cattle);
        model.addAttribute("summary", cattleService.holdingSummary(cattle));
        model.addAttribute("feedingRecords", holdingService.feedingRecords(id));
        model.addAttribute("healthRecords", holdingService.healthRecords(id));
        model.addAttribute("weightRecords", holdingService.weightRecords(id));
        model.addAttribute("pens", referenceDataService.enabledPens());
        model.addAttribute("healthTypes", HealthRecordType.values());
        model.addAttribute("weightSources", WeightSource.values());
        if (!model.containsAttribute("feedingForm")) {
            HoldingRecordForm form = new HoldingRecordForm();
            form.setCattleId(id);
            form.setFeedCost(new BigDecimal("32.00"));
            form.setCareCost(new BigDecimal("10.00"));
            model.addAttribute("feedingForm", form);
        }
        if (!model.containsAttribute("healthForm")) {
            HealthRecordForm form = new HealthRecordForm();
            form.setCattleId(id);
            model.addAttribute("healthForm", form);
        }
        if (!model.containsAttribute("weightForm")) {
            WeightRecordForm form = new WeightRecordForm();
            form.setCattleId(id);
            form.setWeightKg(cattle.getCurrentWeight());
            model.addAttribute("weightForm", form);
        }
        model.addAttribute("active", "holding");
        return "holding/cattle";
    }

    @GetMapping("/quarantine")
    public String quarantine(Model model) {
        model.addAttribute("quarantined", cattleService.findByStatus(CattleStatus.QUARANTINED));
        model.addAttribute("active", "holding");
        return "holding/quarantine";
    }

    // ------------------------------------------------------------------ 写入

    @PostMapping("/feeding")
    public String addFeeding(@Valid @ModelAttribute("feedingForm") HoldingRecordForm form,
                             BindingResult bindingResult,
                             RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMessage", firstError(bindingResult));
            return "redirect:" + backTo(form.getCattleId());
        }
        holdingService.addFeeding(form);
        redirectAttributes.addFlashAttribute("successMessage", "已登记 " + form.getRecordDate() + " 的饲喂记录");
        return "redirect:" + backTo(form.getCattleId());
    }

    @PostMapping("/health")
    public String addHealth(@Valid @ModelAttribute("healthForm") HealthRecordForm form,
                            BindingResult bindingResult,
                            RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMessage", firstError(bindingResult));
            return "redirect:" + backTo(form.getCattleId());
        }
        holdingService.addHealth(form);
        redirectAttributes.addFlashAttribute("successMessage", "已登记健康观察记录");
        return "redirect:" + backTo(form.getCattleId());
    }

    @PostMapping("/weight")
    public String addWeight(@Valid @ModelAttribute("weightForm") WeightRecordForm form,
                            BindingResult bindingResult,
                            RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMessage", firstError(bindingResult));
            return "redirect:" + backTo(form.getCattleId());
        }
        holdingService.addWeight(form);
        redirectAttributes.addFlashAttribute("successMessage", "已登记体重记录，当前体重已同步更新");
        return "redirect:" + backTo(form.getCattleId());
    }

    @PostMapping("/{id}/transfer")
    public String transfer(@PathVariable Long id,
                           @RequestParam Long penId,
                           @RequestParam(required = false) String note,
                           RedirectAttributes redirectAttributes) {
        Cattle cattle = penService.transfer(id, penId, note);
        redirectAttributes.addFlashAttribute("successMessage",
                "已转栏至 " + cattle.getPen().getPenNo());
        return "redirect:/holding/cattle/" + id;
    }

    @PostMapping("/{id}/quarantine")
    public String quarantine(@PathVariable Long id,
                             @RequestParam String reason,
                             @RequestParam(required = false, defaultValue = "蓄养员") String operator,
                             RedirectAttributes redirectAttributes) {
        Cattle cattle = holdingService.registerQuarantine(id, reason, operator);
        redirectAttributes.addFlashAttribute("successMessage",
                "黄牛 " + cattle.getCattleNo() + " 已转入隔离观察");
        return "redirect:/holding/cattle/" + id;
    }

    private String backTo(Long cattleId) {
        return cattleId == null ? "/holding" : "/holding/cattle/" + cattleId;
    }

    private String firstError(BindingResult bindingResult) {
        return bindingResult.getAllErrors().isEmpty()
                ? "表单校验失败"
                : bindingResult.getAllErrors().get(0).getDefaultMessage();
    }
}
