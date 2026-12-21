package com.wkclz.micro.config.client.api;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.config.client.bean.dto.ConfigSnapshot;
import com.wkclz.micro.config.client.bean.enums.ConfigType;
import com.wkclz.micro.config.client.service.ConfigSnapshotHolder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 编程式取值：原始值/默认值、各 type 解析成功与失败、JSON 数组与逗号分隔列表、空值回退
 */
class ConfigApiTest {

    private ConfigApi api;

    @BeforeEach
    void setUp() {
        ConfigSnapshotHolder holder = new ConfigSnapshotHolder();
        holder.loadAll(List.of(
            new ConfigSnapshot("cfg.str", "hello", ConfigType.STRING),
            new ConfigSnapshot("cfg.int", "42", ConfigType.INT),
            new ConfigSnapshot("cfg.long", "9999999999", ConfigType.LONG),
            new ConfigSnapshot("cfg.double", "3.14", ConfigType.DOUBLE),
            new ConfigSnapshot("cfg.bool.true", "true", ConfigType.BOOLEAN),
            new ConfigSnapshot("cfg.bool.false", "FALSE", ConfigType.BOOLEAN),
            new ConfigSnapshot("cfg.bool.bad", "yes", ConfigType.BOOLEAN),
            new ConfigSnapshot("cfg.int.bad", "abc", ConfigType.INT),
            new ConfigSnapshot("cfg.long.bad", "abc", ConfigType.LONG),
            new ConfigSnapshot("cfg.double.bad", "abc", ConfigType.DOUBLE),
            new ConfigSnapshot("cfg.json", "[\"a\",\"b\"]", ConfigType.JSON),
            new ConfigSnapshot("cfg.json.bad", "{not-array", ConfigType.JSON),
            new ConfigSnapshot("cfg.json.null", "null", ConfigType.JSON),
            new ConfigSnapshot("cfg.csv", " a , b ,, c ", ConfigType.STRING),
            new ConfigSnapshot("cfg.blank", "  ", ConfigType.STRING)));
        api = new ConfigApi();
        ReflectionTestUtils.setField(api, "holder", holder);
    }

    @Test
    void getShouldReturnRawValue() {
        assertEquals("hello", api.get("cfg.str"));
        assertNull(api.get("not.exist"));
    }

    @Test
    void getWithDefaultShouldFallback() {
        assertEquals("d", api.get("not.exist", "d"));
        assertEquals("hello", api.get("cfg.str", "d"));
    }

    @Test
    void getStringShouldFallback() {
        assertEquals("d", api.getString("not.exist", "d"));
        assertEquals("hello", api.getString("cfg.str", "d"));
    }

    @Test
    void getIntShouldParseAndThrow() {
        assertEquals(42, api.getInt("cfg.int"));
        assertNull(api.getInt("not.exist"));
        assertNull(api.getInt("cfg.blank"));
        assertThrows(ValidationException.class, () -> api.getInt("cfg.int.bad"));
    }

    @Test
    void getLongShouldParseAndThrow() {
        assertEquals(9999999999L, api.getLong("cfg.long"));
        assertNull(api.getLong("not.exist"));
        assertNull(api.getLong("cfg.blank"));
        assertThrows(ValidationException.class, () -> api.getLong("cfg.long.bad"));
    }

    @Test
    void getDoubleShouldParseAndThrow() {
        assertEquals(3.14, api.getDouble("cfg.double"));
        assertNull(api.getDouble("not.exist"));
        assertNull(api.getDouble("cfg.blank"));
        assertThrows(ValidationException.class, () -> api.getDouble("cfg.double.bad"));
    }

    @Test
    void getBooleanShouldParseAndThrow() {
        assertEquals(Boolean.TRUE, api.getBoolean("cfg.bool.true"));
        assertEquals(Boolean.FALSE, api.getBoolean("cfg.bool.false"));
        assertNull(api.getBoolean("not.exist"));
        assertNull(api.getBoolean("cfg.blank"));
        assertThrows(ValidationException.class, () -> api.getBoolean("cfg.bool.bad"));
    }

    @Test
    void getListShouldParseJsonArray() {
        assertEquals(List.of("a", "b"), api.getList("cfg.json"));
        assertEquals(List.of(), api.getList("not.exist"));
        assertEquals(List.of(), api.getList("cfg.blank"));
        assertEquals(List.of(), api.getList("cfg.json.null"));
    }

    @Test
    void getListShouldSplitCsv() {
        assertEquals(List.of("a", "b", "c"), api.getList("cfg.csv"));
    }

    @Test
    void getListShouldRejectInvalidJson() {
        assertThrows(ValidationException.class, () -> api.getList("cfg.json.bad"));
    }

}
