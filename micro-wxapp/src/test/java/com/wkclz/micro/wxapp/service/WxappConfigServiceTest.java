package com.wkclz.micro.wxapp.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.wxapp.bean.entity.WxappConfig;
import com.wkclz.micro.wxapp.bean.vo.WxMaAppInfo;
import com.wkclz.micro.wxapp.mapper.WxappConfigMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 小程序配置服务单元测试（mock mapper，覆盖分页/详情脱敏/创建/更新/查重分支）
 */
@ExtendWith(MockitoExtension.class)
class WxappConfigServiceTest {

    @Mock
    private WxappConfigMapper mapper;

    private WxappConfigService service;

    @BeforeEach
    void setUp() {
        service = new WxappConfigService();
        // BaseService 泛型 mapper 字段无法通过 @InjectMocks 注入，手动注入
        ReflectionTestUtils.setField(service, "mapper", mapper);
    }

    private Page<WxappConfig> configPage() {
        WxappConfig config = new WxappConfig();
        config.setAppId("wx0123456789abcdef01");
        Page<WxappConfig> page = new Page<>(1, 10);
        page.addAll(List.of(config));
        page.setTotal(1);
        return page;
    }

    @Test
    void getWxMaAppInfoShouldDelegateToMapper() {
        WxMaAppInfo param = new WxMaAppInfo();
        WxMaAppInfo expected = new WxMaAppInfo();
        expected.setAppId("wx0123456789abcdef01");
        when(mapper.getWxMaAppInfo(param)).thenReturn(expected);

        WxMaAppInfo actual = service.getWxMaAppInfo(param);

        assertSame(expected, actual);
    }

    @Test
    void getConfigPageShouldWrapPageHelperResult() {
        when(mapper.getConfigList(any(WxappConfig.class))).thenReturn(configPage());
        WxappConfig param = new WxappConfig();
        param.setCurrent(1L);
        param.setSize(10L);

        PageData<WxappConfig> pageData = service.getConfigPage(param);

        assertEquals(1, pageData.getRecords().size());
        assertEquals(1L, pageData.getTotal());
    }

    @Test
    void getConfigInfoShouldThrowWhenRecordMissing() {
        when(mapper.selectOneByEntity(any(WxappConfig.class))).thenReturn(null);

        assertThrows(ValidationException.class, () -> service.getConfigInfo(new WxappConfig()));
    }

    @Test
    void getConfigInfoShouldMaskSensitiveFields() {
        WxappConfig config = new WxappConfig();
        config.setAppSecret("s");
        config.setAppToken("t");
        config.setAesKey("a");
        config.setCertPem("c");
        config.setKeyPem("k");
        when(mapper.selectOneByEntity(any(WxappConfig.class))).thenReturn(config);

        WxappConfig masked = service.getConfigInfo(new WxappConfig());

        assertEquals("******", masked.getAppSecret());
        assertEquals("******", masked.getAppToken());
        assertEquals("******", masked.getAesKey());
        assertEquals("******", masked.getCertPem());
        assertEquals("******", masked.getKeyPem());
    }

    @Test
    void getConfigInfoShouldKeepBlankFieldsUnmasked() {
        WxappConfig config = new WxappConfig();
        when(mapper.selectOneByEntity(any(WxappConfig.class))).thenReturn(config);

        WxappConfig masked = service.getConfigInfo(new WxappConfig());

        assertNotNull(masked);
        assertNull(masked.getAppSecret());
    }

    @Test
    void createShouldInsertWhenAppIdBlank() {
        WxappConfig entity = new WxappConfig();
        when(mapper.insert(entity)).thenReturn(1);

        WxappConfig created = service.create(entity);

        assertSame(entity, created);
        verify(mapper).insert(entity);
    }

    @Test
    void createShouldInsertWhenDuplicateNotFound() {
        WxappConfig entity = new WxappConfig();
        entity.setAppId("wx0123456789abcdef01");
        when(mapper.selectOneByEntity(any(WxappConfig.class))).thenReturn(null);
        when(mapper.insert(entity)).thenReturn(1);

        assertSame(entity, service.create(entity));
    }

    @Test
    void createShouldInsertWhenDuplicateSameId() {
        WxappConfig entity = new WxappConfig();
        entity.setAppId("wx0123456789abcdef01");
        entity.setId(1L);
        WxappConfig existing = new WxappConfig();
        existing.setId(1L);
        when(mapper.selectOneByEntity(any(WxappConfig.class))).thenReturn(existing);
        when(mapper.insert(entity)).thenReturn(1);

        assertSame(entity, service.create(entity));
    }

    @Test
    void createShouldRejectDuplicateDifferentId() {
        WxappConfig entity = new WxappConfig();
        entity.setAppId("wx0123456789abcdef01");
        WxappConfig existing = new WxappConfig();
        existing.setId(2L);
        when(mapper.selectOneByEntity(any(WxappConfig.class))).thenReturn(existing);

        assertThrows(ValidationException.class, () -> service.create(entity));
    }

    @Test
    void updateShouldThrowWhenRecordMissing() {
        WxappConfig entity = new WxappConfig();
        entity.setAppId("wx0123456789abcdef01");
        when(mapper.selectOneByEntity(any(WxappConfig.class))).thenReturn(null);
        when(mapper.selectById(any())).thenReturn(null);

        assertThrows(ValidationException.class, () -> service.update(entity));
    }

    @Test
    void updateShouldNullOutMaskedAndBlankFields() {
        WxappConfig entity = new WxappConfig();
        entity.setId(1L);
        entity.setAppId("wx0123456789abcdef01");
        entity.setAppSecret("******");
        entity.setAppToken("");
        entity.setAesKey("******");
        entity.setCertPem("");
        entity.setKeyPem("******");
        WxappConfig existing = new WxappConfig();
        existing.setId(1L);
        existing.setAppSecret("real-secret");
        existing.setAppToken("real-token");
        existing.setAesKey("real-aes");
        existing.setCertPem("real-cert");
        existing.setKeyPem("real-key");
        when(mapper.selectOneByEntity(any(WxappConfig.class))).thenReturn(existing);
        when(mapper.selectById(any())).thenReturn(existing);
        when(mapper.updateByIdSelective(any(WxappConfig.class))).thenReturn(1);

        WxappConfig updated = service.update(entity);

        // 掩码/空值输入表示"保持原值"，copyIfNotNull 不覆盖
        assertEquals("real-secret", updated.getAppSecret());
        assertEquals("real-token", updated.getAppToken());
        assertEquals("real-aes", updated.getAesKey());
        assertEquals("real-cert", updated.getCertPem());
        assertEquals("real-key", updated.getKeyPem());
        verify(mapper).updateByIdSelective(any(WxappConfig.class));
    }

    @Test
    void updateShouldKeepRealValues() {
        WxappConfig entity = new WxappConfig();
        entity.setId(1L);
        entity.setAppId("wx0123456789abcdef01");
        entity.setAppSecret("new-secret");
        entity.setAppToken("new-token");
        entity.setAesKey("new-aes");
        entity.setCertPem("new-cert");
        entity.setKeyPem("new-key");
        WxappConfig existing = new WxappConfig();
        existing.setId(1L);
        when(mapper.selectOneByEntity(any(WxappConfig.class))).thenReturn(existing);
        when(mapper.selectById(any())).thenReturn(existing);
        when(mapper.updateByIdSelective(any(WxappConfig.class))).thenReturn(1);

        WxappConfig updated = service.update(entity);

        assertEquals("new-secret", updated.getAppSecret());
        assertEquals("new-token", updated.getAppToken());
        assertEquals("new-aes", updated.getAesKey());
        assertEquals("new-cert", updated.getCertPem());
        assertEquals("new-key", updated.getKeyPem());
    }

}
