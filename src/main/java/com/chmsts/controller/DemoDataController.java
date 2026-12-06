package com.chmsts.controller;

import com.chmsts.config.ChmstsProperties;
import com.chmsts.service.ConfigService;
import com.chmsts.service.DemoDataService;
import com.chmsts.synthetic.GenerationResult;
import com.chmsts.synthetic.ValidationReport;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Map;

/**
 * Demo 数据管理：查看规模、重置、导出、一致性校验、时效阈值配置。
 * 重置必须显式输入确认串，避免误操作。
 */
@Controller
@RequestMapping("/demo")
public class DemoDataController {

    private static final String RESET_CONFIRM_TOKEN = "RESET";

    private final DemoDataService demoDataService;
    private final ConfigService configService;
    private final ChmstsProperties properties;

    public DemoDataController(DemoDataService demoDataService,
                              ConfigService configService,
                              ChmstsProperties properties) {
        this.demoDataService = demoDataService;
        this.configService = configService;
        this.properties = properties;
    }

    @GetMapping
    public String index(Model model) {
        model.addAttribute("counts", demoDataService.tableCounts());
        model.addAttribute("generatedAt", demoDataService.generatedAt());
        model.addAttribute("seed", configService.getInt(ConfigService.KEY_DEMO_SEED,
                (int) properties.getDemo().getSeed()));
        model.addAttribute("cattleCount", configService.getInt(ConfigService.KEY_DEMO_CATTLE_COUNT,
                properties.getDemo().getCattleCount()));
        model.addAttribute("exportDir", demoDataService.exportDir().toString());
        model.addAttribute("reportDir", demoDataService.reportDir().toString());
        model.addAttribute("validation", demoDataService.validate());
        model.addAttribute("configs", configService.findAll());
        model.addAttribute("active", "demo");
        return "demo/index";
    }

    @PostMapping("/reset")
    public String reset(@RequestParam(defaultValue = "") String confirm,
                        @RequestParam(defaultValue = "42") long seed,
                        @RequestParam(defaultValue = "100") int cattleCount,
                        @RequestParam(defaultValue = "true") boolean export,
                        RedirectAttributes redirectAttributes) {
        if (!RESET_CONFIRM_TOKEN.equalsIgnoreCase(confirm)) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "重置未执行：请在选择框中输入 RESET 以确认");
            return "redirect:/demo";
        }
        GenerationResult result = demoDataService.regenerate(seed, cattleCount, export);
        redirectAttributes.addFlashAttribute("successMessage",
                String.format("已重新生成 Demo 数据：%d 头黄牛，随机种子 %d，耗时 %d ms",
                        result.getRequestedCattleCount(), result.getSeed(), result.getElapsedMillis()));
        return "redirect:/demo";
    }

    @PostMapping("/export")
    public String export(RedirectAttributes redirectAttributes) {
        try {
            Map<String, Long> files = demoDataService.export();
            redirectAttributes.addFlashAttribute("successMessage",
                    "数据已导出：" + files.size() + " 个文件，目录 " + demoDataService.exportDir());
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("errorMessage", "导出失败：" + ex.getMessage());
        }
        return "redirect:/demo";
    }

    @PostMapping("/validate")
    public String validate(RedirectAttributes redirectAttributes) {
        ValidationReport report = demoDataService.validate();
        redirectAttributes.addFlashAttribute(report.isPassed() ? "successMessage" : "errorMessage",
                String.format("一致性校验完成：通过 %d 项，失败 %d 项",
                        report.passedCount(), report.failedCount()));
        return "redirect:/demo";
    }

    @PostMapping("/freshness")
    public String updateFreshness(@RequestParam int limitMinutes,
                                  @RequestParam int nearMinutes,
                                  RedirectAttributes redirectAttributes) {
        try {
            configService.updateFreshness(limitMinutes, nearMinutes);
            redirectAttributes.addFlashAttribute("successMessage",
                    "鲜度时效已更新：上限 " + limitMinutes + " 分钟，临近阈值 " + nearMinutes + " 分钟");
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/demo";
    }
}
