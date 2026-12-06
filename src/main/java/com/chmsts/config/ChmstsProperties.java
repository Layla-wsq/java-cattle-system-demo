package com.chmsts.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** 项目自定义配置项，对应 application.yml 中的 {@code chmsts.*}。 */
@Component
@ConfigurationProperties(prefix = "chmsts")
@Getter
@Setter
public class ChmstsProperties {

    private Demo demo = new Demo();
    private Freshness freshness = new Freshness();
    private Business business = new Business();

    @Getter
    @Setter
    public static class Demo {
        /** 是否启用合成数据自动初始化 */
        private boolean enabled = true;
        /** 固定随机种子，保证可复现 */
        private long seed = 42L;
        /** 黄牛主体记录数量 */
        private int cattleCount = 100;
        /** 启动时是否强制重建数据集 */
        private boolean resetOnStart = false;
        /** 生成后是否自动导出 CSV / JSON */
        private boolean autoExport = true;
        /** 导出目录 */
        private String exportDir = "data/synthetic";
        /** 校验报告目录 */
        private String reportDir = "data/reports";
    }

    @Getter
    @Setter
    public static class Freshness {
        /** 默认时效上限（分钟），会被 system_config 覆盖 */
        private int limitMinutes = 240;
        /** 临近阈值（分钟） */
        private int nearLimitMinutes = 180;
    }

    @Getter
    @Setter
    public static class Business {
        private String referenceTimeZone = "Asia/Shanghai";
        /** 合成数据覆盖的历史天数 */
        private int historyDays = 30;
    }
}
