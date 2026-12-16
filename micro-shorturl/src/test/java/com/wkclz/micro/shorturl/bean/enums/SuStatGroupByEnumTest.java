package com.wkclz.micro.shorturl.bean.enums;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 统计聚合维度枚举单元测试（纯 JUnit5，无 Spring 上下文）
 */
class SuStatGroupByEnumTest {

    @Test
    void ofShouldReturnCodeWhenValueCode() {
        assertEquals(SuStatGroupByEnum.CODE, SuStatGroupByEnum.of("code"));
    }

    @Test
    void ofShouldReturnBizTypeWhenValueBizType() {
        assertEquals(SuStatGroupByEnum.BIZ_TYPE, SuStatGroupByEnum.of("bizType"));
    }

    @Test
    void ofShouldReturnNullWhenValueNull() {
        assertNull(SuStatGroupByEnum.of(null));
    }

    @Test
    void ofShouldReturnNullWhenValueNotMatched() {
        assertNull(SuStatGroupByEnum.of("day"));
    }

    @Test
    void getterShouldReturnValueAndDesc() {
        assertEquals("code", SuStatGroupByEnum.CODE.getValue());
        assertEquals("按短链", SuStatGroupByEnum.CODE.getDesc());
        assertEquals("bizType", SuStatGroupByEnum.BIZ_TYPE.getValue());
        assertEquals("按业务分类", SuStatGroupByEnum.BIZ_TYPE.getDesc());
    }

}
