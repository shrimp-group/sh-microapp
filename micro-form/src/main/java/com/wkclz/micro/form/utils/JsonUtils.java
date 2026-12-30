package com.wkclz.micro.form.utils;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;

/**
 * JSON 工具：模块内共用单个 ObjectMapper（tools.jackson/Jackson 3，读写失败为 unchecked 异常）。
 * parseMap（记 warn 后回退空 Map）/ toJson（记 warn 后回退 "{}"），
 * 语义与 micro-dag 的 JsonUtils 保持一致
 */
@Slf4j
public final class JsonUtils {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private JsonUtils() {
    }

    /** JSON → Map：null/空白返回空 Map；解析失败记 warn 后返回空 Map */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> parseMap(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return MAPPER.readValue(json, Map.class);
        } catch (Exception e) {
            log.warn("micro-form: JSON 解析失败 json={}", json, e);
            return Map.of();
        }
    }

    /** 对象 → JSON：序列化失败记 warn 后返回 "{}" */
    public static String toJson(Object obj) {
        try {
            return MAPPER.writeValueAsString(obj);
        } catch (Exception e) {
            log.warn("micro-form: JSON 序列化失败", e);
            return "{}";
        }
    }
}
