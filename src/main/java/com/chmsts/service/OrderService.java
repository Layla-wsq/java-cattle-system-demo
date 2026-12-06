package com.chmsts.service;

import com.chmsts.dto.OrderForm;
import com.chmsts.dto.OrderItemRow;
import com.chmsts.entity.Merchant;
import com.chmsts.entity.SupplyOrder;
import com.chmsts.entity.SupplyOrderItem;
import com.chmsts.enums.MeatCut;
import com.chmsts.enums.OrderStatus;
import com.chmsts.exception.BusinessException;
import com.chmsts.exception.ResourceNotFoundException;
import com.chmsts.repository.MeatBatchRepository;
import com.chmsts.repository.MerchantRepository;
import com.chmsts.repository.SupplyOrderItemRepository;
import com.chmsts.repository.SupplyOrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 餐饮商户与供货订单。
 */
@Service
public class OrderService {

    private final MerchantRepository merchantRepository;
    private final SupplyOrderRepository supplyOrderRepository;
    private final SupplyOrderItemRepository orderItemRepository;
    private final MeatBatchRepository meatBatchRepository;
    private final CodeService codeService;

    public OrderService(MerchantRepository merchantRepository,
                        SupplyOrderRepository supplyOrderRepository,
                        SupplyOrderItemRepository orderItemRepository,
                        MeatBatchRepository meatBatchRepository,
                        CodeService codeService) {
        this.merchantRepository = merchantRepository;
        this.supplyOrderRepository = supplyOrderRepository;
        this.orderItemRepository = orderItemRepository;
        this.meatBatchRepository = meatBatchRepository;
        this.codeService = codeService;
    }

    // ------------------------------------------------------------------ 商户

    @Transactional(readOnly = true)
    public List<Merchant> merchants() {
        return merchantRepository.findAllByOrderByCodeAsc();
    }

    @Transactional(readOnly = true)
    public Merchant requireMerchant(Long id) {
        return merchantRepository.findById(id).orElseThrow(() -> ResourceNotFoundException.of("商户", id));
    }

    // ------------------------------------------------------------------ 订单

    @Transactional(readOnly = true)
    public List<SupplyOrder> orders() {
        return supplyOrderRepository.findAllByOrderByOrderTimeDescIdDesc();
    }

    @Transactional(readOnly = true)
    public SupplyOrder requireOrder(Long id) {
        return supplyOrderRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("订单", id));
    }

    @Transactional(readOnly = true)
    public List<SupplyOrderItem> items(Long orderId) {
        return orderItemRepository.findByOrderIdOrderByIdAsc(orderId);
    }

    @Transactional(readOnly = true)
    public List<SupplyOrder> openOrders() {
        return supplyOrderRepository.findAllByOrderByOrderTimeDescIdDesc().stream()
                .filter(o -> o.getStatus() == OrderStatus.CREATED || o.getStatus() == OrderStatus.CONFIRMED)
                .toList();
    }

    @Transactional
    public SupplyOrder create(OrderForm form) {
        Merchant merchant = requireMerchant(form.getMerchantId());
        LocalDateTime now = LocalDateTime.now();
        if (form.getRequiredTime() == null) {
            throw new BusinessException("请填写要求送达时间");
        }
        List<OrderItemRow> rows = form.getItems() == null ? List.of() : form.getItems().stream()
                .filter(OrderItemRow::hasDemand).toList();
        if (rows.isEmpty()) {
            throw new BusinessException("订单至少需要一条有需求重量的明细");
        }
        SupplyOrder order = new SupplyOrder();
        order.setOrderNo(codeService.nextOrderNo());
        order.setMerchant(merchant);
        order.setOrderTime(now);
        order.setRequiredTime(form.getRequiredTime());
        order.setStatus(OrderStatus.CREATED);
        order.setTotalAmount(BigDecimal.ZERO);
        order.setNote(form.getNote());
        SupplyOrder saved = supplyOrderRepository.save(order);

        for (OrderItemRow row : rows) {
            SupplyOrderItem item = new SupplyOrderItem();
            item.setOrder(saved);
            item.setCutType(row.getCutType());
            item.setDemandWeight(row.getDemandWeight().setScale(2, RoundingMode.HALF_UP));
            orderItemRepository.save(item);
        }
        return saved;
    }

    @Transactional
    public SupplyOrder confirm(Long orderId) {
        SupplyOrder order = requireOrder(orderId);
        if (order.getStatus() != OrderStatus.CREATED) {
            throw new BusinessException("只有「已创建」的订单可以确认，当前状态：" + order.getStatus().getLabel());
        }
        order.setStatus(OrderStatus.CONFIRMED);
        return supplyOrderRepository.save(order);
    }

    @Transactional
    public SupplyOrder cancel(Long orderId, String reason) {
        SupplyOrder order = requireOrder(orderId);
        if (order.getStatus() == OrderStatus.FULFILLED) {
            throw new BusinessException("已履约的订单不能取消");
        }
        order.setStatus(OrderStatus.CANCELLED);
        order.setNote((order.getNote() == null ? "" : order.getNote() + "；")
                + "取消原因：" + (reason == null || reason.isBlank() ? "商户调整" : reason));
        return supplyOrderRepository.save(order);
    }

    /** 为某个商户的某部位寻找尚未满足的订单明细（用于自动关联订单履约） */
    @Transactional(readOnly = true)
    public Optional<SupplyOrderItem> findOpenItem(Long merchantId, MeatCut cut) {
        if (merchantId == null || cut == null) {
            return Optional.empty();
        }
        return supplyOrderRepository.findByMerchantIdOrderByOrderTimeDesc(merchantId).stream()
                .filter(o -> o.getStatus() == OrderStatus.CREATED || o.getStatus() == OrderStatus.CONFIRMED)
                .flatMap(o -> orderItemRepository.findByOrderIdOrderByIdAsc(o.getId()).stream())
                .filter(i -> i.getCutType() == cut)
                .findFirst();
    }

    /** 重新计算订单金额（已分配肉品按 重量 × 单价 累计） */
    @Transactional
    public void recalculate(Long orderId) {
        SupplyOrder order = requireOrder(orderId);
        BigDecimal total = orderItemRepository.sumFulfilledAmount(orderId);
        order.setTotalAmount(total == null ? BigDecimal.ZERO : total.setScale(2, RoundingMode.HALF_UP));
        supplyOrderRepository.save(order);
    }

    @Transactional(readOnly = true)
    public BigDecimal fulfilledWeight(Long orderId) {
        BigDecimal sum = meatBatchRepository.sumWeightByOrder(orderId);
        return sum == null ? BigDecimal.ZERO : sum;
    }

    @Transactional(readOnly = true)
    public long merchantOrderCount(Long merchantId) {
        return supplyOrderRepository.findByMerchantIdOrderByOrderTimeDesc(merchantId).size();
    }
}
