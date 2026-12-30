package com.wkclz.micro.form.cache;

import com.wkclz.micro.form.bean.dto.FormCacheDto;
import com.wkclz.micro.form.bean.entity.FormField;
import com.wkclz.micro.form.bean.entity.FormVersion;
import com.wkclz.micro.form.mapper.FormFieldMapper;
import com.wkclz.micro.form.mapper.FormInfoMapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.redis.core.BoundValueOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 表单发布缓存：form_code → 当前 PUBLISHED 版本号 + 字段集快照。
 * 沿用 Redis 时间戳 + 本地 Map 热更新机制：Redis key（sh:micro:form:cache:time）存刷新时间戳，
 * @Scheduled(fixedDelay = 12s) 轮询比对，init() 内置 5 秒防抖；
 * clearCache() 写 Redis 时间戳（1 分钟过期）→ 本实例立即生效，其他实例 12 秒内轮询生效。
 * 仅缓存 ENABLED 且有 PUBLISHED 版本的表单，缓存未命中即表单不存在/停用/未发布
 */
@Slf4j
@Component
public class FormCache {

    private static final String CACHE_KEY = "sh:micro:form:cache:time";

    private static Long CACHE_TIME = null;
    private static Map<String, FormCacheDto> CACHE_FORM = null;

    @Resource
    private FormInfoMapper formInfoMapper;
    @Resource
    private FormFieldMapper formFieldMapper;
    @Resource
    private StringRedisTemplate stringRedisTemplate;

    public void clearCache() {
        long now = System.currentTimeMillis();
        BoundValueOperations<String, String> ops = stringRedisTemplate.boundValueOps(CACHE_KEY);
        ops.set(now + "");
        ops.expire(1, TimeUnit.MINUTES);

        CACHE_TIME = null;
        // 当前实例，立即生效。其他实例，依赖于 redis 标识
        init();
    }

    @Scheduled(fixedDelay = 12_000, initialDelay = 32_000)
    public void autoReflash() {
        if (CACHE_TIME == null || CACHE_FORM == null) {
            init();
            return;
        }
        String changeTime = stringRedisTemplate.boundValueOps(CACHE_KEY).get();
        if (changeTime == null) {
            return;
        }

        long now = System.currentTimeMillis();
        long redisTime = Long.parseLong(changeTime);

        // 本地缓存时间更大，不处理
        if (CACHE_TIME - redisTime > 1_000) {
            return;
        }

        // 超过1分钟不处理
        if (now - redisTime > 60_000) {
            return;
        }

        // 更新缓存
        init();
    }

    /**
     * 获取表单当前 PUBLISHED 版本 + 字段集快照，未命中返回 null
     */
    public FormCacheDto getPublishedForm(String formCode) {
        if (StringUtils.isBlank(formCode)) {
            return null;
        }
        if (CACHE_FORM == null) {
            init();
        }
        return CACHE_FORM.get(formCode);
    }

    private synchronized void init() {
        long l = System.currentTimeMillis();
        if (CACHE_FORM != null && CACHE_TIME != null && (l - CACHE_TIME < 5_000)) {
            return;
        }

        Map<String, FormCacheDto> tmp = new HashMap<>();
        List<FormVersion> published = formInfoMapper.getPublished4Cache();
        if (CollectionUtils.isNotEmpty(published)) {
            List<FormField> fields = formFieldMapper.getPublished4Cache();
            Map<String, List<FormField>> fieldMap = fields.stream().collect(Collectors.groupingBy(FormField::getFormCode));
            for (FormVersion version : published) {
                FormCacheDto dto = new FormCacheDto();
                dto.setVersion(version.getFormVersion());
                dto.setFields(fieldMap.get(version.getFormCode()));
                tmp.put(version.getFormCode(), dto);
            }
        }

        CACHE_FORM = tmp;
        CACHE_TIME = l;
        log.info("micro-form: 表单发布缓存更新成功 {} 项", tmp.size());
    }

}
