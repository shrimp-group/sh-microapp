package com.wkclz.micro.config.client.api;

import com.alibaba.fastjson2.JSON;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.config.client.bean.dto.ConfigSnapshot;
import com.wkclz.micro.config.client.bean.enums.ConfigType;
import com.wkclz.micro.config.client.service.ConfigSnapshotHolder;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

/**
 * Description: 编程式取值入口，直读内存快照、无 DB 查询。类型解析依据快照中的 ConfigType：
 * 数值/布尔解析失败抛 ValidationException；getList 对 JSON 类型解析 JSON 数组、其余类型逗号分隔 trim；
 * key 不存在返回 null（或默认值）。高频取值方法无日志
 * @author wangkaicun
 */
@Slf4j
@Component
public class ConfigApi {

    @Resource
    private ConfigSnapshotHolder holder;

    /**
     * 取原始值，key 不存在返回 null
     */
    public String get(String key) {
        return snapshotValue(key);
    }

    /**
     * 取原始值，key 不存在返回默认值
     */
    public String get(String key, String defaultValue) {
        String value = snapshotValue(key);
        return value != null ? value : defaultValue;
    }

    /**
     * 字符串取值（两参默认值语义），key 不存在返回默认值
     */
    public String getString(String key, String defaultValue) {
        return get(key, defaultValue);
    }

    /**
     * 整数取值，key 不存在或值为空返回 null，解析失败抛 ValidationException
     */
    public Integer getInt(String key) {
        return parseNumber(key, Integer::parseInt);
    }

    /**
     * 长整数取值，key 不存在或值为空返回 null，解析失败抛 ValidationException
     */
    public Long getLong(String key) {
        return parseNumber(key, Long::parseLong);
    }

    /**
     * 小数取值，key 不存在或值为空返回 null，解析失败抛 ValidationException
     */
    public Double getDouble(String key) {
        return parseNumber(key, Double::parseDouble);
    }

    /**
     * 布尔取值（仅接受 true/false 忽略大小写），key 不存在或值为空返回 null，否则解析失败抛 ValidationException
     */
    public Boolean getBoolean(String key) {
        String value = snapshotValue(key);
        if (value == null || value.isBlank()) {
            return null;
        }
        if ("true".equalsIgnoreCase(value.trim())) {
            return Boolean.TRUE;
        }
        if ("false".equalsIgnoreCase(value.trim())) {
            return Boolean.FALSE;
        }
        throw ValidationException.of("配置[{}]类型解析失败: {}", key, value);
    }

    /**
     * 列表取值：JSON 类型解析 JSON 数组（解析失败抛 ValidationException），其余类型逗号分隔 trim 过滤空项；
     * key 不存在或值为空返回空列表
     */
    public List<String> getList(String key) {
        ConfigSnapshot snapshot = holder.get(key).orElse(null);
        if (snapshot == null || snapshot.getValue() == null || snapshot.getValue().isBlank()) {
            return List.of();
        }
        String value = snapshot.getValue();
        if (snapshot.getType() == ConfigType.JSON) {
            try {
                List<String> list = JSON.parseArray(value, String.class);
                return list != null ? list : List.of();
            } catch (Exception e) {
                throw ValidationException.of("配置[{}]JSON 解析失败: {}", key, value);
            }
        }
        return Arrays.stream(value.split(",")).map(String::trim).filter(item -> !item.isEmpty()).toList();
    }

    private String snapshotValue(String key) {
        return holder.get(key).map(ConfigSnapshot::getValue).orElse(null);
    }

    /**
     * 数值统一解析：值为空返回 null，解析失败抛 ValidationException（含 key 与原值）
     */
    private <T> T parseNumber(String key, Function<String, T> parser) {
        String value = snapshotValue(key);
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return parser.apply(value.trim());
        } catch (NumberFormatException e) {
            throw ValidationException.of("配置[{}]类型解析失败: {}", key, value);
        }
    }

}
