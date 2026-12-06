package com.chmsts.controller;

import com.chmsts.dto.MeatSplitForm;
import com.chmsts.dto.MeatSplitRow;
import com.chmsts.entity.MeatBatch;
import com.chmsts.entity.SlaughterRecord;
import com.chmsts.enums.MeatCut;
import com.chmsts.enums.MeatStatus;
import com.chmsts.service.DeliveryService;
import com.chmsts.service.FreshnessService;
import com.chmsts.service.MeatService;
import com.chmsts.service.ReferenceDataService;
import com.chmsts.service.SlaughterService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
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

/** 肉品分割与批次管理。 */
@Controller
@RequestMapping("/meat")
public class MeatController {

    private final MeatService meatService;
    private final SlaughterService slaughterService;
    private final DeliveryService deliveryService;
    private final ReferenceDataService referenceDataService;

    public MeatController(MeatService meatService,
                          SlaughterService slaughterService,
                          DeliveryService deliveryService,
                          ReferenceDataService referenceDataService) {
        this.meatService = meatService;
        this.slaughterService = slaughterService;
        this.deliveryService = deliveryService;
        this.referenceDataService = referenceDataService;
    }

    @GetMapping
    public String list(@RequestParam(required = false) MeatStatus status,
                       @RequestParam(required = false) MeatCut cut,
                       Model model) {
        List<MeatBatch> batches = meatService.findAll();
        Map<Long, FreshnessService.FreshnessView> freshness = new HashMap<>();
        for (MeatBatch batch : batches) {
            freshness.put(batch.getId(), deliveryService.freshnessOfBatch(batch));
        }
        List<MeatBatch> filtered = batches.stream()
                .filter(b -> status == null || b.getStatus() == status)
                .filter(b -> cut == null || b.getCutType() == cut)
                .toList();

        model.addAttribute("batches", filtered);
        model.addAttribute("totalCount", batches.size());
        model.addAttribute("freshness", freshness);
        model.addAttribute("statusFilter", status);
        model.addAttribute("cutFilter", cut);
        model.addAttribute("meatStatuses", referenceDataService.meatStatuses());
        model.addAttribute("cuts", referenceDataService.cuts());
        model.addAttribute("merchants", referenceDataService.merchants());
        model.addAttribute("splittable", meatService.splittableRecords());
        model.addAttribute("active", "meat");
        return "meat/list";
    }

    @GetMapping("/split/{slaughterId}")
    public String splitForm(@PathVariable Long slaughterId, Model model) {
        SlaughterRecord record = slaughterService.require(slaughterId);
        MeatSplitForm form = new MeatSplitForm();
        form.setSlaughterRecordId(slaughterId);
        List<MeatSplitRow> rows = new ArrayList<>();
        for (MeatCut cut : MeatCut.values()) {
            rows.add(new MeatSplitRow(cut));
        }
        form.setRows(rows);
        model.addAttribute("form", form);
        model.addAttribute("record", record);
        model.addAttribute("remaining", meatService.remainingWeight(record));
        model.addAttribute("merchants", referenceDataService.merchants());
        model.addAttribute("existing", meatService.findBySlaughter(slaughterId));
        model.addAttribute("active", "meat");
        return "meat/split";
    }

    @PostMapping("/split")
    public String split(@ModelAttribute("form") MeatSplitForm form,
                        RedirectAttributes redirectAttributes) {
        try {
            List<MeatBatch> created = meatService.split(form);
            redirectAttributes.addFlashAttribute("successMessage",
                    "已生成 " + created.size() + " 个肉品批次");
            return "redirect:/slaughter/" + form.getSlaughterRecordId();
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/meat/split/" + form.getSlaughterRecordId();
        }
    }

    @PostMapping("/{id}/merchant")
    public String assignMerchant(@PathVariable Long id,
                                 @RequestParam(required = false) Long merchantId,
                                 RedirectAttributes redirectAttributes) {
        try {
            MeatBatch batch = meatService.assignMerchant(id, merchantId);
            redirectAttributes.addFlashAttribute("successMessage",
                    batch.getMerchant() == null
                            ? "已清除肉品批次 " + batch.getBatchNo() + " 的供货商户"
                            : "已将 " + batch.getBatchNo() + " 分配给 " + batch.getMerchant().getName());
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/meat";
    }
}
