package com.chmsts.config;

import com.chmsts.service.ConfigService;
import com.chmsts.service.DemoDataService;
import com.chmsts.synthetic.GenerationResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Demo 数据初始化器：
 * <ol>
 *   <li>首次启动（库中无黄牛）自动生成完整数据集；</li>
 *   <li>已有数据时默认跳过，避免重复初始化；</li>
 *   <li>{@code chmsts.demo.reset-on-start=true}（demo profile）时强制重建；</li>
 *   <li>生成后自动做一致性校验并按需导出 CSV / JSON。</li>
 * </ol>
 */
@Component
@Order(1)
public class DemoDataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataInitializer.class);

    private final DemoDataService demoDataService;
    private final ConfigService configService;
    private final ChmstsProperties properties;

    public DemoDataInitializer(DemoDataService demoDataService,
                               ConfigService configService,
                               ChmstsProperties properties) {
        this.demoDataService = demoDataService;
        this.configService = configService;
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) {
        configService.ensureDefaults();
        if (!properties.getDemo().isEnabled()) {
            log.info("Demo 数据生成已禁用（chmsts.demo.enabled=false）");
            return;
        }
        boolean empty = demoDataService.isEmpty();
        boolean forceReset = properties.getDemo().isResetOnStart();

        if (!empty && !forceReset) {
            log.info("检测到已有 {} 头黄牛数据，跳过合成数据初始化（如需重建请使用 Demo 数据管理页重置）",
                    demoDataService.tableCounts().get("黄牛档案 cattle"));
            return;
        }

        int count = properties.getDemo().getCattleCount();
        long seed = properties.getDemo().getSeed();
        log.info("开始生成合成数据：{} 头黄牛，随机种子 {}（{}）", count, seed, forceReset ? "强制重建" : "首次初始化");
        GenerationResult result = demoDataService.regenerate(seed, count, properties.getDemo().isAutoExport());
        log.info("合成数据生成完成：耗时 {} ms，数据表 {} 张", result.getElapsedMillis(), result.getCounts().size());
    }
}
