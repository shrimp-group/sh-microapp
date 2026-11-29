package com.wkclz.micro.wxmp.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.wxmp.bean.dto.WxMpAppInfo;
import com.wkclz.micro.wxmp.bean.entity.WxmpConfig;
import com.wkclz.micro.wxmp.mapper.WxmpConfigMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 公众号配置服务单元测试（纯 Mockito，不依赖 Spring 上下文）
 * 覆盖：AppInfo 查询、getConfigByAppId 校验、分页查询、详情脱敏、
 * create/update 的重复校验分支与敏感字段置空分支
 */
@ExtendWith(MockitoExtension.class)
class WxmpConfigServiceTest {

    @Mock
    private WxmpConfigMapper mapper;

    private WxmpConfigService service;

    @BeforeEach
    void setUp() {
        service = new WxmpConfigService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
    }

    @Test
    void getWxMpAppInfoShouldDelegateToMapper() {
        WxMpAppInfo param = new WxMpAppInfo();
        param.setAppId("wx-app-1");
        WxMpAppInfo info = new WxMpAppInfo();
        info.setAppId("wx-app-1");
        when(mapper.getWxMpAppInfo(param)).thenReturn(info);

        WxMpAppInfo result = service.getWxMpAppInfo(param);

        assertSame(info, result);
    }

    @Test
    void getConfigByAppIdShouldThrowWhenAppIdBlank() {
        ValidationException ex = assertThrows(ValidationException.class, () -> service.getConfigByAppId(" "));
        assertEquals("appId 不能为空", ex.getMessage());
    }

    @Test
    void getConfigByAppIdShouldThrowWhenConfigNotFound() {
        when(mapper.selectOneByEntity(any(WxmpConfig.class))).thenReturn(null);
        assertThrows(ValidationException.class, () -> service.getConfigByAppId("wx-none"));
    }

    @Test
    void getConfigByAppIdShouldReturnConfigWhenExisted() {
        WxmpConfig config = new WxmpConfig();
        config.setAppId("wx-app-1");
        when(mapper.selectOneByEntity(any(WxmpConfig.class))).thenReturn(config);

        WxmpConfig result = service.getConfigByAppId("wx-app-1");

        assertSame(config, result);
    }

    @Test
    void getConfigPageShouldReturnPageData() {
        WxmpConfig entity = new WxmpConfig();
        WxmpConfig record = new WxmpConfig();
        record.setAppId("wx-app-1");
        Page<WxmpConfig> page = new Page<>(1, 10);
        page.addAll(List.of(record));
        page.setTotal(1);
        when(mapper.getConfigList(entity)).thenReturn(page);

        PageData<WxmpConfig> result = service.getConfigPage(entity);

        assertEquals(1, result.getRecords().size());
        assertEquals(1L, result.getTotal());
    }

    @Test
    void getConfigInfoShouldThrowWhenRecordNotExist() {
        when(mapper.selectOneByEntity(any(WxmpConfig.class))).thenReturn(null);
        WxmpConfig entity = new WxmpConfig();
        entity.setId(9L);
        assertThrows(ValidationException.class, () -> service.getConfigInfo(entity));
    }

    @Test
    void getConfigInfoShouldMaskAllSecretFields() {
        WxmpConfig config = new WxmpConfig();
        config.setAppSecret("plain-secret");
        config.setMpToken("plain-token");
        config.setAesKey("plain-aes");
        config.setCertPem("plain-cert");
        config.setKeyPem("plain-key");
        when(mapper.selectOneByEntity(any(WxmpConfig.class))).thenReturn(config);

        WxmpConfig result = service.getConfigInfo(new WxmpConfig());

        assertEquals("******", result.getAppSecret());
        assertEquals("******", result.getMpToken());
        assertEquals("******", result.getAesKey());
        assertEquals("******", result.getCertPem());
        assertEquals("******", result.getKeyPem());
    }

    @Test
    void createShouldInsertWhenAppIdBlank() {
        WxmpConfig entity = new WxmpConfig();
        when(mapper.insert(entity)).thenReturn(1);

        WxmpConfig result = service.create(entity);

        assertSame(entity, result);
        verify(mapper).insert(entity);
    }

    @Test
    void createShouldInsertWhenDuplicateNotExisted() {
        WxmpConfig entity = new WxmpConfig();
        entity.setAppId("wx-new");
        when(mapper.selectOneByEntity(any(WxmpConfig.class))).thenReturn(null);
        when(mapper.insert(entity)).thenReturn(1);

        assertSame(entity, service.create(entity));
    }

    @Test
    void createShouldInsertWhenDuplicateSameId() {
        WxmpConfig entity = new WxmpConfig();
        entity.setId(1L);
        entity.setAppId("wx-dup");
        WxmpConfig existed = new WxmpConfig();
        existed.setId(1L);
        when(mapper.selectOneByEntity(any(WxmpConfig.class))).thenReturn(existed);
        when(mapper.insert(entity)).thenReturn(1);

        assertSame(entity, service.create(entity));
    }

    @Test
    void createShouldThrowWhenAppIdDuplicated() {
        WxmpConfig entity = new WxmpConfig();
        entity.setId(2L);
        entity.setAppId("wx-dup");
        WxmpConfig existed = new WxmpConfig();
        existed.setId(1L);
        when(mapper.selectOneByEntity(any(WxmpConfig.class))).thenReturn(existed);

        assertThrows(ValidationException.class, () -> service.create(entity));
    }

    @Test
    void updateShouldThrowWhenRecordNotExist() {
        WxmpConfig entity = new WxmpConfig();
        entity.setId(9L);
        entity.setAppId("wx-app-1");
        when(mapper.selectOneByEntity(any(WxmpConfig.class))).thenReturn(null);
        when(mapper.selectById(9L)).thenReturn(null);

        assertThrows(ValidationException.class, () -> service.update(entity));
    }

    @Test
    void updateShouldClearMaskedSecretFieldsAndCopy() {
        WxmpConfig oldEntity = new WxmpConfig();
        oldEntity.setId(1L);
        oldEntity.setAppId("wx-app-1");
        oldEntity.setAppSecret("old-secret");
        oldEntity.setMpToken("old-token");

        WxmpConfig entity = new WxmpConfig();
        entity.setId(1L);
        entity.setAppId("wx-app-1");
        // 敏感字段占位符与空值：置空避免覆盖旧值
        entity.setAppSecret("******");
        entity.setMpToken("");
        entity.setAesKey("******");
        entity.setCertPem("");
        entity.setKeyPem("******");
        entity.setMpMenuJson("{}");
        when(mapper.selectOneByEntity(any(WxmpConfig.class))).thenReturn(oldEntity);
        when(mapper.selectById(1L)).thenReturn(oldEntity);
        when(mapper.updateByIdSelective(any(WxmpConfig.class))).thenReturn(1);

        WxmpConfig result = service.update(entity);

        assertSame(oldEntity, result);
        assertEquals("old-secret", result.getAppSecret());
        assertEquals("old-token", result.getMpToken());
        assertEquals("{}", result.getMpMenuJson());
        verify(mapper).updateByIdSelective(oldEntity);
    }

    @Test
    void updateShouldKeepPlainSecretValues() {
        WxmpConfig oldEntity = new WxmpConfig();
        oldEntity.setId(1L);
        oldEntity.setAppId("wx-app-1");

        WxmpConfig entity = new WxmpConfig();
        entity.setId(1L);
        entity.setAppId("wx-app-1");
        entity.setAppSecret("new-secret");
        when(mapper.selectOneByEntity(any(WxmpConfig.class))).thenReturn(oldEntity);
        when(mapper.selectById(1L)).thenReturn(oldEntity);
        when(mapper.updateByIdSelective(any(WxmpConfig.class))).thenReturn(1);

        WxmpConfig result = service.update(entity);

        assertEquals("new-secret", result.getAppSecret());
    }

    @Test
    void duplicateCheckShouldCompareById() {
        // update 场景下 param.id 与 entity.id 相同时直接通过（第三个 return 分支）
        WxmpConfig entity = new WxmpConfig();
        entity.setId(7L);
        entity.setAppId("wx-same");
        WxmpConfig existed = new WxmpConfig();
        existed.setId(7L);
        when(mapper.selectOneByEntity(any(WxmpConfig.class))).thenReturn(existed);
        when(mapper.selectById(7L)).thenReturn(existed);
        when(mapper.updateByIdSelective(any(WxmpConfig.class))).thenReturn(1);

        WxmpConfig result = service.update(entity);

        assertSame(existed, result);
        ArgumentCaptor<WxmpConfig> captor = ArgumentCaptor.forClass(WxmpConfig.class);
        verify(mapper).updateByIdSelective(captor.capture());
        assertEquals(7L, captor.getValue().getId());
    }

}
