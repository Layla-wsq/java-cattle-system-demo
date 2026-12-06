package com.chmsts.controller;

import com.chmsts.dto.DashboardStats;
import com.chmsts.service.DashboardService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

/**
 * 经营总览（默认首页）。统计数据全部由 DashboardService 从数据库实时聚合。
 */
@Controller
public class DashboardController {

    private final DashboardService dashboardService;
    private final ObjectMapper objectMapper;

    public DashboardController(DashboardService dashboardService, ObjectMapper objectMapper) {
        this.dashboardService = dashboardService;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/")
    public String index(Model model) throws JsonProcessingException {
        DashboardStats stats = dashboardService.build();
        model.addAttribute("stats", stats);
        model.addAttribute("statsJson", objectMapper.writeValueAsString(stats));
        model.addAttribute("active", "dashboard");
        return "dashboard";
    }

    /** 图表数据接口，便于独立验证统计数据 */
    @GetMapping("/api/dashboard")
    @ResponseBody
    public DashboardStats api() {
        return dashboardService.build();
    }
}
