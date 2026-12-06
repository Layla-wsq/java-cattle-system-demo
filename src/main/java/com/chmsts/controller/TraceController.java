package com.chmsts.controller;

import com.chmsts.dto.TraceResult;
import com.chmsts.entity.Cattle;
import com.chmsts.entity.TransportBatch;
import com.chmsts.service.TraceService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Optional;

/**
 * 肉品溯源查询：黄牛编号 / 耳标 / 调运批次 / 屠宰记录编号 / 肉品批次编号。
 */
@Controller
public class TraceController {

    private final TraceService traceService;

    public TraceController(TraceService traceService) {
        this.traceService = traceService;
    }

    @GetMapping("/trace")
    public String trace(@RequestParam(required = false) String keyword, Model model) {
        model.addAttribute("active", "trace");
        model.addAttribute("keyword", keyword);
        if (keyword == null || keyword.isBlank()) {
            return "trace/search";
        }
        String key = keyword.trim();
        Optional<TraceResult> result = traceService.trace(key);
        if (result.isPresent()) {
            model.addAttribute("result", result.get());
            return "trace/result";
        }
        Optional<TransportBatch> batch = traceService.findTransportBatch(key);
        if (batch.isPresent()) {
            List<Cattle> cattle = traceService.cattleOfBatch(batch.get().getId());
            model.addAttribute("batch", batch.get());
            model.addAttribute("batchCattle", cattle);
            return "trace/batch-result";
        }
        model.addAttribute("notFound", true);
        model.addAttribute("errorMessage", "未找到与「" + key + "」匹配的溯源记录，请检查编号是否正确");
        return "trace/search";
    }

    /** 便捷入口：按黄牛主键直接查看溯源 */
    @GetMapping("/trace/cattle")
    public String traceByCattleId(@RequestParam Long id) {
        String cattleNo = traceService.buildById(id);
        return "redirect:/trace?keyword=" + cattleNo;
    }
}
