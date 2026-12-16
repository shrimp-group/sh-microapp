package com.wkclz.micro.shorturl.bean;

import com.wkclz.micro.shorturl.bean.dto.CachedLink;
import com.wkclz.micro.shorturl.bean.dto.SuStatSummaryDto;
import com.wkclz.micro.shorturl.bean.entity.SuLink;
import com.wkclz.micro.shorturl.bean.entity.SuVisitLog;
import com.wkclz.micro.shorturl.bean.req.ShortUrlCreateReq;
import com.wkclz.micro.shorturl.bean.req.SuLinkPageReq;
import com.wkclz.micro.shorturl.bean.req.SuLinkStatusReq;
import com.wkclz.micro.shorturl.bean.req.SuLinkUpdateReq;
import com.wkclz.micro.shorturl.bean.req.SuStatSummaryReq;
import com.wkclz.micro.shorturl.bean.req.SuVisitLogPageReq;
import com.wkclz.micro.shorturl.bean.resp.ShortUrlCreateResp;
import com.wkclz.micro.shorturl.bean.resp.SuLinkResp;
import com.wkclz.micro.shorturl.bean.resp.SuStatSummaryResp;
import com.wkclz.micro.shorturl.bean.resp.SuVisitLogPageResp;
import com.wkclz.micro.testsupport.CopyCoverageTestSupport;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * 实体拷贝方法覆盖测试：手写 copy/copyIfNotNull 由 CopyCoverageTestSupport 通用断言 +
 * 本类显式行为用例；其余 Req/Resp/Dto 无手写拷贝方法，由实例化检查兜底。
 */
class BeanCopyCoverageTest {

    /**
     * bean 包下全部类（entity/dto/req/resp），供 coverAll 遍历与实例化检查使用
     */
    private static List<Class<?>> allBeanClasses() {
        return List.of(
                SuLink.class,
                SuVisitLog.class,
                CachedLink.class,
                SuStatSummaryDto.class,
                ShortUrlCreateReq.class,
                SuLinkPageReq.class,
                SuLinkUpdateReq.class,
                SuLinkStatusReq.class,
                SuStatSummaryReq.class,
                SuVisitLogPageReq.class,
                ShortUrlCreateResp.class,
                SuLinkResp.class,
                SuStatSummaryResp.class,
                SuVisitLogPageResp.class
        );
    }

    @Test
    void shouldEnumerateAllBeanClasses() {
        CopyCoverageTestSupport.coverAll(allBeanClasses());
    }

    @Test
    void shouldInstantiateAllBeanClasses() throws Exception {
        for (Class<?> type : allBeanClasses()) {
            var ctor = type.getDeclaredConstructor();
            ctor.setAccessible(true);
            assertNotNull(ctor.newInstance(), type.getSimpleName() + " should be instantiable");
        }
    }

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 1, 1, 12, 0, 0);

    private SuLink fullLink() {
        SuLink link = new SuLink();
        link.setId(1L);
        link.setShortCode("abc123");
        link.setTargetUrl("https://example.com/a");
        link.setBizType("promo");
        link.setExpireTime(NOW);
        link.setStatus(1);
        link.setVisitCount(99L);
        link.setCustomFlag(0);
        link.setSort(2);
        link.setCreateTime(NOW);
        link.setCreateBy("creator");
        link.setUpdateTime(NOW);
        link.setUpdateBy("updater");
        link.setRemark("备注");
        link.setVersion(3);
        return link;
    }

    private SuVisitLog fullLog() {
        SuVisitLog log = new SuVisitLog();
        log.setId(2L);
        log.setShortCode("abc123");
        log.setBizType("promo");
        log.setIp("127.0.0.1");
        log.setUserAgent("UA");
        log.setReferer("https://ref.example.com");
        log.setSort(1);
        log.setCreateTime(NOW);
        log.setCreateBy("creator");
        log.setUpdateTime(NOW);
        log.setUpdateBy("updater");
        log.setRemark("备注");
        log.setVersion(5);
        return log;
    }

    @Test
    void suLinkCopyShouldCopyAllFields() {
        SuLink source = fullLink();
        SuLink target = SuLink.copy(source, new SuLink());
        assertEquals(source.getId(), target.getId());
        assertEquals(source.getShortCode(), target.getShortCode());
        assertEquals(source.getTargetUrl(), target.getTargetUrl());
        assertEquals(source.getBizType(), target.getBizType());
        assertEquals(source.getExpireTime(), target.getExpireTime());
        assertEquals(source.getStatus(), target.getStatus());
        assertEquals(source.getVisitCount(), target.getVisitCount());
        assertEquals(source.getCustomFlag(), target.getCustomFlag());
        assertEquals(source.getSort(), target.getSort());
        assertEquals(source.getCreateTime(), target.getCreateTime());
        assertEquals(source.getCreateBy(), target.getCreateBy());
        assertEquals(source.getUpdateTime(), target.getUpdateTime());
        assertEquals(source.getUpdateBy(), target.getUpdateBy());
        assertEquals(source.getRemark(), target.getRemark());
        assertEquals(source.getVersion(), target.getVersion());
    }

    @Test
    void suLinkCopyShouldReturnNewTargetWhenBothNull() {
        SuLink target = SuLink.copy(null, null);
        assertNotNull(target);
        assertNull(target.getShortCode());
    }

    @Test
    void suLinkCopyShouldReturnGivenTargetWhenSourceNull() {
        SuLink given = new SuLink();
        assertSame(given, SuLink.copy(null, given));
    }

    @Test
    void suLinkCopyIfNotNullShouldCopyOnlyNonNull() {
        SuLink source = new SuLink();
        source.setShortCode("abc123");
        source.setStatus(1);
        SuLink target = new SuLink();
        target.setTargetUrl("https://example.com/keep");
        target.setVersion(7);

        SuLink result = SuLink.copyIfNotNull(source, target);

        assertSame(target, result);
        assertEquals("abc123", result.getShortCode());
        assertEquals(1, result.getStatus());
        assertEquals("https://example.com/keep", result.getTargetUrl());
        assertEquals(7, result.getVersion());
    }

    @Test
    void suLinkCopyIfNotNullShouldCopyAllWhenFull() {
        SuLink result = SuLink.copyIfNotNull(fullLink(), new SuLink());
        assertEquals("abc123", result.getShortCode());
        assertEquals(99L, result.getVisitCount());
        assertEquals(NOW, result.getExpireTime());
        assertEquals(3, result.getVersion());
    }

    @Test
    void suLinkCopyIfNotNullShouldReturnNewTargetWhenBothNull() {
        assertNotNull(SuLink.copyIfNotNull(null, null));
    }

    @Test
    void suVisitLogCopyShouldCopyAllFields() {
        SuVisitLog source = fullLog();
        SuVisitLog target = SuVisitLog.copy(source, new SuVisitLog());
        assertEquals(source.getId(), target.getId());
        assertEquals(source.getShortCode(), target.getShortCode());
        assertEquals(source.getBizType(), target.getBizType());
        assertEquals(source.getIp(), target.getIp());
        assertEquals(source.getUserAgent(), target.getUserAgent());
        assertEquals(source.getReferer(), target.getReferer());
        assertEquals(source.getSort(), target.getSort());
        assertEquals(source.getCreateTime(), target.getCreateTime());
        assertEquals(source.getCreateBy(), target.getCreateBy());
        assertEquals(source.getUpdateTime(), target.getUpdateTime());
        assertEquals(source.getUpdateBy(), target.getUpdateBy());
        assertEquals(source.getRemark(), target.getRemark());
        assertEquals(source.getVersion(), target.getVersion());
    }

    @Test
    void suVisitLogCopyShouldReturnNewTargetWhenBothNull() {
        SuVisitLog target = SuVisitLog.copy(null, null);
        assertNotNull(target);
        assertNull(target.getShortCode());
    }

    @Test
    void suVisitLogCopyIfNotNullShouldCopyOnlyNonNull() {
        SuVisitLog source = new SuVisitLog();
        source.setIp("10.0.0.1");
        SuVisitLog target = new SuVisitLog();
        target.setShortCode("keep123");

        SuVisitLog result = SuVisitLog.copyIfNotNull(source, target);

        assertSame(target, result);
        assertEquals("10.0.0.1", result.getIp());
        assertEquals("keep123", result.getShortCode());
        assertNull(result.getBizType());
    }

    @Test
    void suVisitLogCopyIfNotNullShouldCopyAllWhenFull() {
        SuVisitLog result = SuVisitLog.copyIfNotNull(fullLog(), new SuVisitLog());
        assertEquals("abc123", result.getShortCode());
        assertEquals("UA", result.getUserAgent());
        assertEquals(5, result.getVersion());
    }

    @Test
    void suVisitLogCopyIfNotNullShouldReturnNewTargetWhenBothNull() {
        assertNotNull(SuVisitLog.copyIfNotNull(null, null));
    }

}
