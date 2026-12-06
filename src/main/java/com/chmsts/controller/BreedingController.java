package com.chmsts.controller;

import com.chmsts.dto.BreedingForm;
import com.chmsts.entity.Cattle;
import com.chmsts.entity.BreedingRecord;
import com.chmsts.service.BreedingService;
import com.chmsts.service.CattleService;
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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 留种管理（V0.1 仅登记经营决策）。 */
@Controller
@RequestMapping("/breeding")
public class BreedingController {

    private final BreedingService breedingService;
    private final CattleService cattleService;

    public BreedingController(BreedingService breedingService, CattleService cattleService) {
        this.breedingService = breedingService;
        this.cattleService = cattleService;
    }

    @GetMapping
    public String index(Model model) {
        List<BreedingRecord> records = breedingService.findAll();
        Map<Long, String> statusByCattle = new HashMap<>();
        for (Cattle cattle : cattleService.findAllAlive()) {
            statusByCattle.put(cattle.getId(), cattle.getStatus().getLabel());
        }
        model.addAttribute("records", records);
        model.addAttribute("candidates", breedingService.candidates());
        model.addAttribute("breedingCattle", breedingService.currentBreedingCattle());
        model.addAttribute("statusByCattle", statusByCattle);
        if (!model.containsAttribute("form")) {
            model.addAttribute("form", new BreedingForm());
        }
        model.addAttribute("active", "breeding");
        return "breeding/index";
    }

    @PostMapping
    public String register(@Valid @ModelAttribute("form") BreedingForm form,
                           BindingResult bindingResult,
                           RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    bindingResult.getAllErrors().get(0).getDefaultMessage());
            return "redirect:/breeding";
        }
        try {
            BreedingRecord record = breedingService.register(form);
            redirectAttributes.addFlashAttribute("successMessage",
                    "已登记留种决定：" + record.getCattle().getCattleNo());
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/breeding";
    }

    @PostMapping("/{cattleId}/release")
    public String release(@PathVariable Long cattleId,
                          @RequestParam(required = false) String reason,
                          RedirectAttributes redirectAttributes) {
        Cattle cattle = breedingService.release(cattleId, reason);
        redirectAttributes.addFlashAttribute("successMessage",
                "黄牛 " + cattle.getCattleNo() + " 已取消留种，恢复在栏蓄养");
        return "redirect:/breeding";
    }
}
