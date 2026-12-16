package com.wkclz.micro.shorturl.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.shorturl.bean.entity.SuLink;
import com.wkclz.micro.shorturl.bean.req.ShortUrlCreateReq;
import com.wkclz.micro.shorturl.bean.req.SuLinkPageReq;
import com.wkclz.micro.shorturl.bean.req.SuLinkStatusReq;
import com.wkclz.micro.shorturl.bean.req.SuLinkUpdateReq;
import com.wkclz.micro.shorturl.bean.resp.ShortUrlCreateResp;
import com.wkclz.micro.shorturl.config.ShorturlConfig;
import com.wkclz.micro.shorturl.mapper.SuLinkMapper;
import com.wkclz.redis.helper.RedisHelper;
import com.wkclz.web.bean.RemoveReq;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 短链服务单元测试（纯 Mockito，不依赖 Spring 上下文）
 * BaseService 泛型 mapper 字段无法由 @InjectMocks 注入，通过 ReflectionTestUtils 手动注入
 */
@ExtendWith(MockitoExtension.class)
class SuLinkServiceTest {

    private static final LocalDateTime MAX_EXPIRE = LocalDateTime.of(2099, 12, 31, 23, 59, 59);

    @Mock
    private SuLinkMapper mapper;

    @Mock
    private RedisHelper redisHelper;

    private SuLinkService service;
    private ShorturlConfig config;

    @BeforeEach
    void setUp() {
        config = new ShorturlConfig();
        service = new SuLinkService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        ReflectionTestUtils.setField(service, "redisHelper", redisHelper);
        ReflectionTestUtils.setField(service, "shorturlConfig", config);
    }

    private ShortUrlCreateReq createReq(String targetUrl) {
        ShortUrlCreateReq req = new ShortUrlCreateReq();
        req.setTargetUrl(targetUrl);
        return req;
    }

    private SuLink link(Long id, String shortCode) {
        SuLink link = new SuLink();
        link.setId(id);
        link.setShortCode(shortCode);
        link.setTargetUrl("https://example.com/a");
        return link;
    }

    @Test
    void createShouldRejectBlankTargetUrl() {
        // null 与空白均拒绝，错误消息需提示 http/https
        ValidationException nullEx = assertThrows(ValidationException.class, () -> service.create(createReq(null)));
        ValidationException blankEx = assertThrows(ValidationException.class, () -> service.create(createReq("   ")));
        assertTrue(nullEx.getMessage().contains("http"));
        assertTrue(blankEx.getMessage().contains("http"));
        verify(mapper, never()).getReusable(any(), any(), any());
    }

    @Test
    void createShouldRejectIllegalProtocol() {
        // 仅允许 http/https，ftp 与 javascript 协议拒绝
        assertThrows(ValidationException.class, () -> service.create(createReq("ftp://example.com/file")));
        assertThrows(ValidationException.class, () -> service.create(createReq("javascript:alert(1)")));
        verify(mapper, never()).getReusable(any(), any(), any());
    }

    @Test
    void createShouldAcceptHttpAndHttps() {
        // 无请求上下文：短链为相对路径 /d/{code}；随机短码长度 >= 6；过期时间透传
        ShortUrlCreateReq httpReq = createReq("http://example.com/page");
        httpReq.setExpireTime(LocalDateTime.of(2026, 3, 1, 0, 0));
        ShortUrlCreateResp httpResp = service.create(httpReq);
        assertTrue(httpResp.getShortCode().length() >= 6);
        assertEquals("/d/" + httpResp.getShortCode(), httpResp.getShortUrl());
        assertEquals(LocalDateTime.of(2026, 3, 1, 0, 0), httpResp.getExpireTime());

        ShortUrlCreateResp httpsResp = service.create(createReq("https://example.com/page"));
        assertTrue(httpsResp.getShortCode().length() >= 6);
        verify(mapper, times(2)).insert(any(SuLink.class));
    }

    @Test
    void createShouldReuseExistingLink() {
        // 同目标地址存在可复用短链：直接返回已有短码，不再插入（bizType 缺省归一化为空串）
        SuLink existing = link(1L, "abc234");
        existing.setExpireTime(MAX_EXPIRE);
        when(mapper.getReusable("https://example.com/a", "", 1)).thenReturn(existing);

        ShortUrlCreateResp resp = service.create(createReq("https://example.com/a"));

        assertEquals("abc234", resp.getShortCode());
        assertEquals("/d/abc234", resp.getShortUrl());
        assertEquals(MAX_EXPIRE, resp.getExpireTime());
        verify(mapper, never()).insert(any(SuLink.class));
    }

    @Test
    void createShouldApplyDefaultExpireTime() {
        // 未传过期时间：落库实体为 2099-12-31 23:59:59，customFlag=0，status=1，bizType 归一化为空串
        service.create(createReq("https://example.com/a"));

        ArgumentCaptor<SuLink> captor = ArgumentCaptor.forClass(SuLink.class);
        verify(mapper).insert(captor.capture());
        assertEquals(MAX_EXPIRE, captor.getValue().getExpireTime());
        assertEquals(0, captor.getValue().getCustomFlag());
        assertEquals(1, captor.getValue().getStatus());
        assertEquals("https://example.com/a", captor.getValue().getTargetUrl());
        assertEquals("", captor.getValue().getBizType());
    }

    @Test
    void createShouldNormalizeCustomCode() {
        // 自定义短码 ABC628 归一化为小写落库，customFlag=1
        // （规格原例 MALL618 含易混淆字符 l 与 1，被字符集规则拒绝，改用合法短码验证归一化）
        ShortUrlCreateReq req = createReq("https://example.com/a");
        req.setCustomCode("ABC628");

        service.create(req);

        ArgumentCaptor<SuLink> captor = ArgumentCaptor.forClass(SuLink.class);
        verify(mapper).insert(captor.capture());
        assertEquals("abc628", captor.getValue().getShortCode());
        assertEquals(1, captor.getValue().getCustomFlag());
    }

    @Test
    void createShouldRejectDuplicateCustomCode() {
        // 自定义短码已被占用：报"已存在"
        ShortUrlCreateReq req = createReq("https://example.com/a");
        req.setCustomCode("abc628");
        when(mapper.getByShortCode("abc628")).thenReturn(link(2L, "abc628"));

        ValidationException ex = assertThrows(ValidationException.class, () -> service.create(req));

        assertTrue(ex.getMessage().contains("已存在"));
        verify(mapper, never()).insert(any(SuLink.class));
    }

    @Test
    void createShouldRejectInvalidCustomCode() {
        // 自定义短码含 0/1/o：格式校验拒绝，且不查库
        ShortUrlCreateReq req = createReq("https://example.com/a");
        req.setCustomCode("mall01o");

        assertThrows(ValidationException.class, () -> service.create(req));
        verify(mapper, never()).getByShortCode(anyString());
        verify(mapper, never()).insert(any(SuLink.class));
    }

    @Test
    void createShouldUpgradeLengthOnConflict() {
        // 长度 6 连续 5 次冲突后升位：生成短码长度为 7
        SuLink exist = link(3L, "exist1");
        when(mapper.getByShortCode(anyString())).thenReturn(exist, exist, exist, exist, exist, null);

        ShortUrlCreateResp resp = service.create(createReq("https://example.com/a"));

        assertEquals(7, resp.getShortCode().length());
    }

    @Test
    void createShouldRejectWhenAllLengthsConflict() {
        // 6/7/8 三档各重试 5 次共 15 次仍冲突：报错
        when(mapper.getByShortCode(anyString())).thenReturn(link(3L, "exist1"));

        assertThrows(ValidationException.class, () -> service.create(createReq("https://example.com/a")));
        verify(mapper, times(15)).getByShortCode(anyString());
    }

    @Test
    void createShouldUseConfiguredCodeLength() {
        // 配置 codeLength=7 且无冲突：短码长度为 7
        config.setCodeLength(7);

        ShortUrlCreateResp resp = service.create(createReq("https://example.com/a"));

        assertEquals(7, resp.getShortCode().length());
    }

    @Test
    void createShouldEvictCacheAfterInsertForRandomCode() {
        // 随机短码成功落库后清除对应缓存
        ShortUrlCreateResp resp = service.create(createReq("https://example.com/a"));

        verify(redisHelper).delete("micro-shorturl:code:" + resp.getShortCode());
    }

    @Test
    void createShouldEvictCacheAfterInsertForCustomCode() {
        // 自定义短码成功落库后清除对应缓存
        ShortUrlCreateReq req = createReq("https://example.com/a");
        req.setCustomCode("abc628");

        service.create(req);

        verify(redisHelper).delete("micro-shorturl:code:abc628");
    }

    @Test
    void createShouldRejectCustomCodeWhenConcurrentDuplicate() {
        // 并发场景：预检通过但落库唯一索引冲突，自定义短码报"已存在"，且不清缓存
        ShortUrlCreateReq req = createReq("https://example.com/a");
        req.setCustomCode("abc628");
        when(mapper.getByShortCode("abc628")).thenReturn(null);
        when(mapper.insert(any(SuLink.class))).thenThrow(new DuplicateKeyException("uk_short_code"));

        ValidationException ex = assertThrows(ValidationException.class, () -> service.create(req));

        assertTrue(ex.getMessage().contains("自定义短码已存在"));
        verify(redisHelper, never()).delete(anyString());
    }

    @Test
    void createShouldRejectRandomCodeWhenConcurrentDuplicate() {
        // 并发场景：随机短码落库唯一索引冲突，提示重新提交，且不清缓存
        when(mapper.insert(any(SuLink.class))).thenThrow(new DuplicateKeyException("uk_short_code"));

        ValidationException ex = assertThrows(ValidationException.class, () -> service.create(createReq("https://example.com/a")));

        assertTrue(ex.getMessage().contains("竞争冲突"));
        verify(redisHelper, never()).delete(anyString());
    }

    @Test
    void buildShortUrlShouldPreferConfiguredDomain() {
        config.setDomain("https://s.example.com");

        assertEquals("https://s.example.com/d/abc234", service.buildShortUrl("abc234"));
    }

    @Test
    void buildShortUrlShouldFallbackToRequestHost() {
        // 未配置 domain：回退当前请求 Host（getRequestURL 由 scheme/serverName/requestURI 拼接）
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setScheme("http");
        request.setServerName("localhost");
        request.setRequestURI("/micro-shorturl/d/abc");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        try {
            assertEquals("http://localhost/d/xyz", service.buildShortUrl("xyz"));
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }
    }

    @Test
    void getLinkPageShouldNormalizeShortCodeAndReturnPageData() {
        // 分页查询：短码查询条件归一化，keyword/expired 透传
        Page<SuLink> page = new Page<>(1, 10);
        page.setTotal(1);
        page.add(link(1L, "abc234"));
        when(mapper.getLinkList(any(SuLink.class), eq("kw"), eq(false))).thenReturn(page);

        SuLinkPageReq req = new SuLinkPageReq();
        req.setShortCode("ABC234");
        req.setKeyword("kw");
        req.setExpired(false);

        PageData<SuLink> result = service.getLinkPage(req);

        assertEquals(1, result.getRecords().size());
        ArgumentCaptor<SuLink> captor = ArgumentCaptor.forClass(SuLink.class);
        verify(mapper).getLinkList(captor.capture(), eq("kw"), eq(false));
        assertEquals("abc234", captor.getValue().getShortCode());
    }

    @Test
    void updateTargetShouldUpdateAndEvictCache() {
        // 增量更新目标地址：仅 id/targetUrl/remark/version，成功后清缓存并返回新值
        SuLink old = link(1L, "abc234");
        old.setVersion(0);
        SuLink updated = link(1L, "abc234");
        updated.setTargetUrl("https://example.com/new");
        when(mapper.selectById(1L)).thenReturn(old, updated);
        when(mapper.updateByIdSelective(any(SuLink.class))).thenReturn(1);

        SuLinkUpdateReq req = new SuLinkUpdateReq();
        req.setId(1L);
        req.setVersion(0);
        req.setTargetUrl("https://example.com/new");
        req.setRemark("新目标");

        SuLink result = service.updateTarget(req);

        assertEquals("https://example.com/new", result.getTargetUrl());
        ArgumentCaptor<SuLink> captor = ArgumentCaptor.forClass(SuLink.class);
        verify(mapper).updateByIdSelective(captor.capture());
        assertEquals(1L, captor.getValue().getId());
        assertEquals("https://example.com/new", captor.getValue().getTargetUrl());
        assertEquals("新目标", captor.getValue().getRemark());
        assertEquals(0, captor.getValue().getVersion());
        assertNull(captor.getValue().getShortCode());
        verify(redisHelper).delete("micro-shorturl:code:abc234");
    }

    @Test
    void updateTargetShouldRejectWhenLinkMissing() {
        SuLinkUpdateReq req = new SuLinkUpdateReq();
        req.setId(9L);
        req.setVersion(0);
        req.setTargetUrl("https://example.com/new");

        ValidationException ex = assertThrows(ValidationException.class, () -> service.updateTarget(req));

        assertEquals("数据不存在", ex.getMessage());
        verify(mapper, never()).updateByIdSelective(any(SuLink.class));
    }

    @Test
    void updateTargetShouldRejectOnOptimisticLockFailure() {
        SuLink old = link(1L, "abc234");
        old.setVersion(0);
        when(mapper.selectById(1L)).thenReturn(old);
        when(mapper.updateByIdSelective(any(SuLink.class))).thenReturn(0);

        SuLinkUpdateReq req = new SuLinkUpdateReq();
        req.setId(1L);
        req.setVersion(0);
        req.setTargetUrl("https://example.com/new");

        ValidationException ex = assertThrows(ValidationException.class, () -> service.updateTarget(req));

        assertEquals("数据不存在或已不是最新的！", ex.getMessage());
        verify(redisHelper, never()).delete(anyString());
    }

    @Test
    void updateTargetShouldRejectIllegalTargetUrl() {
        SuLinkUpdateReq req = new SuLinkUpdateReq();
        req.setId(1L);
        req.setVersion(0);
        req.setTargetUrl("ftp://example.com/file");

        assertThrows(ValidationException.class, () -> service.updateTarget(req));
        verify(mapper, never()).selectById(any());
    }

    @Test
    void updateStatusShouldToggleAndEvictCache() {
        // 启用→停用：增量更新 status/version，成功后清缓存并返回最新值
        SuLink old = link(5L, "xyz567");
        old.setStatus(1);
        old.setVersion(2);
        SuLink updated = link(5L, "xyz567");
        updated.setStatus(0);
        when(mapper.selectById(5L)).thenReturn(old, updated);
        when(mapper.updateByIdSelective(any(SuLink.class))).thenReturn(1);

        SuLinkStatusReq req = new SuLinkStatusReq();
        req.setId(5L);
        req.setStatus(0);

        SuLink result = service.updateStatus(req);

        assertEquals(0, result.getStatus());
        ArgumentCaptor<SuLink> captor = ArgumentCaptor.forClass(SuLink.class);
        verify(mapper).updateByIdSelective(captor.capture());
        assertEquals(5L, captor.getValue().getId());
        assertEquals(0, captor.getValue().getStatus());
        assertEquals(2, captor.getValue().getVersion());
        verify(redisHelper).delete("micro-shorturl:code:xyz567");
    }

    @Test
    void updateStatusShouldRejectIllegalStatus() {
        SuLinkStatusReq req = new SuLinkStatusReq();
        req.setId(5L);
        req.setStatus(2);

        assertThrows(ValidationException.class, () -> service.updateStatus(req));
        verify(mapper, never()).selectById(any());
    }

    @Test
    void updateStatusShouldRejectWhenLinkMissing() {
        SuLinkStatusReq req = new SuLinkStatusReq();
        req.setId(9L);
        req.setStatus(0);

        ValidationException ex = assertThrows(ValidationException.class, () -> service.updateStatus(req));

        assertEquals("数据不存在", ex.getMessage());
        verify(mapper, never()).updateByIdSelective(any(SuLink.class));
    }

    @Test
    void updateStatusShouldRejectOnOptimisticLockFailure() {
        SuLink old = link(5L, "xyz567");
        old.setVersion(0);
        when(mapper.selectById(5L)).thenReturn(old);
        when(mapper.updateByIdSelective(any(SuLink.class))).thenReturn(0);

        SuLinkStatusReq req = new SuLinkStatusReq();
        req.setId(5L);
        req.setStatus(0);

        ValidationException ex = assertThrows(ValidationException.class, () -> service.updateStatus(req));

        assertEquals("数据不存在或已不是最新的！", ex.getMessage());
        verify(redisHelper, never()).delete(anyString());
    }

    @Test
    void removeShouldEvictCacheForEachLink() {
        SuLink first = link(1L, "abc234");
        SuLink second = link(2L, "xyz567");
        when(mapper.selectByIds(List.of(1L, 2L))).thenReturn(List.of(first, second));
        when(mapper.deleteByIds(List.of(1L, 2L))).thenReturn(2);

        RemoveReq req = new RemoveReq();
        req.setIds(List.of(1L, 2L));

        assertEquals(2, service.remove(req));
        verify(redisHelper).delete("micro-shorturl:code:abc234");
        verify(redisHelper).delete("micro-shorturl:code:xyz567");
    }

    @Test
    void removeShouldSkipEvictWhenShortCodeMissing() {
        // 单 id 删除：脏数据（短码为空）时跳过缓存清除，不影响删除
        SuLink dirty = link(9L, null);
        when(mapper.selectByIds(List.of(9L))).thenReturn(List.of(dirty));
        when(mapper.deleteByIds(List.of(9L))).thenReturn(1);

        RemoveReq req = new RemoveReq();
        req.setId(9L);

        assertEquals(1, service.remove(req));
        verify(redisHelper, never()).delete(anyString());
    }

    @Test
    void removeShouldNotEvictWhenNoRowsDeleted() {
        // 删除 0 行（并发已删）：不清缓存
        when(mapper.selectByIds(List.of(9L))).thenReturn(List.of(link(9L, "abc234")));
        when(mapper.deleteByIds(List.of(9L))).thenReturn(0);

        RemoveReq req = new RemoveReq();
        req.setId(9L);

        assertEquals(0, service.remove(req));
        verify(redisHelper, never()).delete(anyString());
    }

    @Test
    void removeShouldRejectWhenNoIdProvided() {
        RemoveReq req = new RemoveReq();

        ValidationException ex = assertThrows(ValidationException.class, () -> service.remove(req));

        assertEquals("id 或 ids 必须填写其中一个", ex.getMessage());
        verify(mapper, never()).selectByIds(anyList());
    }

    @Test
    void evictCacheFailureShouldNotBreakUpdateStatus() {
        // 缓存清除失败被吞掉：状态切换正常返回
        SuLink old = link(5L, "xyz567");
        old.setVersion(0);
        SuLink updated = link(5L, "xyz567");
        updated.setStatus(0);
        when(mapper.selectById(5L)).thenReturn(old, updated);
        when(mapper.updateByIdSelective(any(SuLink.class))).thenReturn(1);
        doThrow(new RuntimeException("redis down")).when(redisHelper).delete(anyString());

        SuLinkStatusReq req = new SuLinkStatusReq();
        req.setId(5L);
        req.setStatus(0);

        assertEquals(0, service.updateStatus(req).getStatus());
    }

    @Test
    void evictCacheFailureShouldNotBreakUpdateTarget() {
        // 缓存清除失败被吞掉：目标地址更新正常返回
        SuLink old = link(1L, "abc234");
        old.setVersion(0);
        SuLink updated = link(1L, "abc234");
        updated.setTargetUrl("https://example.com/new");
        when(mapper.selectById(1L)).thenReturn(old, updated);
        when(mapper.updateByIdSelective(any(SuLink.class))).thenReturn(1);
        doThrow(new RuntimeException("redis down")).when(redisHelper).delete(anyString());

        SuLinkUpdateReq req = new SuLinkUpdateReq();
        req.setId(1L);
        req.setVersion(0);
        req.setTargetUrl("https://example.com/new");

        assertEquals("https://example.com/new", service.updateTarget(req).getTargetUrl());
    }

    @Test
    void evictCacheFailureShouldNotBreakRemove() {
        // 缓存清除失败被吞掉：删除正常返回删除行数
        SuLink first = link(1L, "abc234");
        SuLink second = link(2L, "xyz567");
        when(mapper.selectByIds(List.of(1L, 2L))).thenReturn(List.of(first, second));
        when(mapper.deleteByIds(List.of(1L, 2L))).thenReturn(2);
        doThrow(new RuntimeException("redis down")).when(redisHelper).delete(anyString());

        RemoveReq req = new RemoveReq();
        req.setIds(List.of(1L, 2L));

        assertEquals(2, service.remove(req));
    }

}
