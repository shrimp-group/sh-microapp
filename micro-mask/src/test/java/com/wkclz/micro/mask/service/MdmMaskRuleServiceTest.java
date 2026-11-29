package com.wkclz.micro.mask.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.mask.bean.entity.MdmMaskRule;
import com.wkclz.micro.mask.mapper.MdmMaskRuleMapper;
import com.wkclz.redis.helper.RedisIdGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 脱敏规则服务单元测试（纯 Mockito，不依赖 Spring 上下文）
 * BaseService 泛型 mapper 字段无法由 @InjectMocks 注入，通过 ReflectionTestUtils 手动注入
 */
@ExtendWith(MockitoExtension.class)
class MdmMaskRuleServiceTest {

    @Mock
    private MdmMaskRuleMapper mapper;
    @Mock
    private RedisIdGenerator redisIdGenerator;

    private MdmMaskRuleService service;

    @BeforeEach
    void setUp() {
        service = new MdmMaskRuleService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        ReflectionTestUtils.setField(service, "redisIdGenerator", redisIdGenerator);
    }

    @Test
    void getMaskRulePageShouldReturnPageData() {
        Page<MdmMaskRule> page = new Page<>(1, 10);
        page.setTotal(1);
        MdmMaskRule rule = new MdmMaskRule();
        rule.setMaskRuleCode("R001");
        page.add(rule);
        when(mapper.getMaskRuleList(any(MdmMaskRule.class))).thenReturn(page);

        PageData<MdmMaskRule> result = service.getMaskRulePage(new MdmMaskRule());

        assertEquals(1, result.getRecords().size());
        assertEquals("R001", result.getRecords().get(0).getMaskRuleCode());
    }

    @Test
    void createShouldGenerateCodeWhenBlank() {
        MdmMaskRule entity = new MdmMaskRule();
        entity.setMaskRuleName("手机号脱敏");
        when(redisIdGenerator.generateIdWithPrefix("mask_rule_")).thenReturn("mask_rule_001");
        when(mapper.insert(any(MdmMaskRule.class))).thenReturn(1);

        MdmMaskRule result = service.create(entity);

        assertEquals("mask_rule_001", result.getMaskRuleCode());
        verify(mapper).insert(entity);
    }

    @Test
    void createShouldKeepCodeWhenNotExist() {
        MdmMaskRule entity = new MdmMaskRule();
        entity.setMaskRuleCode("R001");
        when(mapper.selectOneByEntity(any(MdmMaskRule.class))).thenReturn(null);
        when(mapper.insert(any(MdmMaskRule.class))).thenReturn(1);

        MdmMaskRule result = service.create(entity);

        assertEquals("R001", result.getMaskRuleCode());
        verify(mapper).insert(entity);
    }

    @Test
    void createShouldPassWhenSameId() {
        // 查到的重复记录 id 与入参一致：自身更新场景，放行
        MdmMaskRule entity = new MdmMaskRule();
        entity.setId(1L);
        entity.setMaskRuleCode("R001");
        MdmMaskRule existing = new MdmMaskRule();
        existing.setId(1L);
        existing.setMaskRuleCode("R001");
        when(mapper.selectOneByEntity(any(MdmMaskRule.class))).thenReturn(existing);
        when(mapper.insert(any(MdmMaskRule.class))).thenReturn(1);

        MdmMaskRule result = service.create(entity);

        assertEquals("R001", result.getMaskRuleCode());
        verify(mapper).insert(entity);
    }

    @Test
    void createShouldRejectDuplicateCode() {
        MdmMaskRule entity = new MdmMaskRule();
        entity.setId(2L);
        entity.setMaskRuleCode("R001");
        MdmMaskRule existing = new MdmMaskRule();
        existing.setId(1L);
        existing.setMaskRuleCode("R001");
        when(mapper.selectOneByEntity(any(MdmMaskRule.class))).thenReturn(existing);

        assertThrows(ValidationException.class, () -> service.create(entity));
        verify(mapper, never()).insert(any(MdmMaskRule.class));
    }

    @Test
    void updateShouldMergeIntoOldEntity() {
        MdmMaskRule entity = new MdmMaskRule();
        entity.setId(1L);
        entity.setMaskRuleCode("R001");
        entity.setMaskRuleName("新名称");
        MdmMaskRule old = new MdmMaskRule();
        old.setId(1L);
        old.setMaskRuleCode("R001");
        old.setMaskRuleName("旧名称");
        when(mapper.selectOneByEntity(any(MdmMaskRule.class))).thenReturn(null);
        when(mapper.selectById(1L)).thenReturn(old);
        when(mapper.updateByIdSelective(any(MdmMaskRule.class))).thenReturn(1);

        MdmMaskRule result = service.update(entity);

        assertNotNull(result);
        assertEquals("新名称", result.getMaskRuleName());
        assertEquals("R001", result.getMaskRuleCode());
        verify(mapper).updateByIdSelective(old);
    }

    @Test
    void updateShouldRejectWhenRecordNotExist() {
        MdmMaskRule entity = new MdmMaskRule();
        entity.setId(1L);
        entity.setMaskRuleCode("R001");
        when(mapper.selectOneByEntity(any(MdmMaskRule.class))).thenReturn(null);
        when(mapper.selectById(1L)).thenReturn(null);

        assertThrows(ValidationException.class, () -> service.update(entity));
        verify(mapper, never()).updateByIdSelective(any(MdmMaskRule.class));
    }

}
