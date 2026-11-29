package com.wkclz.micro.rmcheck.service;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.rmcheck.bean.dto.RmCheckRuleItemDto;
import com.wkclz.micro.rmcheck.bean.entity.RmCheckRuleItem;
import com.wkclz.micro.rmcheck.mapper.RmCheckRuleItemMapper;
import com.wkclz.mybatis.bean.ColumnQuery;
import com.wkclz.mybatis.config.ShMyBatisConfig;
import com.wkclz.mybatis.service.TableInfoService;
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
 * 删除检查规则检查项服务单元测试（纯 Mockito，不依赖 Spring 上下文）
 * BaseService 泛型 mapper 字段无法由 @InjectMocks 注入，通过 ReflectionTestUtils 手动注入
 */
@ExtendWith(MockitoExtension.class)
class RmCheckRuleItemServiceTest {

    @Mock
    private RmCheckRuleItemMapper mapper;
    @Mock
    private ShMyBatisConfig config;
    @Mock
    private TableInfoService tableInfoService;

    private RmCheckRuleItemService service;

    @BeforeEach
    void setUp() {
        service = new RmCheckRuleItemService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        ReflectionTestUtils.setField(service, "config", config);
        ReflectionTestUtils.setField(service, "tableInfoService", tableInfoService);
    }

    private RmCheckRuleItem item(Long id, String ruleCode, String checkTableName, String checkColumnName) {
        RmCheckRuleItem item = new RmCheckRuleItem();
        item.setId(id);
        item.setRuleCode(ruleCode);
        item.setCheckTableName(checkTableName);
        item.setCheckColumnName(checkColumnName);
        return item;
    }

    @Test
    void getRmCheckRuleItemListShouldFillSchemaAndReturnList() {
        when(config.getTableSchema()).thenReturn("sh");
        RmCheckRuleItemDto row = new RmCheckRuleItemDto();
        row.setRuleCode("R001");
        when(mapper.getRmCheckRuleItem(any(RmCheckRuleItemDto.class))).thenReturn(List.of(row));

        RmCheckRuleItemDto param = new RmCheckRuleItemDto();
        List<RmCheckRuleItemDto> result = service.getRmCheckRuleItemList(param);

        assertEquals("sh", param.getTableSchema());
        assertEquals(1, result.size());
        assertEquals("R001", result.get(0).getRuleCode());
    }

    @Test
    void createShouldInsertWhenColumnExist() {
        RmCheckRuleItem entity = item(null, "R001", "rm_dict_item", "dict_code");
        when(mapper.selectOneByEntity(any(RmCheckRuleItem.class))).thenReturn(null);
        when(tableInfoService.getColumnInfos4Options(any(ColumnQuery.class))).thenReturn(List.of(new ColumnQuery()));
        when(mapper.insert(any(RmCheckRuleItem.class))).thenReturn(1);

        RmCheckRuleItem result = service.create(entity);

        assertNotNull(result);
        verify(mapper).insert(entity);
    }

    @Test
    void createShouldPassWhenDuplicateSameId() {
        RmCheckRuleItem entity = item(1L, "R001", "rm_dict_item", "dict_code");
        when(mapper.selectOneByEntity(any(RmCheckRuleItem.class)))
                .thenReturn(item(1L, "R001", "rm_dict_item", "dict_code"));
        when(tableInfoService.getColumnInfos4Options(any(ColumnQuery.class))).thenReturn(List.of(new ColumnQuery()));
        when(mapper.insert(any(RmCheckRuleItem.class))).thenReturn(1);

        RmCheckRuleItem result = service.create(entity);

        assertNotNull(result);
    }

    @Test
    void createShouldRejectDuplicate() {
        RmCheckRuleItem entity = item(2L, "R001", "rm_dict_item", "dict_code");
        when(mapper.selectOneByEntity(any(RmCheckRuleItem.class)))
                .thenReturn(item(1L, "R001", "rm_dict_item", "dict_code"));

        assertThrows(ValidationException.class, () -> service.create(entity));
        verify(mapper, never()).insert(any(RmCheckRuleItem.class));
    }

    @Test
    void createShouldRejectWhenColumnNotExist() {
        RmCheckRuleItem entity = item(null, "R001", "rm_dict_item", "dict_code");
        when(mapper.selectOneByEntity(any(RmCheckRuleItem.class))).thenReturn(null);
        when(tableInfoService.getColumnInfos4Options(any(ColumnQuery.class))).thenReturn(List.of());

        ValidationException exception = assertThrows(ValidationException.class, () -> service.create(entity));
        assertEquals("字段不存在！", exception.getMessage());
        verify(mapper, never()).insert(any(RmCheckRuleItem.class));
    }

    @Test
    void updateShouldMergeIntoOldEntity() {
        RmCheckRuleItem entity = item(1L, "R001", "rm_dict_item", "dict_code");
        entity.setNoticeMessage("新提示");
        when(mapper.selectOneByEntity(any(RmCheckRuleItem.class))).thenReturn(null);
        when(tableInfoService.getColumnInfos4Options(any(ColumnQuery.class))).thenReturn(List.of(new ColumnQuery()));
        when(mapper.selectById(1L)).thenReturn(item(1L, "R001", "rm_dict_item", "dict_code"));
        when(mapper.updateByIdSelective(any(RmCheckRuleItem.class))).thenReturn(1);

        RmCheckRuleItem result = service.update(entity);

        assertNotNull(result);
        assertEquals("新提示", result.getNoticeMessage());
        verify(mapper).updateByIdSelective(result);
    }

    @Test
    void updateShouldRejectWhenRecordNotExist() {
        RmCheckRuleItem entity = item(1L, "R001", "rm_dict_item", "dict_code");
        when(mapper.selectOneByEntity(any(RmCheckRuleItem.class))).thenReturn(null);
        when(tableInfoService.getColumnInfos4Options(any(ColumnQuery.class))).thenReturn(List.of(new ColumnQuery()));
        when(mapper.selectById(1L)).thenReturn(null);

        assertThrows(ValidationException.class, () -> service.update(entity));
        verify(mapper, never()).updateByIdSelective(any(RmCheckRuleItem.class));
    }

    @Test
    void updateShouldRejectDuplicate() {
        RmCheckRuleItem entity = item(2L, "R001", "rm_dict_item", "dict_code");
        when(mapper.selectOneByEntity(any(RmCheckRuleItem.class)))
                .thenReturn(item(1L, "R001", "rm_dict_item", "dict_code"));

        assertThrows(ValidationException.class, () -> service.update(entity));
        verify(mapper, never()).updateByIdSelective(any(RmCheckRuleItem.class));
    }

}
