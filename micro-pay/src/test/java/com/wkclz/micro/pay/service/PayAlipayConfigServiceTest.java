package com.wkclz.micro.pay.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.core.enums.ResultCode;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.pay.bean.dto.PayAlipayConfigDto;
import com.wkclz.micro.pay.bean.entity.PayAlipayConfig;
import com.wkclz.micro.pay.mapper.PayAlipayConfigMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.BeforeEach;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 支付宝配置服务单元测试（纯 Mockito，不依赖 Spring 上下文）
 */
@ExtendWith(MockitoExtension.class)
class PayAlipayConfigServiceTest {

    @Mock
    private PayAlipayConfigMapper mapper;

    @InjectMocks
    private PayAlipayConfigService service;

    @BeforeEach
    void injectMapper() {
        // BaseService 泛型字段无法被 @InjectMocks 注入，手动注入
        org.springframework.test.util.ReflectionTestUtils.setField(service, "mapper", mapper);
    }

    private PayAlipayConfig config(Long id, String appId) {
        PayAlipayConfig config = new PayAlipayConfig();
        config.setId(id);
        config.setTenantCode("T001");
        config.setAppId(appId);
        return config;
    }

    @Test
    void shouldReturnConfigPage() {
        PayAlipayConfigDto dto = new PayAlipayConfigDto();
        dto.setCurrent(1L);
        dto.setSize(10L);
        Page<PayAlipayConfigDto> page = new Page<>(1, 10);
        page.addAll(List.of(dto));
        page.setTotal(1);
        when(mapper.getAlipayConfigList(dto)).thenReturn(page);

        PageData<PayAlipayConfigDto> result = service.getAlipayConfigPage(dto);

        assertEquals(1, result.getRecords().size());
        assertEquals(1L, result.getTotal());
    }

    @Test
    void shouldMaskMerchantPrivateKeyOnDetail() {
        PayAlipayConfig param = config(1L, "app-1");
        param.setMerchantPrivateKey("real-key");
        when(mapper.selectOneByEntity(param)).thenReturn(param);

        PayAlipayConfig result = service.getDetail(param);

        assertEquals("******", result.getMerchantPrivateKey());
    }

    @Test
    void shouldKeepBlankMerchantPrivateKeyOnDetail() {
        PayAlipayConfig param = config(1L, "app-1");
        when(mapper.selectOneByEntity(param)).thenReturn(param);

        PayAlipayConfig result = service.getDetail(param);

        assertEquals(null, result.getMerchantPrivateKey());
    }

    @Test
    void shouldRejectDetailWhenConfigNotExist() {
        PayAlipayConfig param = config(1L, "app-1");
        when(mapper.selectOneByEntity(param)).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class, () -> service.getDetail(param));
        assertEquals(ResultCode.RECORD_NOT_EXIST.getMessage(), ex.getMessage());
    }

    @Test
    void shouldInsertOnCreateWhenNoDuplicate() {
        PayAlipayConfig entity = config(null, "app-1");
        when(mapper.selectOneByEntity(org.mockito.ArgumentMatchers.any())).thenReturn(null);
        when(mapper.insert(entity)).thenReturn(1);

        PayAlipayConfig result = service.create(entity);

        assertSame(entity, result);
        verify(mapper).insert(entity);
    }

    @Test
    void shouldInsertOnCreateWhenSameId() {
        PayAlipayConfig entity = config(1L, "app-1");
        PayAlipayConfig dbConfig = config(1L, "app-1");
        when(mapper.selectOneByEntity(org.mockito.ArgumentMatchers.any())).thenReturn(dbConfig);
        when(mapper.insert(entity)).thenReturn(1);

        PayAlipayConfig result = service.create(entity);

        assertSame(entity, result);
    }

    @Test
    void shouldRejectCreateWhenDuplicate() {
        PayAlipayConfig entity = config(null, "app-1");
        PayAlipayConfig dbConfig = config(2L, "app-1");
        when(mapper.selectOneByEntity(org.mockito.ArgumentMatchers.any())).thenReturn(dbConfig);

        ValidationException ex = assertThrows(ValidationException.class, () -> service.create(entity));
        assertEquals(ResultCode.RECORD_DUPLICATE.getMessage(), ex.getMessage());
    }

    @Test
    void shouldRejectUpdateWhenConfigNotExist() {
        PayAlipayConfig entity = config(1L, "app-1");
        when(mapper.selectOneByEntity(org.mockito.ArgumentMatchers.any())).thenReturn(null);
        when(mapper.selectById(1L)).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class, () -> service.update(entity));
        assertEquals(ResultCode.RECORD_NOT_EXIST.getMessage(), ex.getMessage());
    }

    @Test
    void shouldSkipMaskedPrivateKeyOnUpdate() {
        PayAlipayConfig oldEntity = config(1L, "app-1");
        oldEntity.setMerchantPrivateKey("old-key");

        PayAlipayConfig entity = config(1L, "app-1");
        entity.setMerchantPrivateKey("******");
        entity.setAppId("app-2");

        when(mapper.selectOneByEntity(org.mockito.ArgumentMatchers.any())).thenReturn(null);
        when(mapper.selectById(1L)).thenReturn(oldEntity);

        PayAlipayConfig result = service.update(entity);

        assertEquals("old-key", result.getMerchantPrivateKey());
        assertEquals("app-2", result.getAppId());
        verify(mapper).updateByIdSelective(oldEntity);
    }

    @Test
    void shouldMergeAndChangePrivateKeyOnUpdate() {
        PayAlipayConfig oldEntity = config(1L, "app-1");
        oldEntity.setMerchantPrivateKey("old-key");

        PayAlipayConfig entity = config(1L, "app-1");
        entity.setMerchantPrivateKey("new-key");

        when(mapper.selectOneByEntity(org.mockito.ArgumentMatchers.any())).thenReturn(null);
        when(mapper.selectById(1L)).thenReturn(oldEntity);

        PayAlipayConfig result = service.update(entity);

        assertEquals("new-key", result.getMerchantPrivateKey());
        verify(mapper).updateByIdSelective(oldEntity);
    }

}
