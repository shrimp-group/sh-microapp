package com.wkclz.micro.shorturl.api;

import com.wkclz.micro.shorturl.bean.req.ShortUrlCreateReq;
import com.wkclz.micro.shorturl.bean.resp.ShortUrlCreateResp;
import com.wkclz.micro.shorturl.service.SuLinkService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Description: 短链生成对外 API（供其他模块/宿主应用调用，委托 SuLinkService）
 * @author wangkaicun
 */
@Slf4j
@Component
public class ShortUrlApi {

    @Resource
    private SuLinkService suLinkService;

    /**
     * 创建短链：同目标地址优先复用，自定义短码校验冲突，随机短码冲突自动升位
     */
    public ShortUrlCreateResp create(ShortUrlCreateReq req) {
        log.info("ShortUrlApi 生成短链, req={}", req);
        return suLinkService.create(req);
    }

}
