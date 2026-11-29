package com.wkclz.micro.wxmp.service;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.wxmp.bean.entity.WxmpConfig;
import com.wkclz.micro.wxmp.config.WxMpConfiguration;
import me.chanjar.weixin.common.api.WxConsts;
import me.chanjar.weixin.common.error.WxErrorException;
import me.chanjar.weixin.mp.api.WxMpMaterialService;
import me.chanjar.weixin.mp.api.WxMpMenuService;
import me.chanjar.weixin.mp.api.WxMpService;
import me.chanjar.weixin.mp.bean.material.WxMpMaterialFileBatchGetResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 微信素材/菜单服务单元测试（纯 Mockito，不发起真实微信调用）
 * 覆盖：素材列表查询、菜单设置（未配置/正常）、菜单删除
 */
@ExtendWith(MockitoExtension.class)
class WxMaterialServiceTest {

    @Mock
    private WxMpConfiguration wxMpConfiguration;
    @Mock
    private WxmpConfigService wxmpConfigService;
    @Mock
    private WxMpService mpService;
    @Mock
    private WxMpMaterialService materialService;
    @Mock
    private WxMpMenuService menuService;

    private WxMaterialService service;

    @BeforeEach
    void setUp() {
        service = new WxMaterialService();
        ReflectionTestUtils.setField(service, "wxMpConfiguration", wxMpConfiguration);
        ReflectionTestUtils.setField(service, "wxmpConfigService", wxmpConfigService);
    }

    @Test
    void batchGetMaterialShouldQueryImageMaterials() throws WxErrorException {
        when(wxMpConfiguration.getMpService("wx-app-1")).thenReturn(mpService);
        when(mpService.getMaterialService()).thenReturn(materialService);
        WxMpMaterialFileBatchGetResult result = new WxMpMaterialFileBatchGetResult();
        when(materialService.materialFileBatchGet(eq(WxConsts.MediaFileType.IMAGE), eq(0), eq(20)))
            .thenReturn(result);

        WxMpMaterialFileBatchGetResult actual = service.batchGetMaterial("wx-app-1", 0, 20);

        assertSame(result, actual);
    }

    @Test
    void updateMenuShouldThrowWhenMenuJsonNotConfigured() throws WxErrorException {
        when(wxMpConfiguration.getMpService("wx-app-1")).thenReturn(mpService);
        WxmpConfig config = new WxmpConfig();
        config.setAppId("wx-app-1");
        when(wxmpConfigService.getConfigByAppId("wx-app-1")).thenReturn(config);

        assertThrows(ValidationException.class, () -> service.updateMenu("wx-app-1"));
    }

    @Test
    void updateMenuShouldCreateMenuWithConfiguredJson() throws WxErrorException {
        when(wxMpConfiguration.getMpService("wx-app-1")).thenReturn(mpService);
        WxmpConfig config = new WxmpConfig();
        config.setAppId("wx-app-1");
        config.setMpMenuJson("{\"button\":[]}");
        when(wxmpConfigService.getConfigByAppId("wx-app-1")).thenReturn(config);
        when(mpService.getMenuService()).thenReturn(menuService);
        when(menuService.menuCreate("{\"button\":[]}")).thenReturn("ok");

        String result = service.updateMenu("wx-app-1");

        assertEquals("ok", result);
    }

    @Test
    void deleteMenuShouldDelegateToMenuService() throws WxErrorException {
        when(wxMpConfiguration.getMpService("wx-app-1")).thenReturn(mpService);
        when(mpService.getMenuService()).thenReturn(menuService);

        service.deleteMenu("wx-app-1");

        verify(menuService).menuDelete();
    }

}
