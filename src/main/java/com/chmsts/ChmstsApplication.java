package com.chmsts;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 黄牛蓄养管理与屠宰溯源系统（CHMSTS）启动类。
 *
 * <p>V0.1 Demo：单体 Spring Boot 应用，H2 文件数据库，Thymeleaf 服务端渲染。</p>
 */
@SpringBootApplication
public class ChmstsApplication {

    public static void main(String[] args) {
        SpringApplication.run(ChmstsApplication.class, args);
    }
}
