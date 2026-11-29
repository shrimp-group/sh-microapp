package com.wkclz.micro.wxapp.service;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.wxapp.bean.entity.WxappLoginLog;
import com.wkclz.micro.wxapp.mapper.WxappLoginLogMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 小程序登录日志服务单元测试（mock mapper）
 */
@ExtendWith(MockitoExtension.class)
class WxappLoginLogServiceTest {

    @Mock
    private WxappLoginLogMapper mapper;

    private WxappLoginLogService service;

    @BeforeEach
    void setUp() {
        service = new WxappLoginLogService();
        // BaseService 泛型 mapper 字段无法通过 @InjectMocks 注入，手动注入
        ReflectionTestUtils.setField(service, "mapper", mapper);
    }

    @Test
    void exampleShouldDelegateToMapper() {
        when(mapper.example()).thenReturn(1L);

        assertEquals(1L, service.example());
    }

    @Test
    void createShouldInsertEntity() {
        WxappLoginLog entity = new WxappLoginLog();
        entity.setOpenId("openid");
        when(mapper.insert(entity)).thenReturn(1);

        assertSame(entity, service.create(entity));
        verify(mapper).insert(entity);
    }

    @Test
    void updateShouldThrowWhenRecordMissing() {
        WxappLoginLog entity = new WxappLoginLog();
        entity.setId(1L);
        when(mapper.selectById(any())).thenReturn(null);

        assertThrows(ValidationException.class, () -> service.update(entity));
    }

    @Test
    void updateShouldCopyIfNotNullAndSelectiveUpdate() {
        WxappLoginLog entity = new WxappLoginLog();
        entity.setId(1L);
        entity.setLoginIp("10.0.0.1");
        WxappLoginLog existing = new WxappLoginLog();
        existing.setId(1L);
        existing.setLoginIp("127.0.0.1");
        when(mapper.selectById(any())).thenReturn(existing);
        when(mapper.updateByIdSelective(any(WxappLoginLog.class))).thenReturn(1);

        WxappLoginLog updated = service.update(entity);

        assertEquals("10.0.0.1", updated.getLoginIp());
        verify(mapper).updateByIdSelective(any(WxappLoginLog.class));
    }

}
