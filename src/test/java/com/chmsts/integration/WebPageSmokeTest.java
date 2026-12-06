package com.chmsts.integration;

import com.chmsts.entity.Cattle;
import com.chmsts.enums.CattleStatus;
import com.chmsts.repository.CattleRepository;
import com.chmsts.service.DemoDataService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Web 层冒烟测试：确认每个页面都能正常渲染（模板无语法/表达式错误），
 * 并验证表单提交与业务异常提示的链路。
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:chmsts-web-test;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "chmsts.demo.enabled=false",
        "chmsts.demo.export-dir=target/test-output/synthetic",
        "chmsts.demo.report-dir=target/test-output/reports"
})
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class WebPageSmokeTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private DemoDataService demoDataService;
    @Autowired private CattleRepository cattleRepository;
    @Autowired private com.chmsts.repository.SlaughterRecordRepository slaughterRecordRepository;

    @BeforeAll
    void buildDataset() {
        demoDataService.regenerate(42, 100, false);
    }

    @Test
    @DisplayName("经营总览与各业务列表页均可渲染")
    void listPagesRender() throws Exception {
        String[] pages = {"/", "/cattle", "/transport-batches", "/holding", "/holding/quarantine",
                "/breeding", "/slaughter", "/slaughter/plan/new", "/meat", "/merchants",
                "/merchants/orders/new", "/delivery", "/delivery?filter=near", "/trace", "/demo"};
        for (String page : pages) {
            mockMvc.perform(get(page))
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML));
        }
    }

    @Test
    @DisplayName("黄牛详情、蓄养明细、屠宰详情、分割页均可渲染")
    void detailPagesRender() throws Exception {
        Cattle cattle = cattleRepository.findAll().get(0);
        mockMvc.perform(get("/cattle/" + cattle.getId())).andExpect(status().isOk());
        mockMvc.perform(get("/holding/cattle/" + cattle.getId())).andExpect(status().isOk());
        mockMvc.perform(get("/cattle/" + cattle.getId() + "/edit")).andExpect(status().isOk());
        mockMvc.perform(get("/transport-batches/1")).andExpect(status().isOk());
        mockMvc.perform(get("/merchants/1")).andExpect(status().isOk());
        mockMvc.perform(get("/trace?keyword=" + cattle.getCattleNo())).andExpect(status().isOk());
    }

    @Test
    @DisplayName("新增黄牛表单校验：缺少必填字段时回显错误页而非 500")
    void createCattleValidation() throws Exception {
        mockMvc.perform(post("/cattle")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("earTag", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("耳标编号不能为空")));
    }

    @Test
    @DisplayName("非法状态转换返回业务错误页面")
    void illegalStatusShowsBusinessError() throws Exception {
        Cattle quarantined = cattleRepository.findByStatusOrderByArrivalTimeAsc(CattleStatus.QUARANTINED).get(0);
        mockMvc.perform(post("/cattle/" + quarantined.getId() + "/status")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("targetStatus", "PENDING_SLAUGHTER")
                        .param("reason", "测试非法转换"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("非法状态转换")));
    }

    @Test
    @DisplayName("正常状态转换后重定向回详情页")
    void legalStatusRedirects() throws Exception {
        Cattle holding = cattleRepository.findByStatusOrderByArrivalTimeAsc(CattleStatus.HOLDING).stream()
                .filter(c -> c.getStatus() == CattleStatus.HOLDING)
                .findFirst().orElseThrow();
        mockMvc.perform(post("/cattle/" + holding.getId() + "/status")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("targetStatus", "QUARANTINED")
                        .param("reason", "测试转换"))
                .andExpect(status().is3xxRedirection())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .redirectedUrl("/cattle/" + holding.getId()));
    }

    @Test
    @DisplayName("宰前检查：与浏览器一致地不提交 recordId，仍能成功登记（回归）")
    void anteMortemWithoutRecordIdField() throws Exception {
        var planned = slaughterRecordRepository
                .findByStatusOrderByPlanTimeAsc(com.chmsts.enums.SlaughterStatus.PLANNED)
                .stream().findFirst().orElse(null);
        org.assertj.core.api.Assertions.assertThat(planned)
                .as("演示数据应包含待宰前检查的屠宰计划").isNotNull();

        // 检查时间取当前时刻（真实业务中"已完成检查"必然是过去/现在，不能是未来）
        String anteTime = java.time.LocalDateTime.now().withSecond(0).withNano(0)
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"));

        // 表单只提交页面上真实存在的字段，不含 recordId（它来自 URL 路径）
        mockMvc.perform(post("/slaughter/" + planned.getId() + "/ante-mortem")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("result", "宰前健康检查合格，准予屠宰")
                        .param("inspector", "屠宰检验员")
                        .param("anteMortemTime", anteTime))
                .andExpect(status().is3xxRedirection())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .redirectedUrl("/slaughter/" + planned.getId()));

        // 关键断言：直接查数据库状态，避免被页面上的静态说明文字误判为通过
        var reloaded = slaughterRecordRepository.findById(planned.getId()).orElseThrow();
        org.assertj.core.api.Assertions.assertThat(reloaded.getStatus())
                .as("宰前检查应真正写库，而不是只在页面上回显")
                .isEqualTo(com.chmsts.enums.SlaughterStatus.ANTE_MORTEM_PASSED);

        mockMvc.perform(get("/slaughter/" + planned.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("不能为null"))));
    }

    @Test
    @DisplayName("未知路径返回 404 页面而非 500")
    void unknownPathReturns404() throws Exception {
        mockMvc.perform(get("/not-exists-page"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("找不到该页面")));
    }

    @Test
    @DisplayName("统计接口返回经营指标 JSON")
    void dashboardApiReturnsJson() throws Exception {
        mockMvc.perform(get("/api/dashboard"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("totalCattle")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("statusDistribution")));
    }
}
