package com.chmsts.service;

import com.chmsts.config.ChmstsProperties;
import com.chmsts.entity.SystemConfig;
import com.chmsts.exception.BusinessException;
import com.chmsts.repository.SystemConfigRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 系统配置读写。鲜度时效阈值等可变经营参数保存在数据库，界面可直接修改。
 */
@Service
public class ConfigService {

    public static final String KEY_FRESHNESS_LIMIT = "freshness.limit.minutes";
    public static final String KEY_FRESHNESS_NEAR = "freshness.near.limit.minutes";
    public static final String KEY_DEMO_SEED = "demo.seed";
    public static final String KEY_DEMO_GENERATED_AT = "demo.generated.at";
    public static final String KEY_DEMO_CATTLE_COUNT = "demo.cattle.count";
    public static final String KEY_DEMO_DATASET_VERSION = "demo.dataset.version";

    private final SystemConfigRepository repository;
    private final ChmstsProperties properties;

    public ConfigService(SystemConfigRepository repository, ChmstsProperties properties) {
        this.repository = repository;
        this.properties = properties;
    }

    @Transactional
    public void ensureDefaults() {
        putIfAbsent(KEY_FRESHNESS_LIMIT, String.valueOf(properties.getFreshness().getLimitMinutes()),
                "屠宰至消费的经营时效目标（分钟）");
        putIfAbsent(KEY_FRESHNESS_NEAR, String.valueOf(properties.getFreshness().getNearLimitMinutes()),
                "临近时效上限阈值（分钟）");
        putIfAbsent(KEY_DEMO_SEED, String.valueOf(properties.getDemo().getSeed()), "合成数据随机种子");
        putIfAbsent(KEY_DEMO_CATTLE_COUNT, String.valueOf(properties.getDemo().getCattleCount()), "合成黄牛数量");
        putIfAbsent(KEY_DEMO_DATASET_VERSION, "1", "数据集版本");
    }

    private void putIfAbsent(String key, String value, String desc) {
        if (!repository.existsByConfigKey(key)) {
            repository.save(new SystemConfig(key, value, desc));
        }
    }

    @Transactional(readOnly = true)
    public String get(String key, String defaultValue) {
        return repository.findByConfigKey(key).map(SystemConfig::getConfigValue).orElse(defaultValue);
    }

    @Transactional(readOnly = true)
    public int getInt(String key, int defaultValue) {
        try {
            return Integer.parseInt(get(key, String.valueOf(defaultValue)));
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    @Transactional
    public void set(String key, String value, String description) {
        SystemConfig config = repository.findByConfigKey(key)
                .orElseGet(() -> new SystemConfig(key, value, description));
        config.setConfigValue(value);
        if (description != null) {
            config.setDescription(description);
        }
        repository.save(config);
    }

    /** 时效上限分钟数 */
    @Transactional(readOnly = true)
    public int freshnessLimitMinutes() {
        int v = getInt(KEY_FRESHNESS_LIMIT, properties.getFreshness().getLimitMinutes());
        return v > 0 ? v : 240;
    }

    /** 临近阈值分钟数，必须小于上限 */
    @Transactional(readOnly = true)
    public int freshnessNearLimitMinutes() {
        int near = getInt(KEY_FRESHNESS_NEAR, properties.getFreshness().getNearLimitMinutes());
        int limit = freshnessLimitMinutes();
        if (near <= 0 || near >= limit) {
            return Math.max(1, limit - 60);
        }
        return near;
    }

    @Transactional
    public void updateFreshness(int limitMinutes, int nearMinutes) {
        if (limitMinutes < 30 || limitMinutes > 24 * 60) {
            throw new BusinessException("时效上限必须介于 30 分钟与 1440 分钟之间");
        }
        if (nearMinutes <= 0 || nearMinutes >= limitMinutes) {
            throw new BusinessException("临近阈值必须大于 0 且小于时效上限");
        }
        set(KEY_FRESHNESS_LIMIT, String.valueOf(limitMinutes), "屠宰至消费的经营时效目标（分钟）");
        set(KEY_FRESHNESS_NEAR, String.valueOf(nearMinutes), "临近时效上限阈值（分钟）");
    }

    @Transactional(readOnly = true)
    public List<SystemConfig> findAll() {
        return repository.findAll();
    }
}
