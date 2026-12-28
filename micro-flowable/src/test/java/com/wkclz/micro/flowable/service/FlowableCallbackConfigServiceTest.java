package com.wkclz.micro.flowable.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.flowable.bean.entity.FlowableCallbackConfig;
import com.wkclz.micro.flowable.bean.entity.FlowableNodeConfig;
import com.wkclz.micro.flowable.bean.enums.CallbackEventType;
import com.wkclz.micro.flowable.bean.req.CallbackConfigCreateReq;
import com.wkclz.micro.flowable.bean.req.CallbackConfigUpdateReq;
import com.wkclz.micro.flowable.mapper.FlowableCallbackConfigMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.same;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 回调配置服务单元测试（mock Mapper + 节点配置服务）
 * 覆盖：CRUD 正常流（缺省值归一化/排序保持/乐观锁）、校验矩阵
 * （processCode 缺失、URL 前缀/格式/host、非法 eventType、节点级 PROCESS_END、节点不存在）
 */
@ExtendWith(MockitoExtension.class)
class FlowableCallbackConfigServiceTest {

    @Mock
    private FlowableCallbackConfigMapper mapper;
    @Mock
    private FlowableNodeConfigService nodeConfigService;

    private FlowableCallbackConfigService service;

    @BeforeEach
    void setUp() {
        // BaseService 泛型 mapper 字段 @InjectMocks 注入不了，手动反射注入
        service = new FlowableCallbackConfigService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        ReflectionTestUtils.setField(service, "nodeConfigService", nodeConfigService);
    }

    private CallbackConfigCreateReq createReq() {
        CallbackConfigCreateReq req = new CallbackConfigCreateReq();
        req.setProcessCode("flow_1");
        req.setCallbackUrl("https://biz.example.com/api/callback");
        return req;
    }

    private CallbackConfigUpdateReq updateReq() {
        CallbackConfigUpdateReq req = new CallbackConfigUpdateReq();
        req.setId(1L);
        req.setVersion(3);
        req.setProcessCode("flow_1");
        req.setCallbackUrl("https://biz.example.com/api/callback");
        return req;
    }

    @Test
    void createShouldNormalizeDefaultsAndInsert() {
        doReturn(1).when(mapper).insert(any(FlowableCallbackConfig.class));

        FlowableCallbackConfig config = service.create(createReq());

        assertEquals("flow_1", config.getProcessCode());
        assertNull(config.getNodeKey());
        assertEquals(CallbackEventType.ALL.name(), config.getEventType());
        assertEquals(1, config.getEnabled());
        assertEquals(0, config.getSort());
        verify(mapper).insert(same(config));
    }

    @Test
    void createShouldAcceptExplicitEventTypeAndEnabled() {
        CallbackConfigCreateReq req = createReq();
        req.setEventType(CallbackEventType.PROCESS_END.name());
        req.setEnabled(0);
        doReturn(1).when(mapper).insert(any(FlowableCallbackConfig.class));

        FlowableCallbackConfig config = service.create(req);

        assertEquals(CallbackEventType.PROCESS_END.name(), config.getEventType());
        assertEquals(0, config.getEnabled());
    }

    @Test
    void createShouldRejectBlankProcessCode() {
        CallbackConfigCreateReq req = createReq();
        req.setProcessCode(" ");

        assertThrows(ValidationException.class, () -> service.create(req));
        verify(mapper, never()).insert(any(FlowableCallbackConfig.class));
    }

    @Test
    void createShouldRejectUrlWithoutHttpPrefix() {
        CallbackConfigCreateReq req = createReq();
        req.setCallbackUrl("ftp://x");

        assertThrows(ValidationException.class, () -> service.create(req));
    }

    @Test
    void createShouldRejectMalformedUrl() {
        CallbackConfigCreateReq req = createReq();
        // 空格构造 URI 失败
        req.setCallbackUrl("http://exa mple.com/api");

        assertThrows(ValidationException.class, () -> service.create(req));
    }

    @Test
    void createShouldRejectUrlWithoutHost() {
        CallbackConfigCreateReq req = createReq();
        req.setCallbackUrl("http:///api/callback");

        assertThrows(ValidationException.class, () -> service.create(req));
    }

    @Test
    void createShouldRejectIllegalEventType() {
        CallbackConfigCreateReq req = createReq();
        req.setEventType("BOGUS");

        assertThrows(ValidationException.class, () -> service.create(req));
    }

    @Test
    void createShouldRejectNodeLevelProcessEvent() {
        CallbackConfigCreateReq req = createReq();
        req.setNodeKey("node_1");
        req.setEventType(CallbackEventType.PROCESS_END.name());

        assertThrows(ValidationException.class, () -> service.create(req));
        verifyNoInteractions(nodeConfigService);
    }

    @Test
    void createShouldRejectNodeKeyNotExists() {
        CallbackConfigCreateReq req = createReq();
        req.setNodeKey("node_1");
        when(nodeConfigService.selectByEntity(any(FlowableNodeConfig.class))).thenReturn(List.of());

        assertThrows(ValidationException.class, () -> service.create(req));
    }

    @Test
    void createShouldAcceptNodeLevelTransitionConfig() {
        CallbackConfigCreateReq req = createReq();
        req.setNodeKey("node_1");
        req.setEventType(CallbackEventType.NODE_TRANSITION.name());
        FlowableNodeConfig node = new FlowableNodeConfig();
        node.setNodeKey("node_1");
        when(nodeConfigService.selectByEntity(any(FlowableNodeConfig.class))).thenReturn(List.of(node));
        doReturn(1).when(mapper).insert(any(FlowableCallbackConfig.class));

        FlowableCallbackConfig config = service.create(req);

        assertEquals("node_1", config.getNodeKey());
        verify(mapper).insert(same(config));
    }

    @Test
    void updateShouldThrowWhenConfigMissing() {
        when(mapper.selectById(9L)).thenReturn(null);
        CallbackConfigUpdateReq req = updateReq();
        req.setId(9L);

        assertThrows(ValidationException.class, () -> service.update(req));
    }

    @Test
    void updateShouldPreserveUntouchedFieldsAndReturnLatestRow() {
        FlowableCallbackConfig existing = new FlowableCallbackConfig();
        existing.setId(1L);
        existing.setSort(5);
        existing.setEnabled(0);
        existing.setVersion(3);
        existing.setCallbackSecret("old-secret");
        FlowableCallbackConfig updated = new FlowableCallbackConfig();
        updated.setId(1L);
        updated.setVersion(4);
        when(mapper.selectById(1L)).thenReturn(existing, updated);
        doReturn(1).when(mapper).updateById(any(FlowableCallbackConfig.class));

        CallbackConfigUpdateReq req = updateReq();
        FlowableCallbackConfig result = service.update(req);

        assertSame(updated, result);
        ArgumentCaptor<FlowableCallbackConfig> captor = ArgumentCaptor.forClass(FlowableCallbackConfig.class);
        verify(mapper).updateById(captor.capture());
        FlowableCallbackConfig update = captor.getValue();
        assertEquals(1L, update.getId());
        assertEquals(3, update.getVersion());
        assertEquals(5, update.getSort());
        assertEquals(0, update.getEnabled());
        assertEquals(CallbackEventType.ALL.name(), update.getEventType());
        assertEquals("https://biz.example.com/api/callback", update.getCallbackUrl());
        assertNull(update.getNodeKey());
        // 密钥 null=用户有意清空
        assertEquals("", update.getCallbackSecret());
    }

    @Test
    void updateShouldKeepMaskedSecretAndReplaceOnPlaintext() {
        FlowableCallbackConfig existing = new FlowableCallbackConfig();
        existing.setId(1L);
        existing.setCallbackSecret("old-secret");
        FlowableCallbackConfig updated = new FlowableCallbackConfig();
        updated.setId(1L);
        when(mapper.selectById(1L)).thenReturn(existing, existing, existing, existing, updated);
        doReturn(1).when(mapper).updateById(any(FlowableCallbackConfig.class));

        // 含 *（掩码回显原样提交/放宽包含 *）=不变更
        CallbackConfigUpdateReq maskedReq = updateReq();
        maskedReq.setCallbackSecret("******");
        CallbackConfigUpdateReq maskInValueReq = updateReq();
        maskInValueReq.setCallbackSecret("s3*cret");
        // 空串=清空
        CallbackConfigUpdateReq clearReq = updateReq();
        clearReq.setCallbackSecret("");
        // 明文=覆盖（trim）
        CallbackConfigUpdateReq replaceReq = updateReq();
        replaceReq.setCallbackSecret("  new-secret  ");
        service.update(maskedReq);
        service.update(maskInValueReq);
        service.update(clearReq);
        service.update(replaceReq);

        ArgumentCaptor<FlowableCallbackConfig> captor = ArgumentCaptor.forClass(FlowableCallbackConfig.class);
        verify(mapper, times(4)).updateById(captor.capture());
        List<FlowableCallbackConfig> updates = captor.getAllValues();
        assertEquals("old-secret", updates.get(0).getCallbackSecret());
        assertEquals("old-secret", updates.get(1).getCallbackSecret());
        assertEquals("", updates.get(2).getCallbackSecret());
        assertEquals("new-secret", updates.get(3).getCallbackSecret());
    }

    @Test
    void updateShouldThrowOnOptimisticConflict() {
        when(mapper.selectById(1L)).thenReturn(new FlowableCallbackConfig());
        doReturn(0).when(mapper).updateById(any(FlowableCallbackConfig.class));

        assertThrows(ValidationException.class, () -> service.update(updateReq()));
    }

    @Test
    void removeShouldDeleteWhenExists() {
        when(mapper.selectById(1L)).thenReturn(new FlowableCallbackConfig());
        doReturn(1).when(mapper).deleteByIdEntity(any(FlowableCallbackConfig.class));

        assertEquals(1, service.remove(1L));

        verify(mapper).deleteByIdEntity(any(FlowableCallbackConfig.class));
    }

    @Test
    void removeShouldThrowWhenMissing() {
        when(mapper.selectById(9L)).thenReturn(null);

        assertThrows(ValidationException.class, () -> service.remove(9L));
    }

    @Test
    void getPageShouldRejectBlankProcessCode() {
        assertThrows(ValidationException.class, () -> service.getPage(new FlowableCallbackConfig()));
    }

    @Test
    void getPageShouldWrapPageHelperPage() {
        FlowableCallbackConfig query = new FlowableCallbackConfig();
        query.setProcessCode("flow_1");
        Page<FlowableCallbackConfig> page = new Page<>();
        page.add(new FlowableCallbackConfig());
        page.setTotal(1);
        doReturn(page).when(mapper).getPage(any(FlowableCallbackConfig.class));

        PageData<FlowableCallbackConfig> data = service.getPage(query);

        assertEquals(1, data.getRecords().size());
        assertEquals(1L, data.getTotal());
    }

    @Test
    void selectEnabledShouldShortCircuitOnBlankProcessCode() {
        assertEquals(List.of(), service.selectEnabledByProcessCode(null));
        assertEquals(List.of(), service.selectEnabledByProcessCode(" "));
        verifyNoInteractions(mapper);
    }

    @Test
    void selectEnabledShouldQueryWithEnabledFilter() {
        when(mapper.selectByEntity(any(FlowableCallbackConfig.class))).thenReturn(List.of(new FlowableCallbackConfig()));

        List<FlowableCallbackConfig> result = service.selectEnabledByProcessCode("flow_1");

        assertEquals(1, result.size());
        ArgumentCaptor<FlowableCallbackConfig> captor = ArgumentCaptor.forClass(FlowableCallbackConfig.class);
        verify(mapper).selectByEntity(captor.capture());
        assertEquals("flow_1", captor.getValue().getProcessCode());
        assertEquals(1, captor.getValue().getEnabled());
    }
}
