package com.chmsts.synthetic;

import lombok.Getter;

import java.util.ArrayList;
import java.util.List;

/** 一致性校验报告 */
@Getter
public class ValidationReport {

    private final String generatedAt = java.time.LocalDateTime.now()
            .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    private final List<CheckResult> checks = new ArrayList<>();

    public void add(String name, boolean passed, String detail) {
        checks.add(new CheckResult(name, passed, detail));
    }

    public boolean isPassed() {
        return checks.stream().allMatch(CheckResult::passed);
    }

    public long passedCount() {
        return checks.stream().filter(CheckResult::passed).count();
    }

    public long failedCount() {
        return checks.stream().filter(c -> !c.passed()).count();
    }

    public record CheckResult(String name, boolean passed, String detail) {
    }
}
