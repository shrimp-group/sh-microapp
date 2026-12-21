package com.wkclz.micro.config.manager.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.config.client.bean.enums.ConfigType;
import com.wkclz.micro.config.client.event.ConfigRefreshEvent;
import com.wkclz.micro.config.client.service.ConfigSnapshotHolder;
import com.wkclz.micro.config.manager.bean.entity.ConfigHistory;
import com.wkclz.micro.config.manager.bean.entity.ConfigItem;
import com.wkclz.micro.config.manager.bean.req.ConfigItemCreateReq;
import com.wkclz.micro.config.manager.bean.req.ConfigItemPageReq;
import com.wkclz.micro.config.manager.bean.req.ConfigItemRemoveReq;
import com.wkclz.micro.config.manager.bean.req.ConfigItemUpdateReq;
import com.wkclz.micro.config.manager.bean.resp.ConfigItemCreateResp;
import com.wkclz.micro.config.manager.bean.resp.ConfigItemPageResp;
import com.wkclz.micro.config.manager.helper.ConfigVerifyHelper;
import com.wkclz.micro.config.manager.mapper.ConfigHistoryMapper;
import com.wkclz.micro.config.manager.mapper.ConfigItemMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 配置项维护服务单元测试（纯 Mockito，不依赖 Spring 上下文）
 * BaseService 泛型 mapper 字段无法由 @InjectMocks 注入，通过 ReflectionTestUtils 手动注入；
 * 事务同步在测试中手动 init/触发 afterCommit，验证快照同步与事件发布的提交后时序
 */
@ExtendWith(MockitoExtension.class)
class ConfigItemServiceTest {

    @Mock
    private ConfigItemMapper mapper;
    @Mock
    private ConfigHistoryMapper historyMapper;
    @Mock
    private ConfigSnapshotHolder snapshotHolder;
    @Mock
    private ApplicationEventPublisher publisher;

    private ConfigItemService service;

    @BeforeEach
    void setUp() {
        service = new ConfigItemService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        ReflectionTestUtils.setField(service, "historyMapper", historyMapper);
        ReflectionTestUtils.setField(service, "configSnapshotHolder", snapshotHolder);
        ReflectionTestUtils.setField(service, "publisher", publisher);
        ReflectionTestUtils.setField(service, "verifyHelper", new ConfigVerifyHelper());
        TransactionSynchronizationManager.initSynchronization();
    }

    @AfterEach
    void tearDown() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    private void triggerAfterCommit() {
        for (TransactionSynchronization synchronization : TransactionSynchronizationManager.getSynchronizations()) {
            synchronization.afterCommit();
        }
        TransactionSynchronizationManager.clearSynchronization();
    }

    private ConfigItemCreateReq createReq() {
        ConfigItemCreateReq req = new ConfigItemCreateReq();
        req.setConfigKey("greeting.name");
        req.setConfigValue("hello");
        req.setDescription("问候语");
        return req;
    }

    private ConfigItem existing() {
        ConfigItem item = new ConfigItem();
        item.setId(1L);
        item.setConfigKey("greeting.name");
        item.setConfigValue("old");
        item.setConfigType("STRING");
        item.setNullable(1);
        item.setSort(2);
        item.setVerifyRegex("^\\d+$");
        item.setVersion(3);
        item.setDescription("d");
        return item;
    }

    private ConfigItemUpdateReq updateReq() {
        ConfigItemUpdateReq req = new ConfigItemUpdateReq();
        req.setId(1L);
        req.setVersion(3);
        req.setConfigKey("hacked.key");
        req.setConfigValue("new");
        req.setDescription("新描述");
        req.setSort(5);
        return req;
    }

    private ConfigItemRemoveReq removeReq() {
        ConfigItemRemoveReq req = new ConfigItemRemoveReq();
        req.setId(1L);
        return req;
    }

    @Test
    void createShouldInsertWriteHistoryAndNotifyAfterCommit() {
        when(mapper.selectCountByKey("greeting.name")).thenReturn(0L);
        doAnswer(inv -> {
            ConfigItem item = inv.getArgument(0);
            item.setId(7L);
            return 1;
        }).when(mapper).insert(any(ConfigItem.class));

        ConfigItemCreateResp resp = service.create(createReq());

        assertEquals(7L, resp.getId());
        assertEquals("greeting.name", resp.getConfigKey());
        ArgumentCaptor<ConfigHistory> historyCaptor = ArgumentCaptor.forClass(ConfigHistory.class);
        verify(historyMapper).insert(historyCaptor.capture());
        assertEquals("greeting.name", historyCaptor.getValue().getConfigKey());
        assertNull(historyCaptor.getValue().getOldValue());
        assertEquals("hello", historyCaptor.getValue().getNewValue());
        assertEquals("CREATE", historyCaptor.getValue().getAction());

        // 提交前不同步快照、不发事件
        verify(snapshotHolder, never()).update(anyString(), any(), any());
        verify(publisher, never()).publishEvent(any(ConfigRefreshEvent.class));
        triggerAfterCommit();
        verify(snapshotHolder).update("greeting.name", "hello", ConfigType.STRING);
        ArgumentCaptor<ConfigRefreshEvent> eventCaptor = ArgumentCaptor.forClass(ConfigRefreshEvent.class);
        verify(publisher).publishEvent(eventCaptor.capture());
        assertEquals(Set.of("greeting.name"), eventCaptor.getValue().getKeys());
    }

    @Test
    void createShouldApplyDefaultsAndTrimKey() {
        // 类型默认 STRING、nullable 默认可空、sort 默认 0；键 trim 后落库
        when(mapper.selectCountByKey("app.flag")).thenReturn(0L);
        ConfigItemCreateReq req = new ConfigItemCreateReq();
        req.setConfigKey(" app.flag ");
        req.setConfigValue("1");

        service.create(req);

        ArgumentCaptor<ConfigItem> captor = ArgumentCaptor.forClass(ConfigItem.class);
        verify(mapper).insert(captor.capture());
        assertEquals("app.flag", captor.getValue().getConfigKey());
        assertEquals("STRING", captor.getValue().getConfigType());
        assertEquals(1, captor.getValue().getNullable());
        assertEquals(0, captor.getValue().getSort());
    }

    @Test
    void createShouldNormalizeExplicitType() {
        // 显式类型（忽略大小写）经 ConfigType.of 归一为枚举名；显式 sort 透传
        when(mapper.selectCountByKey("app.flag")).thenReturn(0L);
        ConfigItemCreateReq req = new ConfigItemCreateReq();
        req.setConfigKey("app.flag");
        req.setConfigValue("1");
        req.setConfigType("string");
        req.setSort(3);

        service.create(req);

        ArgumentCaptor<ConfigItem> captor = ArgumentCaptor.forClass(ConfigItem.class);
        verify(mapper).insert(captor.capture());
        assertEquals("STRING", captor.getValue().getConfigType());
        assertEquals(3, captor.getValue().getSort());
    }

    @Test
    void createShouldRejectBlankKey() {
        ConfigItemCreateReq req = createReq();
        req.setConfigKey("  ");
        assertEquals("配置键不能为空", assertThrows(ValidationException.class, () -> service.create(req)).getMessage());
        req.setConfigKey(null);
        assertThrows(ValidationException.class, () -> service.create(req));
        verify(mapper, never()).insert(any(ConfigItem.class));
        verify(historyMapper, never()).insert(any(ConfigHistory.class));
    }

    @Test
    void createShouldRejectInvalidKeyFormat() {
        // 数字开头 / 超长均拒绝，且不查唯一性不落库
        ConfigItemCreateReq req = createReq();
        req.setConfigKey("1abc");
        assertTrue(assertThrows(ValidationException.class, () -> service.create(req)).getMessage().contains("配置键"));
        req.setConfigKey("a".repeat(129));
        assertThrows(ValidationException.class, () -> service.create(req));
        verify(mapper, never()).selectCountByKey(anyString());
        verify(mapper, never()).insert(any(ConfigItem.class));
    }

    @Test
    void createShouldRejectDuplicateKey() {
        // 已存在（含已逻辑删除记录）拒绝，不写历史
        when(mapper.selectCountByKey("greeting.name")).thenReturn(1L);

        ValidationException ex = assertThrows(ValidationException.class, () -> service.create(createReq()));

        assertTrue(ex.getMessage().contains("已存在"));
        verify(mapper, never()).insert(any(ConfigItem.class));
        verify(historyMapper, never()).insert(any(ConfigHistory.class));
    }

    @Test
    void createShouldRejectInvalidType() {
        when(mapper.selectCountByKey("greeting.name")).thenReturn(0L);
        ConfigItemCreateReq req = createReq();
        req.setConfigType("WRONG");

        assertTrue(assertThrows(ValidationException.class, () -> service.create(req)).getMessage()
            .contains("不支持的配置类型"));
        verify(mapper, never()).insert(any(ConfigItem.class));
    }

    @Test
    void createShouldRejectVerifyChainFailure() {
        // nullable=0 且值为空：校验链拒绝，不落库不写历史
        when(mapper.selectCountByKey("greeting.name")).thenReturn(0L);
        ConfigItemCreateReq req = createReq();
        req.setNullable(0);
        req.setConfigValue(null);

        ValidationException ex = assertThrows(ValidationException.class, () -> service.create(req));

        assertTrue(ex.getMessage().contains("不可为空"));
        verify(mapper, never()).insert(any(ConfigItem.class));
        verify(historyMapper, never()).insert(any(ConfigHistory.class));
    }

    @Test
    void createShouldTranslateDuplicateKeyOnInsert() {
        // 并发落库唯一索引冲突：转"已存在"，不写历史不注册通知
        when(mapper.selectCountByKey("greeting.name")).thenReturn(0L);
        when(mapper.insert(any(ConfigItem.class))).thenThrow(new DuplicateKeyException("uk_config_key"));

        ValidationException ex = assertThrows(ValidationException.class, () -> service.create(createReq()));

        assertTrue(ex.getMessage().contains("已存在"));
        verify(historyMapper, never()).insert(any(ConfigHistory.class));
        triggerAfterCommit();
        verify(snapshotHolder, never()).update(anyString(), any(), any());
        verify(publisher, never()).publishEvent(any(ConfigRefreshEvent.class));
    }

    @Test
    void updateShouldMergeFieldsKeepKeyAndWriteHistory() {
        // configKey 不可修改；类型/可空留空保持原值；描述/校验规则/备注整表覆盖（可清空）；请求 version 参与乐观锁
        when(mapper.selectById(1L)).thenReturn(existing());
        when(mapper.updateById(any(ConfigItem.class))).thenReturn(1);

        service.update(updateReq());

        ArgumentCaptor<ConfigItem> captor = ArgumentCaptor.forClass(ConfigItem.class);
        verify(mapper).updateById(captor.capture());
        ConfigItem merged = captor.getValue();
        assertEquals("greeting.name", merged.getConfigKey());
        assertEquals("new", merged.getConfigValue());
        assertEquals("STRING", merged.getConfigType());
        assertEquals(1, merged.getNullable());
        assertEquals(5, merged.getSort());
        assertEquals("新描述", merged.getDescription());
        assertEquals(3, merged.getVersion());
        assertNull(merged.getVerifyRegex());
        assertNull(merged.getRemark());

        ArgumentCaptor<ConfigHistory> historyCaptor = ArgumentCaptor.forClass(ConfigHistory.class);
        verify(historyMapper).insert(historyCaptor.capture());
        assertEquals("UPDATE", historyCaptor.getValue().getAction());
        assertEquals("old", historyCaptor.getValue().getOldValue());
        assertEquals("new", historyCaptor.getValue().getNewValue());

        verify(snapshotHolder, never()).update(anyString(), any(), any());
        triggerAfterCommit();
        verify(snapshotHolder).update("greeting.name", "new", ConfigType.STRING);
        verify(publisher).publishEvent(any(ConfigRefreshEvent.class));
    }

    @Test
    void updateShouldOverrideNullableAndKeepSortWhenBlank() {
        // nullable 显式传 0 覆盖原值；sort 留空保持原值
        when(mapper.selectById(1L)).thenReturn(existing());
        when(mapper.updateById(any(ConfigItem.class))).thenReturn(1);
        ConfigItemUpdateReq req = updateReq();
        req.setNullable(0);
        req.setSort(null);

        service.update(req);

        ArgumentCaptor<ConfigItem> captor = ArgumentCaptor.forClass(ConfigItem.class);
        verify(mapper).updateById(captor.capture());
        assertEquals(0, captor.getValue().getNullable());
        assertEquals(2, captor.getValue().getSort());
    }

    @Test
    void updateShouldValidateWithNewRules() {
        // 新校验规则随本次修改生效：新值不匹配新正则则拒绝
        when(mapper.selectById(1L)).thenReturn(existing());
        ConfigItemUpdateReq req = updateReq();
        req.setVerifyRegex("^[A-Z]+$");

        ValidationException ex = assertThrows(ValidationException.class, () -> service.update(req));

        assertTrue(ex.getMessage().contains("不满足正则校验"));
        verify(mapper, never()).updateById(any(ConfigItem.class));
        verify(historyMapper, never()).insert(any(ConfigHistory.class));
    }

    @Test
    void updateShouldRejectInvalidTypeWhenProvided() {
        when(mapper.selectById(1L)).thenReturn(existing());
        ConfigItemUpdateReq req = updateReq();
        req.setConfigType("FOO");

        assertTrue(assertThrows(ValidationException.class, () -> service.update(req)).getMessage()
            .contains("不支持的配置类型"));
        verify(mapper, never()).updateById(any(ConfigItem.class));
    }

    @Test
    void updateShouldAllowClearingValueForNullableItem() {
        // nullable=1 的项允许清空值，历史记录旧值与新 null 值，提交后快照同步 null
        when(mapper.selectById(1L)).thenReturn(existing());
        when(mapper.updateById(any(ConfigItem.class))).thenReturn(1);
        ConfigItemUpdateReq req = updateReq();
        req.setConfigValue(null);

        service.update(req);

        ArgumentCaptor<ConfigHistory> captor = ArgumentCaptor.forClass(ConfigHistory.class);
        verify(historyMapper).insert(captor.capture());
        assertEquals("old", captor.getValue().getOldValue());
        assertNull(captor.getValue().getNewValue());
        triggerAfterCommit();
        verify(snapshotHolder).update("greeting.name", null, ConfigType.STRING);
    }

    @Test
    void updateShouldRejectWhenMissing() {
        when(mapper.selectById(9L)).thenReturn(null);
        ConfigItemUpdateReq req = updateReq();
        req.setId(9L);

        assertEquals("配置项不存在", assertThrows(ValidationException.class, () -> service.update(req)).getMessage());
        verify(mapper, never()).updateById(any(ConfigItem.class));
    }

    @Test
    void updateShouldRejectOnOptimisticLockFailure() {
        when(mapper.selectById(1L)).thenReturn(existing());
        when(mapper.updateById(any(ConfigItem.class))).thenReturn(0);

        ValidationException ex = assertThrows(ValidationException.class, () -> service.update(updateReq()));

        assertEquals("配置已被修改，请刷新后重试", ex.getMessage());
        verify(historyMapper, never()).insert(any(ConfigHistory.class));
        triggerAfterCommit();
        verify(snapshotHolder, never()).update(anyString(), any(), any());
        verify(publisher, never()).publishEvent(any(ConfigRefreshEvent.class));
    }

    @Test
    void removeShouldWriteDeleteHistoryAndSyncAfterCommit() {
        when(mapper.selectById(1L)).thenReturn(existing());
        when(mapper.deleteById(1L)).thenReturn(1);

        service.remove(removeReq());

        ArgumentCaptor<ConfigHistory> captor = ArgumentCaptor.forClass(ConfigHistory.class);
        verify(historyMapper).insert(captor.capture());
        assertEquals("greeting.name", captor.getValue().getConfigKey());
        assertEquals("old", captor.getValue().getOldValue());
        assertNull(captor.getValue().getNewValue());
        assertEquals("DELETE", captor.getValue().getAction());

        triggerAfterCommit();
        verify(snapshotHolder).remove("greeting.name");
        verify(publisher).publishEvent(any(ConfigRefreshEvent.class));
    }

    @Test
    void removeShouldRejectWhenMissing() {
        when(mapper.selectById(9L)).thenReturn(null);
        ConfigItemRemoveReq req = removeReq();
        req.setId(9L);

        assertEquals("配置项不存在", assertThrows(ValidationException.class, () -> service.remove(req)).getMessage());
        verify(mapper, never()).deleteById(9L);
        verify(historyMapper, never()).insert(any(ConfigHistory.class));
    }

    @Test
    void removeShouldRejectWhenNoRowDeleted() {
        // 并发已删：删除 0 行拒绝，不写历史不通知
        when(mapper.selectById(1L)).thenReturn(existing());
        when(mapper.deleteById(1L)).thenReturn(0);

        assertEquals("配置项不存在", assertThrows(ValidationException.class, () -> service.remove(removeReq())).getMessage());
        verify(historyMapper, never()).insert(any(ConfigHistory.class));
        triggerAfterCommit();
        verify(snapshotHolder, never()).remove(anyString());
    }

    @Test
    void pageShouldMapRecords() {
        ConfigItem first = existing();
        ConfigItem second = new ConfigItem();
        second.setId(2L);
        second.setConfigKey("app.flag");
        Page<ConfigItem> page = new Page<>(1, 10);
        page.setTotal(2);
        page.add(first);
        page.add(second);
        when(mapper.selectPageList("greeting")).thenReturn(page);

        ConfigItemPageReq req = new ConfigItemPageReq();
        req.setCurrent(1L);
        req.setSize(10L);
        req.setConfigKey("greeting");

        PageData<ConfigItemPageResp> result = service.page(req);

        assertEquals(2, result.getTotal());
        assertEquals("greeting.name", result.getRecords().get(0).getConfigKey());
        assertEquals(3, result.getRecords().get(0).getVersion());
        assertEquals("app.flag", result.getRecords().get(1).getConfigKey());
    }

    @Test
    void infoShouldReturnResp() {
        when(mapper.selectById(1L)).thenReturn(existing());

        ConfigItemPageResp resp = service.info(1L);

        assertEquals("greeting.name", resp.getConfigKey());
        assertEquals("old", resp.getConfigValue());
        assertEquals("STRING", resp.getConfigType());
    }

    @Test
    void infoShouldRejectWhenMissing() {
        when(mapper.selectById(9L)).thenReturn(null);

        assertEquals("配置项不存在", assertThrows(ValidationException.class, () -> service.info(9L)).getMessage());
    }

}
