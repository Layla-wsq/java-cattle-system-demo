package com.chmsts.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 新建商户订单 */
@Getter
@Setter
@NoArgsConstructor
public class OrderForm {

    @NotNull(message = "请选择商户")
    private Long merchantId;

    @NotNull(message = "请填写要求送达时间")
    @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
    private LocalDateTime requiredTime;

    @Size(max = 255)
    private String note;

    private List<OrderItemRow> items = new ArrayList<>();
}
