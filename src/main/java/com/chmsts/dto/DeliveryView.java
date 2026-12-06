package com.chmsts.dto;

import com.chmsts.entity.DeliveryRecord;
import com.chmsts.service.FreshnessService;
import lombok.AllArgsConstructor;
import lombok.Getter;

/** 配送列表视图行 */
@Getter
@AllArgsConstructor
public class DeliveryView {

    private final DeliveryRecord delivery;
    private final FreshnessService.FreshnessView freshness;
}
