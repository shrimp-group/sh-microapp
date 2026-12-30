package com.wkclz.micro.validate.cache;

import com.wkclz.micro.validate.mapper.ValidateRuleFieldMapper;
import com.wkclz.micro.validate.mapper.ValidateRuleFieldValidatorMapper;
import com.wkclz.micro.validate.mapper.ValidateRuleMapper;
import com.wkclz.micro.validate.bean.dto.ValidateRuleDto;
import com.wkclz.micro.validate.bean.dto.ValidateRuleFieldDto;
import com.wkclz.micro.validate.bean.dto.ValidateRuleFieldValidatorDto;
import com.wkclz.micro.validate.bean.entity.ValidateRuleField;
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

@Slf4j
@Component
public class ValidateRuleCache {

    private static final String CACHE_KEY = "sh:micro:validateRule:cache:time";

    private static Long CACHE_TIME = null;
    private static Map<String, ValidateRuleDto> CACHE_ITEM = null;

    @Resource
    private ValidateRuleMapper validateRuleMapper;
    @Resource
    private StringRedisTemplate stringRedisTemplate;
    @Resource
    private ValidateRuleFieldMapper validateRuleFieldMapper;
    @Resource
    private ValidateRuleFieldValidatorMapper validateRuleFieldValidatorMapper;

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
        if (CACHE_TIME == null || CACHE_ITEM == null) {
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
        if (CACHE_TIME != null && CACHE_TIME - redisTime > 1_000) {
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
     * 获取API value
     */
    public synchronized ValidateRuleDto getValidateRule(String method, String uri) {
        if (StringUtils.isBlank(method) || StringUtils.isBlank(uri)) {
            return null;
        }
        String key = method + ":" + uri;
        if (CACHE_ITEM == null) {
            init();
        }

        return CACHE_ITEM.get(key);
    }

    private synchronized void init() {
        long l = System.currentTimeMillis();
        if (CACHE_ITEM != null && CACHE_TIME != null && (l - CACHE_TIME < 5_000)) {
            return;
        }

        Map<String, ValidateRuleDto> tmp = new HashMap<>();
        List<ValidateRuleDto> rules = validateRuleMapper.get4Cache();
        if (CollectionUtils.isEmpty(rules)) {
            CACHE_ITEM = tmp;
            return;
        }
        List<ValidateRuleFieldDto> fields = validateRuleFieldMapper.get4Cache();
        Map<String, List<ValidateRuleFieldDto>> paramMap = fields.stream().collect(Collectors.groupingBy(ValidateRuleField::getFormRuleCode));
        for (ValidateRuleDto rule : rules) {
            String key = rule.getApiMethod() + ":" + rule.getApiUri();
            rule.setFields(paramMap.get(rule.getFormRuleCode()));
            tmp.put(key, rule);
        }

        List<ValidateRuleFieldValidatorDto> validators = validateRuleFieldValidatorMapper.get4Cache();
        Map<String, List<ValidateRuleFieldValidatorDto>> validatorMap = validators.stream().collect(Collectors.groupingBy(t -> t.getFormRuleCode() + ":" + t.getFieldCode()));

        for (ValidateRuleFieldDto field : fields) {
            List<ValidateRuleFieldValidatorDto> vs = validatorMap.get(field.getFormRuleCode() + ":" + field.getFieldCode());
            field.setValidators(vs);
        }

        CACHE_ITEM = tmp;
        CACHE_TIME = l;
        log.info("micro-validate: 表单校验规则更新成功 {} 项", rules.size());
    }

}
