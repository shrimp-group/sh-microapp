package com.wkclz.micro.flowable.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.micro.flowable.bean.entity.FlowableCcRecord;
import com.wkclz.micro.flowable.bean.req.CcReadReq;
import com.wkclz.micro.flowable.bean.req.CcRecordPageReq;
import com.wkclz.micro.flowable.bean.resp.CcRecordPageResp;
import com.wkclz.micro.flowable.service.FlowableCcRecordService;
import com.wkclz.tool.utils.BeanUtil;
import com.wkclz.web.bean.IdReq;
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

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Tag(name = "9.业务端-我的抄送", description = "我的抄送分页/详情与已读标记")
@RestController
@RequestMapping(Route.PREFIX)
@Validated
public class CcRest {

    @Resource
    private FlowableCcRecordService ccRecordService;

    @Operation(summary = "1.我的抄送-分页查询", description = "固定按当前登录用户过滤，忽略外部 ccUser 传参")
    @GetMapping(Route.CC_PAGE)
    public R<PageData<CcRecordPageResp>> page(@Valid CcRecordPageReq req) {
        FlowableCcRecord query = BeanUtil.cp(req, FlowableCcRecord.class);
        // 抄送列表固定按当前用户过滤，忽略外部 ccUser 传参
        query.setCcUser(IdentityContext.getUserCode());
        PageData<CcRecordPageResp> page = ccRecordService.getMyCcPage(query, req.getKeyword());
        return R.ok(page);
    }

    @Operation(summary = "2.我的抄送-详情", description = "读取详情并标记已读")
    @GetMapping(Route.CC_INFO)
    public R<CcRecordPageResp> info(@Valid IdReq req) {
        String ccUser = IdentityContext.getUserCode();
        log.info("查询抄送详情: ccUser={}, id={}", ccUser, req.getId());
        CcRecordPageResp info = ccRecordService.ccInfo(req.getId(), ccUser);
        if (info == null) {
            return R.error("id is error");
        }
        return R.ok(info);
    }

    @Operation(summary = "3.我的抄送-标记已读", description = "id 或 ids 二选一，仅本人记录生效（已读记录幂等跳过）")
    @PostMapping(Route.CC_READ)
    public R<Integer> read(@Valid @RequestBody CcReadReq req) {
        List<Long> ids = resolveIds(req);
        String ccUser = IdentityContext.getUserCode();
        log.info("标记抄送已读: ccUser={}, rows={}", ccUser, ids.size());
        int updated = ccRecordService.markRead(ids, ccUser, LocalDateTime.now());
        return R.ok(updated);
    }

    /** id 或 ids 二选一，均缺失抛业务异常 */
    private List<Long> resolveIds(CcReadReq req) {
        if (req.getId() != null) {
            return List.of(req.getId());
        }
        if (req.getIds() != null && !req.getIds().isEmpty()) {
            return req.getIds();
        }
        throw ValidationException.of("id 与 ids 至少传一项");
    }
}
