package com.wkclz.micro.msg.service;

import com.wkclz.core.identity.IdentityContext;
import com.wkclz.micro.msg.bean.entity.MsgUserSettings;
import com.wkclz.micro.msg.mapper.MsgUserSettingsMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 用户消息设置服务单元测试（mockStatic 登录态 + mock Mapper）
 * 覆盖：查询设置（已有/新建默认/指定 userCode）、保存设置
 */
@ExtendWith(MockitoExtension.class)
class MsgUserSettingsServiceTest {

    @Mock
    private MsgUserSettingsMapper mapper;

    private MsgUserSettingsService service;

    private MockedStatic<IdentityContext> identity;

    @BeforeEach
    void setUp() {
        service = new MsgUserSettingsService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
    }

    private void openIdentity() {
        identity = mockStatic(IdentityContext.class);
        identity.when(IdentityContext::getUserCode).thenReturn("U001");
    }

    @AfterEach
    void closeIdentity() {
        if (identity != null) {
            identity.close();
        }
        IdentityContext.clear();
    }

    private MsgUserSettings existing() {
        MsgUserSettings settings = new MsgUserSettings();
        settings.setId(9L);
        settings.setUserCode("U001");
        settings.setNotifyEvent("{\"a\":1}");
        settings.setNotifySystem("{\"b\":1}");
        return settings;
    }

    @Test
    void getUserSettingsShouldReturnExistingWhenFound() {
        MsgUserSettings found = existing();
        when(mapper.selectOneByEntity(any(MsgUserSettings.class))).thenReturn(found);

        MsgUserSettings result = service.getUserSettings("U001");

        assertSame(found, result);
        ArgumentCaptor<MsgUserSettings> captor = ArgumentCaptor.forClass(MsgUserSettings.class);
        verify(mapper).selectOneByEntity(captor.capture());
        assertEquals("U001", captor.getValue().getUserCode());
    }

    @Test
    void getUserSettingsShouldCreateDefaultWhenNotFound() {
        when(mapper.selectOneByEntity(any(MsgUserSettings.class))).thenReturn(null);
        when(mapper.insert(any(MsgUserSettings.class))).thenReturn(1);
        MsgUserSettings saved = existing();
        when(mapper.selectById(any())).thenReturn(saved);

        MsgUserSettings result = service.getUserSettings("U001");

        assertSame(saved, result);
        ArgumentCaptor<MsgUserSettings> captor = ArgumentCaptor.forClass(MsgUserSettings.class);
        verify(mapper).insert(captor.capture());
        assertEquals("U001", captor.getValue().getUserCode());
        assertEquals("{}", captor.getValue().getNotifyEvent());
        assertEquals("{}", captor.getValue().getNotifySystem());
    }

    @Test
    void getUserSettingsShouldFallbackToIdentityContext() {
        openIdentity();
        MsgUserSettings found = existing();
        when(mapper.selectOneByEntity(any(MsgUserSettings.class))).thenReturn(found);

        MsgUserSettings result = service.getUserSettings();

        assertSame(found, result);
        ArgumentCaptor<MsgUserSettings> captor = ArgumentCaptor.forClass(MsgUserSettings.class);
        verify(mapper).selectOneByEntity(captor.capture());
        assertEquals("U001", captor.getValue().getUserCode());
    }

    @Test
    void setUserSettingsShouldUpdateExistingSettings() {
        openIdentity();
        MsgUserSettings current = existing();
        when(mapper.selectOneByEntity(any(MsgUserSettings.class))).thenReturn(current);
        when(mapper.updateById(any(MsgUserSettings.class))).thenReturn(1);

        MsgUserSettings input = new MsgUserSettings();
        input.setNotifyEvent("{\"e\":1}");
        input.setNotifySystem("{\"s\":1}");

        Integer result = service.setUserSettings(input);

        assertEquals(1, result);
        assertEquals("{\"e\":1}", current.getNotifyEvent());
        assertEquals("{\"s\":1}", current.getNotifySystem());
        verify(mapper).updateById(current);
    }

}
