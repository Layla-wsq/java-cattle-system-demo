package com.chmsts.controller;

import com.chmsts.dto.DeliveryView;
import com.chmsts.entity.DeliveryRecord;
import com.chmsts.entity.MeatBatch;
import com.chmsts.enums.FreshnessLevel;
import com.chmsts.service.DeliveryService;
import com.chmsts.service.FreshnessService;
import com.chmsts.service.ReferenceDataService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 配送管理：出库配送、签收、上桌登记，以及鲜度时效预警视图。 */
@Controller
@RequestMapping("/delivery")
public class DeliveryController {

    private final DeliveryService deliveryService;
    private final ReferenceDataService referenceDataService;

    public DeliveryController(DeliveryService deliveryService, ReferenceDataService referenceDataService) {
        this.deliveryService = deliveryService;
        this.referenceDataService = referenceDataService;
    }

    @GetMapping
    public String list(@RequestParam(required = false) String filter, Model model) {
        List<DeliveryView> views = new ArrayList<>();
        for (DeliveryRecord delivery : deliveryService.findAll()) {
            views.add(new DeliveryView(delivery, deliveryService.freshnessOf(delivery)));
        }
        List<DeliveryView> filtered = views;
        if ("near".equals(filter)) {
            filtered = views.stream()
                    .filter(v -> v.getFreshness().level() == FreshnessLevel.NEAR_LIMIT).toList();
        } else if ("overdue".equals(filter)) {
            filtered = views.stream()
                    .filter(v -> v.getFreshness().level() == FreshnessLevel.AT_LIMIT
                            || v.getFreshness().level() == FreshnessLevel.OVERDUE).toList();
        }

        model.addAttribute("deliveries", filtered);
        model.addAttribute("allCount", views.size());
        model.addAttribute("filter", filter);
        model.addAttribute("pendingOutbound", deliveryService.pendingOutbound());
        model.addAttribute("merchants", referenceDataService.merchants());
        model.addAttribute("now", LocalDateTime.now().withSecond(0).withNano(0));
        model.addAttribute("active", "delivery");
        return "delivery/list";
    }

    @PostMapping("/dispatch")
    public String dispatch(@RequestParam Long meatBatchId,
                           @RequestParam(required = false) Long merchantId,
                           @RequestParam(required = false)
                           @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm") LocalDateTime dispatchTime,
                           @RequestParam(required = false) String receiverName,
                           RedirectAttributes redirectAttributes) {
        try {
            DeliveryRecord delivery = deliveryService.dispatch(meatBatchId, merchantId, dispatchTime, receiverName);
            redirectAttributes.addFlashAttribute("successMessage",
                    "已出库配送：" + delivery.getDeliveryNo() + " → " + delivery.getMerchant().getName());
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/delivery";
    }

    @PostMapping("/{id}/sign")
    public String sign(@PathVariable Long id,
                       @RequestParam(required = false)
                       @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm") LocalDateTime signedTime,
                       @RequestParam(required = false) String receiverName,
                       RedirectAttributes redirectAttributes) {
        try {
            DeliveryRecord delivery = deliveryService.sign(id, signedTime, receiverName);
            redirectAttributes.addFlashAttribute("successMessage",
                    "商户已签收：" + delivery.getDeliveryNo()
                            + "（屠宰至签收 " + deliveryService.freshnessOf(delivery).toSignedMinutes() + " 分钟）");
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/delivery";
    }

    @PostMapping("/{id}/serve")
    public String serve(@PathVariable Long id,
                        @RequestParam(required = false)
                        @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm") LocalDateTime servedTime,
                        RedirectAttributes redirectAttributes) {
        try {
            DeliveryRecord delivery = deliveryService.serve(id, servedTime);
            redirectAttributes.addFlashAttribute("successMessage",
                    "已登记上桌：" + delivery.getDeliveryNo());
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/delivery";
    }
}
