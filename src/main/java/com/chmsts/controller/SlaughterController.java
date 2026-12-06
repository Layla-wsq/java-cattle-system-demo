package com.chmsts.controller;

import com.chmsts.dto.AnteMortemForm;
import com.chmsts.dto.SlaughterCompleteForm;
import com.chmsts.dto.SlaughterPlanForm;
import com.chmsts.entity.Cattle;
import com.chmsts.entity.SlaughterRecord;
import com.chmsts.service.MeatService;
import com.chmsts.service.OrderService;
import com.chmsts.service.SlaughterService;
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
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

/** 屠宰计划与屠宰登记。 */
@Controller
@RequestMapping("/slaughter")
public class SlaughterController {

    private final SlaughterService slaughterService;
    private final MeatService meatService;
    private final OrderService orderService;

    public SlaughterController(SlaughterService slaughterService,
                               MeatService meatService,
                               OrderService orderService) {
        this.slaughterService = slaughterService;
        this.meatService = meatService;
        this.orderService = orderService;
    }

    @GetMapping
    public String list(Model model) {
        List<SlaughterRecord> records = slaughterService.findAll();
        model.addAttribute("records", records);
        model.addAttribute("pendingCattle", slaughterService.pendingCattle());
        model.addAttribute("pendingCount", records.stream()
                .filter(r -> !r.getStatus().isFinished()).count());
        model.addAttribute("active", "slaughter");
        return "slaughter/list";
    }

    /** 兼容首页待办跳转 */
    @GetMapping("/plans")
    public String plans() {
        return "redirect:/slaughter";
    }

    @GetMapping("/plan/new")
    public String planForm(@RequestParam(required = false) Long cattleId, Model model) {
        SlaughterPlanForm form = new SlaughterPlanForm();
        // 默认半小时后，既符合"当天排期"的直觉，也让检查/屠宰能立即接着做
        form.setPlanTime(LocalDateTime.now().plusMinutes(30).withSecond(0).withNano(0));
        form.setCattleId(cattleId);
        model.addAttribute("form", form);
        model.addAttribute("pendingCattle", slaughterService.pendingCattle());
        model.addAttribute("openOrders", orderService.openOrders());
        model.addAttribute("active", "slaughter");
        return "slaughter/plan-form";
    }

    @PostMapping("/plan")
    public String createPlan(@Valid @ModelAttribute("form") SlaughterPlanForm form,
                             BindingResult bindingResult,
                             Model model,
                             RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("pendingCattle", slaughterService.pendingCattle());
            model.addAttribute("openOrders", orderService.openOrders());
            model.addAttribute("active", "slaughter");
            return "slaughter/plan-form";
        }
        try {
            SlaughterRecord record = slaughterService.createPlan(form);
            redirectAttributes.addFlashAttribute("successMessage",
                    "屠宰计划 " + record.getRecordNo() + " 已创建");
            return "redirect:/slaughter/" + record.getId();
        } catch (RuntimeException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("pendingCattle", slaughterService.pendingCattle());
            model.addAttribute("openOrders", orderService.openOrders());
            model.addAttribute("active", "slaughter");
            return "slaughter/plan-form";
        }
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model) {
        SlaughterRecord record = slaughterService.require(id);
        AnteMortemForm anteForm = new AnteMortemForm();
        anteForm.setRecordId(id);
        SlaughterCompleteForm completeForm = new SlaughterCompleteForm();
        completeForm.setRecordId(id);
        Cattle cattle = record.getCattle();
        if (cattle.getCurrentWeight() != null) {
            completeForm.setCarcassWeight(cattle.getCurrentWeight()
                    .multiply(new BigDecimal("0.55")).setScale(2, RoundingMode.HALF_UP));
        }
        model.addAttribute("record", record);
        model.addAttribute("cattle", cattle);
        model.addAttribute("anteForm", anteForm);
        model.addAttribute("completeForm", completeForm);
        model.addAttribute("meatBatches", meatService.findBySlaughter(id));
        model.addAttribute("remaining", meatService.remainingWeight(record));
        model.addAttribute("active", "slaughter");
        return "slaughter/detail";
    }

    @PostMapping("/{id}/ante-mortem")
    public String anteMortem(@PathVariable Long id,
                             @Valid @ModelAttribute("anteForm") AnteMortemForm form,
                             BindingResult bindingResult,
                             RedirectAttributes redirectAttributes) {
        form.setRecordId(id);
        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    bindingResult.getAllErrors().get(0).getDefaultMessage());
            return "redirect:/slaughter/" + id;
        }
        try {
            slaughterService.recordAnteMortem(form);
            redirectAttributes.addFlashAttribute("successMessage", "宰前检查已登记，可以确认屠宰");
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/slaughter/" + id;
    }

    @PostMapping("/{id}/complete")
    public String complete(@PathVariable Long id,
                           @Valid @ModelAttribute("completeForm") SlaughterCompleteForm form,
                           BindingResult bindingResult,
                           RedirectAttributes redirectAttributes) {
        form.setRecordId(id);
        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    bindingResult.getAllErrors().get(0).getDefaultMessage());
            return "redirect:/slaughter/" + id;
        }
        try {
            SlaughterRecord record = slaughterService.complete(form);
            redirectAttributes.addFlashAttribute("successMessage",
                    "屠宰登记完成：" + record.getRecordNo() + "，黄牛已转为已屠宰并释放栏舍");
            return "redirect:/meat/split/" + record.getId();
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/slaughter/" + id;
        }
    }

    @PostMapping("/{id}/cancel")
    public String cancel(@PathVariable Long id,
                         @RequestParam(required = false) String reason,
                         RedirectAttributes redirectAttributes) {
        try {
            slaughterService.cancel(id, reason);
            redirectAttributes.addFlashAttribute("successMessage", "屠宰计划已取消");
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/slaughter/" + id;
    }
}
