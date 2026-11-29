package com.wkclz.micro.rmcheck.api;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.rmcheck.bean.dto.RmCheckRuleItemDto;
import com.wkclz.micro.rmcheck.bean.entity.RmCheckRule;
import com.wkclz.micro.rmcheck.bean.entity.RmCheckRuleItem;
import com.wkclz.micro.rmcheck.mapper.CheckMapper;
import com.wkclz.micro.rmcheck.mapper.RmCheckRuleItemMapper;
import com.wkclz.micro.rmcheck.mapper.RmCheckRuleMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 删除校验 API 单元测试（纯 Mockito，不依赖 Spring 上下文）
 * 覆盖 check 全部分支：空入参跳过 / 无规则放行 / 空列名跳过 / 反射取值成功与失败 /
 * 无检查项放行 / 检查项空表名、空列名、自表跳过 / 探测命中抛业务提示与默认提示 / 未命中放行
 */
@ExtendWith(MockitoExtension.class)
class RmCheckApiTest {

    private static final String DEFAULT_NOTICE = "您存在删除的内容仍然被依赖，请处理完成后再删除!";

    @Mock
    private CheckMapper checkMapper;
    @Mock
    private RmCheckRuleMapper rmCheckRuleMapper;
    @Mock
    private RmCheckRuleItemMapper rmCheckRuleItemMapper;

    private RmCheckApi api;

    @BeforeEach
    void setUp() {
        api = new RmCheckApi();
        ReflectionTestUtils.setField(api, "checkMapper", checkMapper);
        ReflectionTestUtils.setField(api, "rmCheckRulemMapper", rmCheckRuleMapper);
        ReflectionTestUtils.setField(api, "rmCheckRuleItemMapper", rmCheckRuleItemMapper);
    }

    private RmCheckRule checkData() {
        RmCheckRule data = new RmCheckRule();
        data.setId(1L);
        data.setRuleCode("R001");
        return data;
    }

    private RmCheckRule rule(String ruleCode, String columnName) {
        RmCheckRule rule = new RmCheckRule();
        rule.setRuleCode(ruleCode);
        rule.setTableName("rm_check_rule");
        rule.setColumnName(columnName);
        return rule;
    }

    private RmCheckRuleItem item(String checkTableName, String checkColumnName, String noticeMessage) {
        RmCheckRuleItem item = new RmCheckRuleItem();
        item.setRuleCode("R001");
        item.setCheckTableName(checkTableName);
        item.setCheckColumnName(checkColumnName);
        item.setNoticeMessage(noticeMessage);
        return item;
    }

    @Test
    void checkShouldSkipWhenClassOrDataNull() {
        assertDoesNotThrow(() -> api.check(RmCheckRule.class, null));
        assertDoesNotThrow(() -> api.check(null, checkData()));
        verifyNoInteractions(rmCheckRuleMapper, rmCheckRuleItemMapper, checkMapper);
    }

    @Test
    void checkShouldPassWhenNoRules() {
        when(rmCheckRuleMapper.getRmCheckRules4Check(any(RmCheckRule.class))).thenReturn(Collections.emptyList());

        assertDoesNotThrow(() -> api.check(RmCheckRule.class, checkData()));
        verifyNoInteractions(rmCheckRuleItemMapper, checkMapper);
    }

    @Test
    void checkShouldPassWhenColumnBlank() {
        when(rmCheckRuleMapper.getRmCheckRules4Check(any(RmCheckRule.class)))
                .thenReturn(List.of(rule("R001", " ")));

        assertDoesNotThrow(() -> api.check(RmCheckRule.class, checkData()));
        verifyNoInteractions(rmCheckRuleItemMapper, checkMapper);
    }

    @Test
    void checkShouldThrowWhenGetterMissing() {
        when(rmCheckRuleMapper.getRmCheckRules4Check(any(RmCheckRule.class)))
                .thenReturn(List.of(rule("R001", "no_field")));

        ValidationException exception = assertThrows(ValidationException.class,
                () -> api.check(RmCheckRule.class, checkData()));
        assertEquals("删除校验字段配置异常: R001:no_field", exception.getMessage());
        verifyNoInteractions(rmCheckRuleItemMapper, checkMapper);
    }

    @Test
    void checkShouldPassWhenNoItems() {
        when(rmCheckRuleMapper.getRmCheckRules4Check(any(RmCheckRule.class)))
                .thenReturn(List.of(rule("R001", "rule_code")));
        when(rmCheckRuleItemMapper.getRmCheckRuleItem4Check(any(RmCheckRuleItem.class)))
                .thenReturn(Collections.emptyList());

        assertDoesNotThrow(() -> api.check(RmCheckRule.class, checkData()));
        verifyNoInteractions(checkMapper);
    }

    @Test
    void checkShouldSkipItemWhenCheckTableBlank() {
        when(rmCheckRuleMapper.getRmCheckRules4Check(any(RmCheckRule.class)))
                .thenReturn(List.of(rule("R001", "rule_code")));
        when(rmCheckRuleItemMapper.getRmCheckRuleItem4Check(any(RmCheckRuleItem.class)))
                .thenReturn(List.of(item(null, "dict_code", null)));

        assertDoesNotThrow(() -> api.check(RmCheckRule.class, checkData()));
        verify(checkMapper, never()).rmCheck(any(RmCheckRuleItemDto.class));
    }

    @Test
    void checkShouldSkipItemWhenCheckColumnBlank() {
        when(rmCheckRuleMapper.getRmCheckRules4Check(any(RmCheckRule.class)))
                .thenReturn(List.of(rule("R001", "rule_code")));
        when(rmCheckRuleItemMapper.getRmCheckRuleItem4Check(any(RmCheckRuleItem.class)))
                .thenReturn(List.of(item("rm_dict_item", null, null)));

        assertDoesNotThrow(() -> api.check(RmCheckRule.class, checkData()));
        verify(checkMapper, never()).rmCheck(any(RmCheckRuleItemDto.class));
    }

    @Test
    void checkShouldSkipItemWhenSelfTable() {
        // 被检查表与被删表同名（忽略大小写）时跳过，避免自阻断
        when(rmCheckRuleMapper.getRmCheckRules4Check(any(RmCheckRule.class)))
                .thenReturn(List.of(rule("R001", "rule_code")));
        when(rmCheckRuleItemMapper.getRmCheckRuleItem4Check(any(RmCheckRuleItem.class)))
                .thenReturn(List.of(item("RM_CHECK_RULE", "rule_code", null)));

        assertDoesNotThrow(() -> api.check(RmCheckRule.class, checkData()));
        verify(checkMapper, never()).rmCheck(any(RmCheckRuleItemDto.class));
    }

    @Test
    void checkShouldPassWhenCheckValueNotFound() {
        when(rmCheckRuleMapper.getRmCheckRules4Check(any(RmCheckRule.class)))
                .thenReturn(List.of(rule("R001", "rule_code")));
        when(rmCheckRuleItemMapper.getRmCheckRuleItem4Check(any(RmCheckRuleItem.class)))
                .thenReturn(List.of(item("rm_dict_item", "dict_code", "自定义提示")));
        when(checkMapper.rmCheck(any(RmCheckRuleItemDto.class))).thenReturn(null);

        assertDoesNotThrow(() -> api.check(RmCheckRule.class, checkData()));
    }

    @Test
    void checkShouldThrowWithNoticeMessageWhenCheckValueFound() {
        when(rmCheckRuleMapper.getRmCheckRules4Check(any(RmCheckRule.class)))
                .thenReturn(List.of(rule("R001", "rule_code")));
        when(rmCheckRuleItemMapper.getRmCheckRuleItem4Check(any(RmCheckRuleItem.class)))
                .thenReturn(List.of(item("rm_dict_item", "dict_code", "自定义提示")));
        when(checkMapper.rmCheck(any(RmCheckRuleItemDto.class))).thenReturn(9L);

        ValidationException exception = assertThrows(ValidationException.class,
                () -> api.check(RmCheckRule.class, checkData()));
        assertEquals("自定义提示", exception.getMessage());
    }

    @Test
    void checkShouldThrowWithDefaultMessageWhenNoticeBlank() {
        when(rmCheckRuleMapper.getRmCheckRules4Check(any(RmCheckRule.class)))
                .thenReturn(List.of(rule("R001", "rule_code")));
        when(rmCheckRuleItemMapper.getRmCheckRuleItem4Check(any(RmCheckRuleItem.class)))
                .thenReturn(List.of(item("rm_dict_item", "dict_code", " ")));
        when(checkMapper.rmCheck(any(RmCheckRuleItemDto.class))).thenReturn(9L);

        ValidationException exception = assertThrows(ValidationException.class,
                () -> api.check(RmCheckRule.class, checkData()));
        assertEquals(DEFAULT_NOTICE, exception.getMessage());
    }

}
