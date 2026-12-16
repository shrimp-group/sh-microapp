package com.wkclz.micro.shorturl.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.shorturl.bean.entity.SuLink;
import com.wkclz.micro.shorturl.bean.req.SuLinkPageReq;
import com.wkclz.micro.shorturl.bean.req.SuLinkStatusReq;
import com.wkclz.micro.shorturl.bean.req.SuLinkUpdateReq;
import com.wkclz.micro.shorturl.bean.resp.SuLinkResp;
import com.wkclz.micro.shorturl.service.SuLinkService;
import com.wkclz.tool.utils.BeanUtil;
import com.wkclz.web.bean.IdReq;
import com.wkclz.web.bean.RemoveReq;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Description: 短链管理 REST（分页/详情/目标更新/状态切换/删除）
 * @author wangkaicun
 */
@Tag(name = "1.短链管理", description = "短链管理接口")
@Slf4j
@RestController
@RequestMapping(Route.PREFIX)
@Validated
public class SuLinkRest {

    @Resource
    private SuLinkService suLinkService;

    @Operation(summary = "1.短链-分页查询", description = "按短码/关键字/业务分类/状态/过期过滤分页查询短链，记录附带完整短链地址")
    @GetMapping(Route.LINK_PAGE)
    public R<PageData<SuLinkResp>> suLinkPage(@Valid SuLinkPageReq req) {
        log.info("短链分页查询, req={}", req);
        PageData<SuLink> page = suLinkService.getLinkPage(req);
        PageData<SuLinkResp> newPage = page.convert(SuLinkResp.class);
        for (SuLinkResp resp : newPage.getRecords()) {
            resp.setShortUrl(suLinkService.buildShortUrl(resp.getShortCode()));
        }
        return R.ok(newPage);
    }

    @Operation(summary = "2.短链-详情", description = "根据ID查询短链详情，附带完整短链地址")
    @GetMapping(Route.LINK_INFO)
    public R<SuLinkResp> suLinkInfo(@Valid IdReq req) {
        log.info("短链详情查询, req={}", req);
        SuLink link = suLinkService.selectById(req.getId());
        if (link == null) {
            return R.error("id is error");
        }
        SuLinkResp resp = BeanUtil.cp(link, SuLinkResp.class);
        resp.setShortUrl(suLinkService.buildShortUrl(resp.getShortCode()));
        return R.ok(resp);
    }

    @Operation(summary = "3.短链-修改目标地址", description = "增量更新短链目标地址与备注，乐观锁控制")
    @PostMapping(Route.LINK_UPDATE)
    public R<SuLinkResp> suLinkUpdate(@Valid @RequestBody SuLinkUpdateReq req) {
        log.info("短链目标地址更新, req={}", req);
        SuLink link = suLinkService.updateTarget(req);
        SuLinkResp resp = BeanUtil.cp(link, SuLinkResp.class);
        resp.setShortUrl(suLinkService.buildShortUrl(resp.getShortCode()));
        return R.ok(resp);
    }

    @Operation(summary = "4.短链-状态变更", description = "切换短链启用/停用状态")
    @PostMapping(Route.LINK_STATUS)
    public R<SuLinkResp> suLinkStatus(@Valid @RequestBody SuLinkStatusReq req) {
        log.info("短链状态变更, req={}", req);
        SuLink link = suLinkService.updateStatus(req);
        SuLinkResp resp = BeanUtil.cp(link, SuLinkResp.class);
        resp.setShortUrl(suLinkService.buildShortUrl(resp.getShortCode()));
        return R.ok(resp);
    }

    @Operation(summary = "5.短链-删除", description = "按 id/ids 批量删除短链并清除跳转缓存")
    @PostMapping(Route.LINK_REMOVE)
    public R<Integer> suLinkRemove(@Valid @RequestBody RemoveReq req) {
        log.info("短链删除, req={}", req);
        return R.ok(suLinkService.remove(req));
    }

}
