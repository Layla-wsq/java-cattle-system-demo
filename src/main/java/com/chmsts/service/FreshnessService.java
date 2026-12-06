package com.chmsts.service;

import com.chmsts.entity.DeliveryRecord;
import com.chmsts.entity.MeatBatch;
import com.chmsts.entity.SlaughterRecord;
import com.chmsts.enums.FreshnessLevel;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 鲜度时效计算（任务书 6.7）。
 *
 * <p>四小时只是经营鲜度指标，<b>不作为食品安全合格与否的自动判定依据</b>。
 * 无上桌时间时不得以签收时间冒充上桌时间：{@code toServedMinutes} 保持 null。</p>
 */
@Service
public class FreshnessService {

    private final ConfigService configService;

    public FreshnessService(ConfigService configService) {
        this.configService = configService;
    }

    /**
     * 鲜度快照。
     *
     * @param toNowMinutes    屠宰→当前分钟数（未屠宰则为 null）
     * @param toSignedMinutes 屠宰→签收分钟数（未签收为 null）
     * @param toServedMinutes 屠宰→上桌分钟数（未上桌为 null，绝不用签收时间填充）
     * @param effectiveMinutes 当前状态对应的判定分钟数
     */
    public record FreshnessView(
            LocalDateTime slaughterTime,
            Long toNowMinutes,
            Long toSignedMinutes,
            Long toServedMinutes,
            long effectiveMinutes,
            int limitMinutes,
            int nearLimitMinutes,
            FreshnessLevel level) {

        public boolean isServed() {
            return toServedMinutes != null;
        }

        public boolean isSigned() {
            return toSignedMinutes != null;
        }

        /** 剩余可用分钟数（已超时则为负） */
        public long remainingMinutes() {
            return limitMinutes - effectiveMinutes;
        }
    }

    public FreshnessView evaluate(SlaughterRecord slaughter, LocalDateTime signedTime, LocalDateTime servedTime) {
        int limit = configService.freshnessLimitMinutes();
        int near = configService.freshnessNearLimitMinutes();
        return evaluate(slaughter, signedTime, servedTime, LocalDateTime.now(), limit, near);
    }

    public FreshnessView evaluate(SlaughterRecord slaughter, LocalDateTime signedTime, LocalDateTime servedTime,
                                  LocalDateTime now, int limit, int near) {
        if (slaughter == null || slaughter.getSlaughterTime() == null) {
            return new FreshnessView(null, null, null, null, 0, limit, near, FreshnessLevel.NORMAL);
        }
        LocalDateTime slaughterTime = slaughter.getSlaughterTime();
        Long toNow = minutesBetween(slaughterTime, now);
        Long toSigned = signedTime == null ? null : minutesBetween(slaughterTime, signedTime);
        Long toServed = servedTime == null ? null : minutesBetween(slaughterTime, servedTime);

        long effective = toServed != null ? toServed : (toSigned != null ? toSigned : (toNow == null ? 0 : toNow));
        FreshnessLevel level = FreshnessLevel.of(effective, limit, near);
        return new FreshnessView(slaughterTime, toNow, toSigned, toServed, effective, limit, near, level);
    }

    public FreshnessView evaluateDelivery(DeliveryRecord delivery) {
        return evaluate(delivery.getMeatBatch().getSlaughterRecord(),
                delivery.getSignedTime(), delivery.getServedTime());
    }

    public FreshnessView evaluateMeatBatch(MeatBatch batch) {
        return evaluate(batch.getSlaughterRecord(), null, null);
    }

    private Long minutesBetween(LocalDateTime from, LocalDateTime to) {
        if (from == null || to == null) {
            return null;
        }
        return Duration.between(from, to).toMinutes();
    }

    /** 人类可读的分钟表述，例如 "3小时12分" */
    public static String humanize(Long minutes) {
        if (minutes == null) {
            return "—";
        }
        long abs = Math.abs(minutes);
        long h = abs / 60;
        long m = abs % 60;
        String text = h > 0 ? h + "小时" + m + "分" : m + "分钟";
        return minutes < 0 ? "-" + text : text;
    }
}
