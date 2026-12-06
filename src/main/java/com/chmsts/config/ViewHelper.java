package com.chmsts.config;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 模板格式化助手。模板中通过 {@code ${@view.money(x)}} 调用，避免在页面里散落格式化逻辑。
 */
@Component("view")
public class ViewHelper {

    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DT_INPUT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

    public String money(BigDecimal value) {
        if (value == null) {
            return "—";
        }
        return String.format("%,.2f", value.setScale(2, RoundingMode.HALF_UP));
    }

    public String num(BigDecimal value) {
        return value == null ? "—" : value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    public String kg(BigDecimal value) {
        return value == null ? "—" : num(value) + " kg";
    }

    public String dt(LocalDateTime value) {
        return value == null ? "—" : value.format(DT);
    }

    public String dtInput(LocalDateTime value) {
        return value == null ? "" : value.format(DT_INPUT);
    }

    public String date(LocalDate value) {
        return value == null ? "—" : value.format(DATE);
    }

    /** 把分钟数渲染为 "3小时12分" */
    public String duration(Long minutes) {
        if (minutes == null) {
            return "—";
        }
        long abs = Math.abs(minutes);
        long h = abs / 60;
        long m = abs % 60;
        String text = h > 0 ? h + "小时" + m + "分" : m + "分钟";
        return minutes < 0 ? "-" + text : text;
    }

    public String durationBetween(LocalDateTime from, LocalDateTime to) {
        if (from == null || to == null) {
            return "—";
        }
        return duration(Duration.between(from, to).toMinutes());
    }

    public String percent(double value) {
        return String.format("%.1f%%", value);
    }

    public String orDash(String value) {
        return value == null || value.isBlank() ? "—" : value;
    }
}
