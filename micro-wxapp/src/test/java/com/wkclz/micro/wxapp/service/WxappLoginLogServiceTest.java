package com.wkclz.micro.wxapp.service;

import com.wkclz.micro.wxapp.bean.entity.WxappLoginLog;
import com.wkclz.micro.wxapp.mapper.WxappLoginLogMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertSame;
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
    void createShouldInsertEntity() {
        WxappLoginLog entity = new WxappLoginLog();
        entity.setOpenId("openid");
        when(mapper.insert(entity)).thenReturn(1);

        assertSame(entity, service.create(entity));
        verify(mapper).insert(entity);
    }

}
