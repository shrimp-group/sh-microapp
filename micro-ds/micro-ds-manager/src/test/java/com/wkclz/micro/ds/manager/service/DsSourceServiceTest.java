package com.wkclz.micro.ds.manager.service;

import com.baomidou.dynamic.datasource.DynamicRoutingDataSource;
import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.ds.client.api.DsApi;
import com.wkclz.micro.ds.client.bean.dto.DsOptionDto;
import com.wkclz.micro.ds.client.bean.dto.DsParam;
import com.wkclz.micro.ds.client.bean.entity.DsSource;
import com.wkclz.micro.ds.client.helper.DsPasswordHelper;
import com.wkclz.micro.ds.manager.bean.req.DsSourceCreateReq;
import com.wkclz.micro.ds.manager.bean.req.DsSourceInfoReq;
import com.wkclz.micro.ds.manager.bean.req.DsSourcePageReq;
import com.wkclz.micro.ds.manager.bean.req.DsSourceRemoveReq;
import com.wkclz.micro.ds.manager.bean.req.DsSourceUpdateReq;
import com.wkclz.micro.ds.manager.bean.resp.DsSourceCreateResp;
import com.wkclz.micro.ds.manager.bean.resp.DsSourceOptionResp;
import com.wkclz.micro.ds.manager.bean.resp.DsSourcePageResp;
import com.wkclz.micro.ds.manager.bean.resp.DsSourceResp;
import com.wkclz.micro.ds.manager.config.DsManagerConfig;
import com.wkclz.micro.ds.manager.mapper.DsSourceMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 数据源维护服务单元测试（纯 Mockito，不依赖 Spring 上下文）
 * BaseService 泛型 mapper 字段无法由 @InjectMocks 注入，通过 ReflectionTestUtils 手动注入
 */
@ExtendWith(MockitoExtension.class)
class DsSourceServiceTest {

    @Mock
    private DsApi dsApi;
    @Mock
    private DsSourceMapper mapper;
    @Mock
    private DsPasswordHelper passwordHelper;
    @Mock
    private DynamicRoutingDataSource routingDataSource;

    private DsSourceService service;

    @BeforeEach
    void setUp() {
        service = new DsSourceService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        ReflectionTestUtils.setField(service, "dsApi", dsApi);
        ReflectionTestUtils.setField(service, "passwordHelper", passwordHelper);
        ReflectionTestUtils.setField(service, "dsManagerConfig", new DsManagerConfig());
        ReflectionTestUtils.setField(service, "routingDataSource", routingDataSource);
    }

    private DsSourceCreateReq createReq() {
        DsSourceCreateReq req = new DsSourceCreateReq();
        req.setDsName("订单库");
        req.setHost("127.0.0.1");
        req.setPort(3306);
        req.setDatabaseName("order");
        req.setUsername("root");
        req.setPassword("pwd");
        req.setConnectParams(List.of(new DsParam("useSSL", "false")));
        return req;
    }

    private DsSource source(Long id, String dsCode) {
        DsSource ds = new DsSource();
        ds.setId(id);
        ds.setDsCode(dsCode);
        ds.setDsName("订单库");
        ds.setDbType("MYSQL");
        ds.setHost("127.0.0.1");
        ds.setPort(3306);
        ds.setDatabaseName("order");
        ds.setUsername("root");
        ds.setReadonly(0);
        ds.setStatus(1);
        ds.setVersion(3);
        return ds;
    }

    @Test
    void createShouldGenerateCodeEncryptPasswordWithoutPool() {
        // 编码留空：生成 ds_ + 6 位随机码；密码加密落库；参数转 JSON；默认只读/启用；不建池不刷新
        doAnswer(inv -> {
            DsSource ds = inv.getArgument(0);
            ds.setId(7L);
            return 1;
        }).when(mapper).insert(any(DsSource.class));
        when(passwordHelper.encrypt("pwd")).thenReturn("ENC(pwd)");

        DsSourceCreateResp resp = service.create(createReq());

        assertEquals(7L, resp.getId());
        assertTrue(resp.getDsCode().matches("^ds_[abcdefghijkmnpqrstuvwxyz23456789]{6}$"));
        ArgumentCaptor<DsSource> captor = ArgumentCaptor.forClass(DsSource.class);
        verify(mapper).insert(captor.capture());
        assertEquals("ENC(pwd)", captor.getValue().getPassword());
        assertEquals("[{\"key\":\"useSSL\",\"value\":\"false\"}]", captor.getValue().getConnectParams());
        assertEquals("MYSQL", captor.getValue().getDbType());
        assertEquals(1, captor.getValue().getReadonly());
        assertEquals(1, captor.getValue().getStatus());
        verify(dsApi, never()).refresh(anyString());
        verify(dsApi, never()).pooled(anyString());
    }

    @Test
    void createShouldKeepTrimmedCustomCode() {
        // 指定编码 trim 后落库
        DsSourceCreateReq req = createReq();
        req.setDsCode(" order_db ");

        assertEquals("order_db", service.create(req).getDsCode());
    }

    @Test
    void createShouldRejectInvalidCode() {
        // 数字开头 / 含非法字符 / 超长均拒绝，且不查库不落库
        DsSourceCreateReq req = createReq();
        req.setDsCode("1abc");
        ValidationException ex = assertThrows(ValidationException.class, () -> service.create(req));
        assertTrue(ex.getMessage().contains("字母开头"));
        req.setDsCode("a".repeat(65));
        assertThrows(ValidationException.class, () -> service.create(req));
        verify(mapper, never()).selectCountByCode(anyString());
        verify(mapper, never()).insert(any(DsSource.class));
    }

    @Test
    void createShouldRejectDuplicateCode() {
        // 指定编码已存在（含已逻辑删除记录）：提示已存在
        DsSourceCreateReq req = createReq();
        req.setDsCode("order_db");
        when(mapper.selectCountByCode("order_db")).thenReturn(1L);

        ValidationException ex = assertThrows(ValidationException.class, () -> service.create(req));
        assertTrue(ex.getMessage().contains("已存在"));
        verify(mapper, never()).insert(any(DsSource.class));
    }

    @Test
    void createShouldRejectCodeConflictingWithPrimary() {
        // 编码与主库路由 key 冲突：拒绝（与 client 建池规则一致）
        DsSourceCreateReq req = createReq();
        req.setDsCode("master");
        when(routingDataSource.getDataSources()).thenReturn(Map.of("master", routingDataSource));

        ValidationException ex = assertThrows(ValidationException.class, () -> service.create(req));
        assertTrue(ex.getMessage().contains("主库编码冲突"));
        verify(mapper, never()).selectCountByCode(anyString());
    }

    @Test
    void createShouldRetryThenSucceedOnGeneratedCodeConflict() {
        // 随机码第 1 次冲突、第 2 次可用
        when(mapper.selectCountByCode(anyString())).thenReturn(1L, 0L);

        DsSourceCreateResp resp = service.create(createReq());

        assertTrue(resp.getDsCode().startsWith("ds_"));
        verify(mapper, times(2)).selectCountByCode(anyString());
    }

    @Test
    void createShouldFailAfterFiveRetries() {
        // 随机码连续 5 次冲突：报错且不落库
        when(mapper.selectCountByCode(anyString())).thenReturn(1L);

        ValidationException ex = assertThrows(ValidationException.class, () -> service.create(createReq()));
        assertTrue(ex.getMessage().contains("冲突次数过多"));
        verify(mapper, times(5)).selectCountByCode(anyString());
        verify(mapper, never()).insert(any(DsSource.class));
    }

    @Test
    void createShouldRejectMissingRequiredFields() {
        // 名称/端口/密码缺失或非法均拒绝
        DsSourceCreateReq req = createReq();
        req.setDsName("  ");
        assertTrue(assertThrows(ValidationException.class, () -> service.create(req)).getMessage().contains("数据源名称"));
        req.setDsName("订单库");
        req.setPort(70000);
        assertTrue(assertThrows(ValidationException.class, () -> service.create(req)).getMessage().contains("端口"));
        req.setPort(3306);
        req.setPassword(" ");
        assertTrue(assertThrows(ValidationException.class, () -> service.create(req)).getMessage().contains("密码"));
        verify(mapper, never()).insert(any(DsSource.class));
    }

    @Test
    void createShouldRejectDuplicateConnectParam() {
        // 连接参数名重复：buildUrl 校验拒绝，不加密不落库
        DsSourceCreateReq req = createReq();
        req.setConnectParams(List.of(new DsParam("a", "1"), new DsParam("a", "2")));

        ValidationException ex = assertThrows(ValidationException.class, () -> service.create(req));
        assertTrue(ex.getMessage().contains("连接参数重复"));
        verify(passwordHelper, never()).encrypt(anyString());
        verify(mapper, never()).insert(any(DsSource.class));
    }

    @Test
    void createShouldTranslateDuplicateKeyOnInsert() {
        // 并发落库唯一索引冲突：转"已存在"，不 refresh
        when(mapper.insert(any(DsSource.class))).thenThrow(new DuplicateKeyException("uk_ds_code"));

        ValidationException ex = assertThrows(ValidationException.class, () -> service.create(createReq()));
        assertTrue(ex.getMessage().contains("已存在"));
        verify(dsApi, never()).refresh(anyString());
    }

    @Test
    void updateShouldKeepPasswordAndRefresh() {
        // 密码留空：保持原密文；其余字段覆盖；connectParams 未传落库为 []；成功后 refresh
        DsSource old = source(1L, "order_db");
        old.setPassword("ENC(old)");
        when(mapper.selectById(1L)).thenReturn(old);
        when(mapper.updateById(any(DsSource.class))).thenReturn(1);

        DsSourceUpdateReq req = new DsSourceUpdateReq();
        req.setId(1L);
        req.setVersion(3);
        req.setDsName(" 新名称 ");
        req.setHost("10.0.0.1");
        req.setPort(3307);
        req.setDatabaseName("order");
        req.setUsername("root");

        service.update(req);

        ArgumentCaptor<DsSource> captor = ArgumentCaptor.forClass(DsSource.class);
        verify(mapper).updateById(captor.capture());
        assertEquals("ENC(old)", captor.getValue().getPassword());
        assertEquals("新名称", captor.getValue().getDsName());
        assertEquals("10.0.0.1", captor.getValue().getHost());
        assertEquals(3307, captor.getValue().getPort());
        assertEquals("order_db", captor.getValue().getDsCode());
        assertEquals("[]", captor.getValue().getConnectParams());
        assertEquals(3, captor.getValue().getVersion());
        verify(passwordHelper, never()).encrypt(anyString());
        verify(dsApi).refresh("order_db");
    }

    @Test
    void updateShouldEncryptNewPassword() {
        // 填写新密码：加密后落库
        DsSource old = source(1L, "order_db");
        old.setPassword("ENC(old)");
        when(mapper.selectById(1L)).thenReturn(old);
        when(passwordHelper.encrypt("new")).thenReturn("ENC(new)");
        when(mapper.updateById(any(DsSource.class))).thenReturn(1);

        DsSourceUpdateReq req = new DsSourceUpdateReq();
        req.setId(1L);
        req.setVersion(3);
        req.setPassword("new");
        req.setConnectParams(List.of(new DsParam("useSSL", "false")));

        service.update(req);

        ArgumentCaptor<DsSource> captor = ArgumentCaptor.forClass(DsSource.class);
        verify(mapper).updateById(captor.capture());
        assertEquals("ENC(new)", captor.getValue().getPassword());
        assertEquals("[{\"key\":\"useSSL\",\"value\":\"false\"}]", captor.getValue().getConnectParams());
    }

    @Test
    void updateShouldRejectWhenSourceMissing() {
        DsSourceUpdateReq req = new DsSourceUpdateReq();
        req.setId(9L);
        req.setVersion(0);

        ValidationException ex = assertThrows(ValidationException.class, () -> service.update(req));
        assertEquals("数据源不存在", ex.getMessage());
        verify(mapper, never()).updateById(any(DsSource.class));
    }

    @Test
    void updateShouldRejectOnOptimisticLockFailure() {
        when(mapper.selectById(1L)).thenReturn(source(1L, "order_db"));
        when(mapper.updateById(any(DsSource.class))).thenReturn(0);

        DsSourceUpdateReq req = new DsSourceUpdateReq();
        req.setId(1L);
        req.setVersion(2);

        ValidationException ex = assertThrows(ValidationException.class, () -> service.update(req));
        assertEquals("数据不存在或已不是最新的！", ex.getMessage());
        verify(dsApi, never()).refresh(anyString());
    }

    @Test
    void removeShouldRefreshEachSource() {
        // 批量删除：逐个 refresh
        when(mapper.selectByIds(List.of(1L, 2L))).thenReturn(List.of(source(1L, "a_db"), source(2L, "b_db")));
        when(mapper.deleteByIds(List.of(1L, 2L))).thenReturn(2);

        DsSourceRemoveReq req = new DsSourceRemoveReq();
        req.setIds(List.of(1L, 2L));

        assertEquals(2, service.remove(req));
        verify(dsApi).refresh("a_db");
        verify(dsApi).refresh("b_db");
    }

    @Test
    void removeShouldSkipRefreshWhenNoRowsDeleted() {
        // 删除 0 行（并发已删）：不 refresh
        when(mapper.selectByIds(List.of(9L))).thenReturn(List.of(source(9L, "a_db")));
        when(mapper.deleteByIds(List.of(9L))).thenReturn(0);

        DsSourceRemoveReq req = new DsSourceRemoveReq();
        req.setId(9L);

        assertEquals(0, service.remove(req));
        verify(dsApi, never()).refresh(anyString());
    }

    @Test
    void removeShouldRejectWhenNoIdProvided() {
        DsSourceRemoveReq req = new DsSourceRemoveReq();

        ValidationException ex = assertThrows(ValidationException.class, () -> service.remove(req));
        assertEquals("id 或 ids 必须填写其中一个", ex.getMessage());
        verify(mapper, never()).selectByIds(anyList());
    }

    @Test
    void pageShouldFillDerivedFields() {
        // 分页：条件透传；回填 connectParams 列表、jdbcUrl、hasPassword、pooled
        DsSource first = source(1L, "a_db");
        first.setPassword("ENC(a)");
        first.setConnectParams("[{\"key\":\"useSSL\",\"value\":\"false\"}]");
        DsSource second = source(2L, "b_db");
        second.setPassword("");
        Page<DsSource> page = new Page<>(1, 10);
        page.setTotal(2);
        page.add(first);
        page.add(second);
        when(mapper.selectPageList("kw", 1, 0)).thenReturn(page);
        when(dsApi.pooled("a_db")).thenReturn(true);

        DsSourcePageReq req = new DsSourcePageReq();
        req.setKeyword("kw");
        req.setStatus(1);
        req.setReadonly(0);

        PageData<DsSourcePageResp> result = service.page(req);

        assertEquals(2, result.getTotal());
        DsSourcePageResp a = result.getRecords().get(0);
        assertEquals("a_db", a.getDsCode());
        assertEquals(1, a.getConnectParams().size());
        assertEquals("useSSL", a.getConnectParams().get(0).getKey());
        assertEquals("jdbc:mysql://127.0.0.1:3306/order?useSSL=false", a.getJdbcUrl());
        assertTrue(a.getHasPassword());
        assertTrue(a.getPooled());
        DsSourcePageResp b = result.getRecords().get(1);
        assertEquals("jdbc:mysql://127.0.0.1:3306/order", b.getJdbcUrl());
        assertFalse(b.getHasPassword());
        assertFalse(b.getPooled());
    }

    @Test
    void infoShouldReturnDerivedFields() {
        DsSource ds = source(1L, "a_db");
        ds.setPassword("ENC(a)");
        ds.setReadonly(1);
        when(mapper.selectById(1L)).thenReturn(ds);

        DsSourceInfoReq req = new DsSourceInfoReq();
        req.setId(1L);
        DsSourceResp resp = service.info(req);

        assertEquals("a_db", resp.getDsCode());
        assertEquals("jdbc:mysql://127.0.0.1:3306/order?sessionVariables=transaction_read_only%3D1", resp.getJdbcUrl());
        assertTrue(resp.getHasPassword());
        assertTrue(resp.getConnectParams().isEmpty());
    }

    @Test
    void infoShouldRejectWhenSourceMissing() {
        DsSourceInfoReq req = new DsSourceInfoReq();
        req.setId(9L);

        assertEquals("数据源不存在", assertThrows(ValidationException.class, () -> service.info(req)).getMessage());
    }

    @Test
    void optionsShouldConvertClientOptions() {
        DsOptionDto dto = new DsOptionDto();
        dto.setDsCode("a_db");
        dto.setDsName("订单库");
        dto.setReadonly(1);
        when(dsApi.options()).thenReturn(List.of(dto));

        List<DsSourceOptionResp> options = service.options();

        assertEquals(1, options.size());
        assertEquals("a_db", options.get(0).getDsCode());
        assertEquals("订单库", options.get(0).getDsName());
        assertEquals(1, options.get(0).getReadonly());
    }

}
