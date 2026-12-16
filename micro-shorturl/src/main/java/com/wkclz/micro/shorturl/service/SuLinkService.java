package com.wkclz.micro.shorturl.service;

import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.shorturl.bean.constant.ShorturlConstants;
import com.wkclz.micro.shorturl.bean.entity.SuLink;
import com.wkclz.micro.shorturl.bean.enums.SuLinkStatusEnum;
import com.wkclz.micro.shorturl.bean.req.ShortUrlCreateReq;
import com.wkclz.micro.shorturl.bean.req.SuLinkPageReq;
import com.wkclz.micro.shorturl.bean.req.SuLinkStatusReq;
import com.wkclz.micro.shorturl.bean.req.SuLinkUpdateReq;
import com.wkclz.micro.shorturl.bean.resp.ShortUrlCreateResp;
import com.wkclz.micro.shorturl.config.ShorturlConfig;
import com.wkclz.micro.shorturl.helper.ShortCodeHelper;
import com.wkclz.micro.shorturl.mapper.SuLinkMapper;
import com.wkclz.mybatis.helper.PageQuery;
import com.wkclz.mybatis.service.BaseService;
import com.wkclz.redis.helper.RedisHelper;
import com.wkclz.tool.utils.BeanUtil;
import com.wkclz.web.bean.RemoveReq;
import com.wkclz.web.helper.RequestHelper;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Description: 短链管理服务（创建复用/冲突升位/目标更新/状态切换/删除）
 * @author wangkaicun
 */
@Slf4j
@Service
public class SuLinkService extends BaseService<SuLink, SuLinkMapper> {

    private static final Pattern URL_PATTERN = Pattern.compile(ShorturlConstants.URL_REGEX);

    @Resource
    private RedisHelper redisHelper;
    @Resource
    private ShorturlConfig shorturlConfig;

    /**
     * 创建短链：同目标地址优先复用，自定义短码校验冲突，随机短码冲突自动升位，成功落库后清缓存
     */
    @Transactional(rollbackFor = Exception.class)
    public ShortUrlCreateResp create(ShortUrlCreateReq req) {
        log.info("短链创建, req={}", req);
        String targetUrl = validateTargetUrl(req.getTargetUrl());
        String bizType = StringUtils.trimToEmpty(req.getBizType());
        SuLink existing = mapper.getReusable(targetUrl, bizType, SuLinkStatusEnum.ENABLED.getCode());
        if (existing != null) {
            log.info("命中可复用短链, shortCode={}", existing.getShortCode());
            return toCreateResp(existing);
        }
        SuLink link = new SuLink();
        link.setTargetUrl(targetUrl);
        link.setBizType(bizType);
        link.setExpireTime(req.getExpireTime() == null ? ShorturlConstants.MAX_EXPIRE_TIME : req.getExpireTime());
        link.setStatus(SuLinkStatusEnum.ENABLED.getCode());
        String customCode = ShortCodeHelper.normalize(req.getCustomCode());
        if (customCode != null) {
            if (!ShortCodeHelper.isValidFormat(customCode)) {
                log.error("自定义短码格式非法, customCode={}", customCode);
                throw ValidationException.of("自定义短码仅支持小写字母与数字(不含 0/1/o/l)，长度 6~16");
            }
            if (mapper.getByShortCode(customCode) != null) {
                log.error("自定义短码已存在, customCode={}", customCode);
                throw ValidationException.of("自定义短码已存在: " + customCode);
            }
            link.setShortCode(customCode);
            link.setCustomFlag(1);
        } else {
            link.setShortCode(randomCodeWithUpgrade());
            link.setCustomFlag(0);
        }
        try {
            mapper.insert(link);
        } catch (DuplicateKeyException e) {
            log.error("短码落库并发冲突, code={}, custom={}", link.getShortCode(), customCode != null, e);
            throw customCode != null
                ? ValidationException.of("自定义短码已存在: " + customCode)
                : ValidationException.of("短码生成竞争冲突，请重新提交");
        }
        evictCache(link.getShortCode());
        log.info("短链生成完成, code={}", link.getShortCode());
        return toCreateResp(link);
    }

    /**
     * 分页查询短链列表（短码精确/关键字模糊/过期过滤）
     */
    public PageData<SuLink> getLinkPage(SuLinkPageReq req) {
        log.info("短链分页查询, req={}", req);
        SuLink query = BeanUtil.cp(req, SuLink.class);
        query.setShortCode(ShortCodeHelper.normalize(req.getShortCode()));
        return PageQuery.page(req, r -> mapper.getLinkList(query, r.getKeyword(), r.getExpired()));
    }

    /**
     * 更新目标地址：增量更新，数据缺失或乐观锁失败报错，成功后清缓存
     */
    public SuLink updateTarget(SuLinkUpdateReq req) {
        log.info("短链目标地址更新, req={}", req);
        String targetUrl = validateTargetUrl(req.getTargetUrl());
        SuLink old = mapper.selectById(req.getId());
        if (old == null) {
            log.error("短链不存在, id={}", req.getId());
            throw ValidationException.of("数据不存在");
        }
        SuLink update = new SuLink();
        update.setId(req.getId());
        update.setTargetUrl(targetUrl);
        update.setRemark(req.getRemark());
        update.setVersion(req.getVersion());
        if (mapper.updateByIdSelective(update) < 1) {
            log.error("短链目标地址更新失败, id={}", req.getId());
            throw ValidationException.of("数据不存在或已不是最新的！");
        }
        evictCache(old.getShortCode());
        return mapper.selectById(req.getId());
    }

    /**
     * 切换启用/停用状态：增量更新，数据缺失或乐观锁失败报错，成功后清缓存
     */
    public SuLink updateStatus(SuLinkStatusReq req) {
        log.info("短链状态变更, req={}", req);
        if (SuLinkStatusEnum.of(req.getStatus()) == null) {
            log.error("非法状态值, status={}", req.getStatus());
            throw ValidationException.of("非法的状态值: " + req.getStatus());
        }
        SuLink old = mapper.selectById(req.getId());
        if (old == null) {
            log.error("短链不存在, id={}", req.getId());
            throw ValidationException.of("数据不存在");
        }
        SuLink update = new SuLink();
        update.setId(req.getId());
        update.setStatus(req.getStatus());
        update.setVersion(old.getVersion());
        if (mapper.updateByIdSelective(update) < 1) {
            log.error("短链状态更新失败, id={}", req.getId());
            throw ValidationException.of("数据不存在或已不是最新的！");
        }
        evictCache(old.getShortCode());
        return mapper.selectById(req.getId());
    }

    /**
     * 批量删除：先查后删，删除成功后逐个清缓存
     */
    public int remove(RemoveReq req) {
        log.info("短链删除, req={}", req);
        List<Long> ids = req.getAllIds();
        if (ids.isEmpty()) {
            log.error("删除参数缺失, req={}", req);
            throw ValidationException.of("id 或 ids 必须填写其中一个");
        }
        List<SuLink> links = mapper.selectByIds(ids);
        int rows = mapper.deleteByIds(ids);
        if (rows > 0) {
            for (SuLink link : links) {
                evictCache(link.getShortCode());
            }
        }
        log.info("短链删除完成, rows={}", rows);
        return rows;
    }

    /**
     * 目标地址校验：仅允许 http/https，非法抛 ValidationException
     */
    private String validateTargetUrl(String targetUrl) {
        if (targetUrl == null || !URL_PATTERN.matcher(targetUrl).matches()) {
            log.error("目标地址非法, targetUrl={}", targetUrl);
            throw ValidationException.of("目标地址必须为 http/https 链接");
        }
        return targetUrl;
    }

    /**
     * 随机短码生成：按配置长度起步（6~8），同长度重试 5 次后升位，8 位仍冲突报错
     */
    private String randomCodeWithUpgrade() {
        Integer configLength = shorturlConfig.getCodeLength();
        int startLength = configLength == null ? ShorturlConstants.MIN_CODE_LENGTH
            : Math.max(ShorturlConstants.MIN_CODE_LENGTH, Math.min(configLength, ShorturlConstants.MAX_CODE_LENGTH));
        for (int length = startLength; length <= ShorturlConstants.MAX_CODE_LENGTH; length++) {
            for (int retry = 0; retry < ShorturlConstants.RETRY_PER_LENGTH; retry++) {
                String code = ShortCodeHelper.randomCode(length);
                if (mapper.getByShortCode(code) == null) {
                    return code;
                }
                log.warn("短码冲突重试, length={}, code={}", length, code);
            }
        }
        log.error("短码生成冲突次数过多, startLength={}", startLength);
        throw ValidationException.of("短码生成冲突次数过多，请稍后重试");
    }

    /**
     * 组装创建响应
     */
    private ShortUrlCreateResp toCreateResp(SuLink link) {
        ShortUrlCreateResp resp = new ShortUrlCreateResp();
        resp.setShortCode(link.getShortCode());
        resp.setExpireTime(link.getExpireTime());
        resp.setShortUrl(buildShortUrl(link.getShortCode()));
        return resp;
    }

    /**
     * 短链地址回退顺序：配置 domain > 请求 Host > 相对路径
     */
    public String buildShortUrl(String code) {
        String domain = shorturlConfig.getDomain();
        if (domain != null && !domain.isBlank()) {
            return domain + ShorturlConstants.REDIRECT_PATH + code;
        }
        HttpServletRequest request = RequestHelper.getRequest();
        if (request != null) {
            return request.getRequestURL().toString().replace(request.getRequestURI(), "") + ShorturlConstants.REDIRECT_PATH + code;
        }
        return ShorturlConstants.REDIRECT_PATH + code;
    }

    /**
     * 清除短码缓存（短码归一化后为空则跳过，清除失败仅记日志不影响管理端写操作）
     */
    private void evictCache(String shortCode) {
        String code = ShortCodeHelper.normalize(shortCode);
        if (code == null) {
            log.info("跳过缓存清除, shortCode={}", shortCode);
            return;
        }
        try {
            redisHelper.delete(ShorturlConstants.CACHE_KEY_PREFIX + code);
        } catch (Exception e) {
            log.error("短链缓存清除失败, code={}", code, e);
        }
    }

}
