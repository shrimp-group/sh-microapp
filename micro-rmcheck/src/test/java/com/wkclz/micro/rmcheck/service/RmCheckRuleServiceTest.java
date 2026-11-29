package com.wkclz.micro.rmcheck.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.rmcheck.api.RmCheckApi;
import com.wkclz.micro.rmcheck.bean.dto.RmCheckRuleDto;
import com.wkclz.micro.rmcheck.bean.entity.RmCheckRule;
import com.wkclz.micro.rmcheck.mapper.RmCheckRuleMapper;
import com.wkclz.mybatis.bean.TableInfo;
import com.wkclz.mybatis.config.ShMyBatisConfig;
import com.wkclz.mybatis.service.TableInfoService;
import com.wkclz.redis.helper.RedisIdGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 删除检查规则服务单元测试（纯 Mockito，不依赖 Spring 上下文）
 * BaseService 泛型 mapper 字段无法由 @InjectMocks 注入，通过 ReflectionTestUtils 手动注入
 */
@ExtendWith(MockitoExtension.class)
class RmCheckRuleServiceTest {

    @Mock
    private RmCheckRuleMapper mapper;
    @Mock
    private RmCheckApi rmCheckApi;
    @Mock
    private ShMyBatisConfig config;
    @Mock
    private RedisIdGenerator redisIdGenerator;
    @Mock
    private TableInfoService tableInfoService;

    private RmCheckRuleService service;

    @BeforeEach
    void setUp() {
        service = new RmCheckRuleService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        ReflectionTestUtils.setField(service, "rmCheckApi", rmCheckApi);
        ReflectionTestUtils.setField(service, "config", config);
        ReflectionTestUtils.setField(service, "redisIdGenerator", redisIdGenerator);
        ReflectionTestUtils.setField(service, "tableInfoService", tableInfoService);
    }

    private RmCheckRule rule(Long id, String tableName, String columnName) {
        RmCheckRule rule = new RmCheckRule();
        rule.setId(id);
        rule.setTableName(tableName);
        rule.setColumnName(columnName);
        return rule;
    }

    @Test
    void getRmCheckRulePageShouldFillSchemaAndReturnPageData() {
        when(config.getTableSchema()).thenReturn("sh");
        Page<RmCheckRuleDto> page = new Page<>(1, 10);
        page.setTotal(1);
        RmCheckRuleDto dto = new RmCheckRuleDto();
        dto.setRuleCode("R001");
        page.add(dto);
        when(mapper.getRmCheckRuleList(any(RmCheckRuleDto.class))).thenReturn(page);

        RmCheckRuleDto param = new RmCheckRuleDto();
        PageData<RmCheckRuleDto> result = service.getRmCheckRulePage(param);

        assertEquals("sh", param.getTableSchema());
        assertEquals(1, result.getRecords().size());
        assertEquals("R001", result.getRecords().get(0).getRuleCode());
    }

    @Test
    void createShouldGenerateRuleCode() {
        RmCheckRule entity = rule(null, "rm_user", "user_name");
        when(mapper.selectOneByEntity(any(RmCheckRule.class))).thenReturn(null);
        when(tableInfoService.getTables(any(TableInfo.class))).thenReturn(List.of(new TableInfo()));
        when(redisIdGenerator.generateIdWithPrefix("rm_rule_")).thenReturn("rm_rule_001");
        when(mapper.insert(any(RmCheckRule.class))).thenReturn(1);

        RmCheckRule result = service.create(entity);

        assertEquals("rm_rule_001", result.getRuleCode());
        verify(mapper).insert(entity);
    }

    @Test
    void createShouldPassWhenDuplicateSameId() {
        RmCheckRule entity = rule(1L, "rm_user", "user_name");
        when(mapper.selectOneByEntity(any(RmCheckRule.class))).thenReturn(rule(1L, "rm_user", "user_name"));
        when(tableInfoService.getTables(any(TableInfo.class))).thenReturn(List.of(new TableInfo()));
        when(redisIdGenerator.generateIdWithPrefix("rm_rule_")).thenReturn("rm_rule_001");
        when(mapper.insert(any(RmCheckRule.class))).thenReturn(1);

        RmCheckRule result = service.create(entity);

        assertEquals("rm_rule_001", result.getRuleCode());
    }

    @Test
    void createShouldRejectDuplicate() {
        RmCheckRule entity = rule(2L, "rm_user", "user_name");
        when(mapper.selectOneByEntity(any(RmCheckRule.class))).thenReturn(rule(1L, "rm_user", "user_name"));

        assertThrows(ValidationException.class, () -> service.create(entity));
        verify(mapper, never()).insert(any(RmCheckRule.class));
    }

    @Test
    void createShouldRejectWhenTableNotExist() {
        RmCheckRule entity = rule(null, "rm_user", "user_name");
        when(mapper.selectOneByEntity(any(RmCheckRule.class))).thenReturn(null);
        when(tableInfoService.getTables(any(TableInfo.class))).thenReturn(List.of());

        ValidationException exception = assertThrows(ValidationException.class, () -> service.create(entity));
        assertEquals("表不存在！", exception.getMessage());
        verify(mapper, never()).insert(any(RmCheckRule.class));
    }

    @Test
    void updateShouldMergeIntoOldEntity() {
        RmCheckRule entity = rule(1L, "rm_user", "user_name");
        entity.setRemark("新备注");
        when(mapper.selectOneByEntity(any(RmCheckRule.class))).thenReturn(null);
        when(tableInfoService.getTables(any(TableInfo.class))).thenReturn(List.of(new TableInfo()));
        when(mapper.selectById(1L)).thenReturn(rule(1L, "rm_user", "user_name"));
        when(mapper.updateByIdSelective(any(RmCheckRule.class))).thenReturn(1);

        RmCheckRule result = service.update(entity);

        assertNotNull(result);
        assertEquals("新备注", result.getRemark());
        verify(mapper).updateByIdSelective(result);
    }

    @Test
    void updateShouldRejectWhenRecordNotExist() {
        RmCheckRule entity = rule(1L, "rm_user", "user_name");
        when(mapper.selectOneByEntity(any(RmCheckRule.class))).thenReturn(null);
        when(tableInfoService.getTables(any(TableInfo.class))).thenReturn(List.of(new TableInfo()));
        when(mapper.selectById(1L)).thenReturn(null);

        assertThrows(ValidationException.class, () -> service.update(entity));
        verify(mapper, never()).updateByIdSelective(any(RmCheckRule.class));
    }

    @Test
    void updateShouldRejectDuplicate() {
        RmCheckRule entity = rule(2L, "rm_user", "user_name");
        when(mapper.selectOneByEntity(any(RmCheckRule.class))).thenReturn(rule(1L, "rm_user", "user_name"));

        assertThrows(ValidationException.class, () -> service.update(entity));
        verify(mapper, never()).updateByIdSelective(any(RmCheckRule.class));
    }

    @Test
    void customRemoveShouldSelfCheckThenDelete() {
        RmCheckRule entity = rule(1L, "rm_check_rule", "rule_code");
        RmCheckRule stored = rule(1L, "rm_check_rule", "rule_code");
        when(mapper.selectById(1L)).thenReturn(stored);
        when(mapper.deleteByIdEntity(entity)).thenReturn(1);

        Integer result = service.customRemove(entity);

        assertEquals(1, result);
        verify(rmCheckApi).check(RmCheckRule.class, stored);
    }

    @Test
    void customRemoveShouldRejectWhenNoId() {
        assertThrows(ValidationException.class, () -> service.customRemove(null));
        assertThrows(ValidationException.class, () -> service.customRemove(rule(null, "rm_user", "user_name")));
        verifyNoMapperInteractions();
    }

    @Test
    void customRemoveShouldRejectWhenRuleNotExist() {
        RmCheckRule entity = rule(1L, "rm_check_rule", "rule_code");
        when(mapper.selectById(1L)).thenReturn(null);

        assertThrows(ValidationException.class, () -> service.customRemove(entity));
        verify(rmCheckApi, never()).check(any(), any());
    }

    private void verifyNoMapperInteractions() {
        verify(mapper, never()).selectById(any());
    }

}
