package com.chmsts.controller;

import com.chmsts.dto.OrderForm;
import com.chmsts.dto.OrderItemRow;
import com.chmsts.entity.DeliveryRecord;
import com.chmsts.entity.MeatBatch;
import com.chmsts.entity.Merchant;
import com.chmsts.entity.SupplyOrder;
import com.chmsts.entity.SupplyOrderItem;
import com.chmsts.enums.MeatCut;
import com.chmsts.exception.ResourceNotFoundException;
import com.chmsts.repository.MerchantRepository;
import com.chmsts.service.DeliveryService;
import com.chmsts.service.FreshnessService;
import com.chmsts.service.MeatService;
import com.chmsts.service.OrderService;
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

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 餐饮商户与供货订单。 */
@Controller
@RequestMapping("/merchants")
public class MerchantController {

    private final OrderService orderService;
    private final MeatService meatService;
    private final DeliveryService deliveryService;
    private final MerchantRepository merchantRepository;

    public MerchantController(OrderService orderService,
                              MeatService meatService,
                              DeliveryService deliveryService,
                              MerchantRepository merchantRepository) {
        this.orderService = orderService;
        this.meatService = meatService;
        this.deliveryService = deliveryService;
        this.merchantRepository = merchantRepository;
    }

    @GetMapping
    public String list(Model model) {
        List<Merchant> merchants = orderService.merchants();
        List<SupplyOrder> orders = orderService.orders();
        Map<Long, List<SupplyOrderItem>> itemsByOrder = new HashMap<>();
        for (SupplyOrder order : orders) {
            itemsByOrder.put(order.getId(), orderService.items(order.getId()));
        }
        Map<Long, Long> orderCountByMerchant = new HashMap<>();
        for (SupplyOrder order : orders) {
            orderCountByMerchant.merge(order.getMerchant().getId(), 1L, Long::sum);
        }
        model.addAttribute("merchants", merchants);
        model.addAttribute("orders", orders);
        model.addAttribute("itemsByOrder", itemsByOrder);
        model.addAttribute("orderCountByMerchant", orderCountByMerchant);
        model.addAttribute("active", "merchant");
        return "merchant/list";
    }

    @GetMapping("/orders/new")
    public String orderForm(Model model) {
        OrderForm form = new OrderForm();
        form.setRequiredTime(LocalDateTime.now().plusHours(4).withMinute(0).withSecond(0).withNano(0));
        List<OrderItemRow> rows = new ArrayList<>();
        for (MeatCut cut : MeatCut.values()) {
            rows.add(new OrderItemRow(cut));
        }
        form.setItems(rows);
        model.addAttribute("form", form);
        model.addAttribute("merchants", orderService.merchants());
        model.addAttribute("active", "merchant");
        return "merchant/order-form";
    }

    @PostMapping("/orders")
    public String createOrder(@Valid @ModelAttribute("form") OrderForm form,
                              BindingResult bindingResult,
                              Model model,
                              RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("merchants", orderService.merchants());
            model.addAttribute("active", "merchant");
            model.addAttribute("errorMessage", bindingResult.getAllErrors().get(0).getDefaultMessage());
            return "merchant/order-form";
        }
        try {
            SupplyOrder order = orderService.create(form);
            redirectAttributes.addFlashAttribute("successMessage", "订单 " + order.getOrderNo() + " 已创建");
            return "redirect:/merchants";
        } catch (RuntimeException ex) {
            model.addAttribute("merchants", orderService.merchants());
            model.addAttribute("active", "merchant");
            model.addAttribute("errorMessage", ex.getMessage());
            return "merchant/order-form";
        }
    }

    @PostMapping("/orders/{id}/confirm")
    public String confirm(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            SupplyOrder order = orderService.confirm(id);
            redirectAttributes.addFlashAttribute("successMessage", "订单 " + order.getOrderNo() + " 已确认");
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/merchants";
    }

    @PostMapping("/orders/{id}/cancel")
    public String cancel(@PathVariable Long id,
                         @RequestParam(required = false) String reason,
                         RedirectAttributes redirectAttributes) {
        try {
            SupplyOrder order = orderService.cancel(id, reason);
            redirectAttributes.addFlashAttribute("successMessage", "订单 " + order.getOrderNo() + " 已取消");
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/merchants";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model) {
        Merchant merchant = merchantRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("商户", id));
        List<SupplyOrder> orders = merchantRepository.findById(id)
                .map(m -> orderService.orders().stream()
                        .filter(o -> o.getMerchant().getId().equals(m.getId())).toList())
                .orElse(List.of());
        Map<Long, List<SupplyOrderItem>> itemsByOrder = new HashMap<>();
        for (SupplyOrder order : orders) {
            itemsByOrder.put(order.getId(), orderService.items(order.getId()));
        }
        List<MeatBatch> batches = meatService.findAll().stream()
                .filter(b -> b.getMerchant() != null && b.getMerchant().getId().equals(id))
                .toList();
        Map<Long, DeliveryRecord> deliveryByBatch = new HashMap<>();
        Map<Long, FreshnessService.FreshnessView> freshness = new HashMap<>();
        for (MeatBatch batch : batches) {
            DeliveryRecord delivery = deliveryService.findByMeatBatch(batch.getId());
            if (delivery != null) {
                deliveryByBatch.put(batch.getId(), delivery);
                freshness.put(batch.getId(), deliveryService.freshnessOf(delivery));
            }
        }
        model.addAttribute("merchant", merchant);
        model.addAttribute("orders", orders);
        model.addAttribute("itemsByOrder", itemsByOrder);
        model.addAttribute("batches", batches);
        model.addAttribute("deliveryByBatch", deliveryByBatch);
        model.addAttribute("freshness", freshness);
        model.addAttribute("active", "merchant");
        return "merchant/detail";
    }
}
