package com.wkclz.micro.pay.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.core.enums.ResultCode;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.pay.bean.dto.PayWxpayConfigDto;
import com.wkclz.micro.pay.bean.entity.PayWxpayConfig;
import com.wkclz.micro.pay.mapper.PayWxpayConfigMapper;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 微信支付配置服务单元测试（纯 Mockito，不依赖 Spring 上下文）
 */
@ExtendWith(MockitoExtension.class)
class PayWxpayConfigServiceTest {

    @Mock
    private PayWxpayConfigMapper mapper;

    @InjectMocks
    private PayWxpayConfigService service;

    @BeforeEach
    void injectMapper() {
        // BaseService 泛型字段无法被 @InjectMocks 注入，手动注入
        org.springframework.test.util.ReflectionTestUtils.setField(service, "mapper", mapper);
    }

    private PayWxpayConfig config(Long id, String appId) {
        PayWxpayConfig config = new PayWxpayConfig();
        config.setId(id);
        config.setTenantCode("T001");
        config.setAppId(appId);
        return config;
    }

    @Test
    void shouldReturnConfigPage() {
        PayWxpayConfigDto dto = new PayWxpayConfigDto();
        dto.setCurrent(1L);
        dto.setSize(10L);
        Page<PayWxpayConfigDto> page = new Page<>(1, 10);
        page.addAll(List.of(dto));
        page.setTotal(1);
        when(mapper.getWxpayConfigList(dto)).thenReturn(page);

        PageData<PayWxpayConfigDto> result = service.getWxpayConfigPage(dto);

        assertEquals(1, result.getRecords().size());
    }

    @Test
    void shouldMaskSecretFieldsOnDetail() {
        PayWxpayConfig param = config(1L, "wx-1");
        param.setApiclientKey("key");
        param.setApiclientCert("cert");
        param.setMchV3Key("v3key");
        when(mapper.selectOneByEntity(param)).thenReturn(param);

        PayWxpayConfig result = service.getDetail(param);

        assertEquals("******", result.getApiclientKey());
        assertEquals("******", result.getApiclientCert());
        assertEquals("******", result.getMchV3Key());
    }

    @Test
    void shouldRejectDetailWhenConfigNotExist() {
        PayWxpayConfig param = config(1L, "wx-1");
        when(mapper.selectOneByEntity(param)).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class, () -> service.getDetail(param));
        assertEquals(ResultCode.RECORD_NOT_EXIST.getMessage(), ex.getMessage());
    }

    @Test
    void shouldInsertOnCreateWhenNoDuplicate() {
        PayWxpayConfig entity = config(null, "wx-1");
        when(mapper.selectOneByEntity(any())).thenReturn(null);
        when(mapper.insert(entity)).thenReturn(1);

        PayWxpayConfig result = service.create(entity);

        assertSame(entity, result);
        verify(mapper).insert(entity);
    }

    @Test
    void shouldInsertOnCreateWhenSameId() {
        PayWxpayConfig entity = config(1L, "wx-1");
        when(mapper.selectOneByEntity(any())).thenReturn(config(1L, "wx-1"));
        when(mapper.insert(entity)).thenReturn(1);

        PayWxpayConfig result = service.create(entity);

        assertSame(entity, result);
    }

    @Test
    void shouldRejectCreateWhenDuplicate() {
        PayWxpayConfig entity = config(null, "wx-1");
        when(mapper.selectOneByEntity(any())).thenReturn(config(2L, "wx-1"));

        ValidationException ex = assertThrows(ValidationException.class, () -> service.create(entity));
        assertEquals(ResultCode.RECORD_DUPLICATE.getMessage(), ex.getMessage());
    }

    @Test
    void shouldRejectUpdateWhenConfigNotExist() {
        PayWxpayConfig entity = config(1L, "wx-1");
        when(mapper.selectOneByEntity(any())).thenReturn(null);
        when(mapper.selectById(1L)).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class, () -> service.update(entity));
        assertEquals(ResultCode.RECORD_NOT_EXIST.getMessage(), ex.getMessage());
    }

    @Test
    void shouldSkipMaskedSecretsOnUpdate() {
        PayWxpayConfig oldEntity = config(1L, "wx-1");
        oldEntity.setApiclientKey("old-key");
        oldEntity.setApiclientCert("old-cert");
        oldEntity.setMchV3Key("old-v3");

        PayWxpayConfig entity = config(1L, "wx-1");
        entity.setApiclientKey("******");
        entity.setApiclientCert("******");
        entity.setMchV3Key("******");

        when(mapper.selectOneByEntity(any())).thenReturn(null);
        when(mapper.selectById(1L)).thenReturn(oldEntity);

        PayWxpayConfig result = service.update(entity);

        assertEquals("old-key", result.getApiclientKey());
        assertEquals("old-cert", result.getApiclientCert());
        assertEquals("old-v3", result.getMchV3Key());
        verify(mapper).updateByIdSelective(oldEntity);
    }

    @Test
    void shouldMergeSecretsOnUpdate() {
        PayWxpayConfig oldEntity = config(1L, "wx-1");
        PayWxpayConfig entity = config(1L, "wx-1");
        entity.setApiclientKey("new-key");
        entity.setApiclientCert("new-cert");
        entity.setMchV3Key("new-v3");

        when(mapper.selectOneByEntity(any())).thenReturn(null);
        when(mapper.selectById(1L)).thenReturn(oldEntity);

        PayWxpayConfig result = service.update(entity);

        assertEquals("new-key", result.getApiclientKey());
        assertEquals("new-cert", result.getApiclientCert());
        assertEquals("new-v3", result.getMchV3Key());
        verify(mapper).updateByIdSelective(oldEntity);
    }

}
