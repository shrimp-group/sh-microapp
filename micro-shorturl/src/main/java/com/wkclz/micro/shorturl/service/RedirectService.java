package com.wkclz.micro.shorturl.service;

import com.wkclz.micro.shorturl.bean.constant.ShorturlConstants;
import com.wkclz.micro.shorturl.bean.dto.CachedLink;
import com.wkclz.micro.shorturl.bean.entity.SuLink;
import com.wkclz.micro.shorturl.bean.entity.SuVisitLog;
import com.wkclz.micro.shorturl.bean.enums.SuLinkStatusEnum;
import com.wkclz.micro.shorturl.helper.ShortCodeHelper;
import com.wkclz.micro.shorturl.mapper.SuLinkMapper;
import com.wkclz.redis.helper.RedisHelper;
import com.wkclz.web.helper.IpHelper;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.concurrent.TimeUnit;

/**
 * Description: 短链跳转解析（正负缓存/回源/失效判断/访问埋点）
 * @author wangkaicun
 */
@Slf4j
@Service
public class RedirectService {

    @Resource
    private RedisHelper redisHelper;
    @Resource
    private ObjectMapper objectMapper;
    @Resource
    private SuLinkMapper suLinkMapper;
    @Resource
    private SuVisitLogService suVisitLogService;

    /**
     * 解析短码为目标地址：格式非法/不存在/已失效均返回 null（不存在与失效写负缓存）
     */
    public String resolve(String shortCode, HttpServletRequest request) {
        log.info("短链解析, code={}", shortCode);
        String code = ShortCodeHelper.normalize(shortCode);
        if (!ShortCodeHelper.isValidFormat(code)) {
            log.warn("短码格式非法, code={}", shortCode);
            return null;
        }
        String key = ShorturlConstants.CACHE_KEY_PREFIX + code;
        CachedLink cached = readCache(key);
        if (cached == null) {
            cached = loadFromDb(code, key);
        }
        if (cached == null || cached.getTargetUrl() == null) {
            return null;
        }
        if (isInvalid(cached)) {
            log.info("短链已失效, code={}", code);
            writeNegativeCache(key);
            return null;
        }
        recordVisit(code, cached.getBizType(), request);
        return cached.getTargetUrl();
    }

    /**
     * 读取缓存：null 未命中；"N" 负缓存（targetUrl 为空的空对象）；JSON 正缓存；损坏返回 null
     */
    private CachedLink readCache(String key) {
        Object cached = redisHelper.get(key);
        if (cached == null) {
            return null;
        }
        if (ShorturlConstants.NEGATIVE_CACHE_VALUE.equals(cached)) {
            return new CachedLink();
        }
        try {
            return objectMapper.readValue((String) cached, CachedLink.class);
        } catch (Exception e) {
            log.error("短链缓存解析失败, key={}", key, e);
            return null;
        }
    }

    /**
     * 回源查询：不存在写负缓存；命中序列化写正缓存（写入失败仅记日志，不影响本次跳转）
     */
    private CachedLink loadFromDb(String code, String key) {
        SuLink link = suLinkMapper.getByShortCode(code);
        if (link == null) {
            log.info("短链不存在, code={}", code);
            writeNegativeCache(key);
            return null;
        }
        CachedLink cached = toCachedLink(link);
        try {
            redisHelper.set(key, objectMapper.writeValueAsString(cached), ShorturlConstants.CACHE_TTL_SECONDS, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.error("短链缓存写入失败, key={}", key, e);
        }
        return cached;
    }

    /**
     * 实体转缓存对象（expireTime 为空按近似永久处理）
     */
    private CachedLink toCachedLink(SuLink link) {
        CachedLink cached = new CachedLink();
        cached.setTargetUrl(link.getTargetUrl());
        cached.setBizType(link.getBizType());
        cached.setStatus(link.getStatus());
        LocalDateTime expireTime = link.getExpireTime() == null ? ShorturlConstants.MAX_EXPIRE_TIME : link.getExpireTime();
        cached.setExpireAtEpochMs(expireTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli());
        return cached;
    }

    /**
     * 失效判断：非启用状态或已过过期时间
     */
    private boolean isInvalid(CachedLink cached) {
        return !SuLinkStatusEnum.ENABLED.getCode().equals(cached.getStatus())
            || cached.getExpireAtEpochMs() == null
            || cached.getExpireAtEpochMs() < System.currentTimeMillis();
    }

    /**
     * 写负缓存（短码不存在或已失效，5 分钟）
     */
    private void writeNegativeCache(String key) {
        redisHelper.set(key, ShorturlConstants.NEGATIVE_CACHE_VALUE, ShorturlConstants.NEGATIVE_TTL_SECONDS, TimeUnit.SECONDS);
    }

    /**
     * 记录访问明细并累加计数（UA/Referer 截断至列宽 512；失败仅记日志，不影响跳转）
     */
    private void recordVisit(String code, String bizType, HttpServletRequest request) {
        try {
            SuVisitLog visitLog = new SuVisitLog();
            visitLog.setShortCode(code);
            visitLog.setBizType(bizType);
            visitLog.setIp(IpHelper.getOriginIp(request));
            visitLog.setUserAgent(truncate(request.getHeader("User-Agent"), 512));
            visitLog.setReferer(truncate(request.getHeader("Referer"), 512));
            suVisitLogService.insert(visitLog);
            suLinkMapper.increaseVisitCount(code);
        } catch (Exception e) {
            log.error("访问记录写入失败, code={}", code, e);
        }
    }

    /**
     * 按 DB 列宽截断（null 安全，超长取前缀）
     */
    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }

}
