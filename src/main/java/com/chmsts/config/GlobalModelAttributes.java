package com.chmsts.config;

import com.chmsts.service.ConfigService;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * 所有页面共用的模型属性（时效阈值等），避免每个 Controller 重复添加。
 */
@ControllerAdvice
public class GlobalModelAttributes {

    private final ConfigService configService;

    public GlobalModelAttributes(ConfigService configService) {
        this.configService = configService;
    }

    @ModelAttribute("freshnessLimit")
    public int freshnessLimit() {
        return configService.freshnessLimitMinutes();
    }

    @ModelAttribute("freshnessNear")
    public int freshnessNear() {
        return configService.freshnessNearLimitMinutes();
    }
}
