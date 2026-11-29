package com.wkclz.micro.msg.rest;

import com.wkclz.core.base.R;
import com.wkclz.micro.msg.bean.entity.MsgUserSettings;
import com.wkclz.micro.msg.bean.req.MsgUserSettingsSaveReq;
import com.wkclz.micro.msg.bean.resp.MsgUserSettingsResp;
import com.wkclz.micro.msg.service.MsgUserSettingsService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 个人消息设置 REST 单元测试（mock Service，验证参数转发与 Resp 组装）
 */
@ExtendWith(MockitoExtension.class)
class PersonalUserSettingsRestTest {

    @Mock
    private MsgUserSettingsService msgUserSettingsService;

    @InjectMocks
    private PersonalUserSettingsRest rest;

    @Test
    void personalMsgSettingsShouldReturnResp() {
        MsgUserSettings settings = new MsgUserSettings();
        settings.setNotifyEvent("{\"e\":1}");
        settings.setNotifySystem("{\"s\":1}");
        when(msgUserSettingsService.getUserSettings()).thenReturn(settings);

        R<MsgUserSettingsResp> result = rest.personalMsgSettings();

        assertEquals("{\"e\":1}", result.getData().getNotifyEvent());
        assertEquals("{\"s\":1}", result.getData().getNotifySystem());
        verify(msgUserSettingsService).getUserSettings();
    }

    @Test
    void personalMsgSettingsSaveShouldConvertAndDelegate() {
        MsgUserSettingsSaveReq req = new MsgUserSettingsSaveReq();
        req.setNotifyEvent("{\"e\":1}");
        req.setNotifySystem("{\"s\":1}");
        when(msgUserSettingsService.setUserSettings(any(MsgUserSettings.class))).thenReturn(1);

        R<Integer> result = rest.personalMsgSettingsSave(req);

        assertEquals(1, result.getData());
        ArgumentCaptor<MsgUserSettings> captor = ArgumentCaptor.forClass(MsgUserSettings.class);
        verify(msgUserSettingsService).setUserSettings(captor.capture());
        assertEquals("{\"e\":1}", captor.getValue().getNotifyEvent());
        assertEquals("{\"s\":1}", captor.getValue().getNotifySystem());
    }

}
