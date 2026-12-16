package com.wkclz.micro.shorturl.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.shorturl.bean.dto.SuStatSummaryDto;
import com.wkclz.micro.shorturl.bean.entity.SuVisitLog;
import com.wkclz.micro.shorturl.bean.enums.SuStatGroupByEnum;
import com.wkclz.micro.shorturl.bean.req.SuStatSummaryReq;
import com.wkclz.micro.shorturl.bean.req.SuVisitLogPageReq;
import com.wkclz.micro.shorturl.bean.resp.SuStatSummaryResp;
import com.wkclz.micro.shorturl.bean.resp.SuVisitLogPageResp;
import com.wkclz.micro.shorturl.service.SuVisitLogService;
import com.wkclz.tool.utils.BeanUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Description: 短链统计 REST（PV/UV 汇总/访问明细分页）
 * @author wangkaicun
 */
@Tag(name = "2.短链统计", description = "短链统计接口")
@Slf4j
@RestController
@RequestMapping(Route.PREFIX)
@Validated
public class SuStatRest {

    @Resource
    private SuVisitLogService suVisitLogService;

    @Operation(summary = "1.统计-汇总", description = "按聚合维度统计 PV/UV：groupBy=code 按短码聚合，groupBy=bizType 按业务分类聚合")
    @GetMapping(Route.STAT_SUMMARY)
    public R<List<SuStatSummaryResp>> statSummary(@Valid SuStatSummaryReq req) {
        log.info("访问统计汇总, req={}", req);
        SuStatGroupByEnum groupBy = SuStatGroupByEnum.of(req.getGroupBy());
        if (groupBy == null) {
            log.error("非法聚合维度, groupBy={}", req.getGroupBy());
            throw ValidationException.of("groupBy 仅支持 code 或 bizType");
        }
        List<SuStatSummaryDto> list = switch (groupBy) {
            case CODE -> suVisitLogService.statByCode(req);
            case BIZ_TYPE -> suVisitLogService.statByBizType(req);
        };
        List<SuStatSummaryResp> respList = list.stream()
            .map(dto -> BeanUtil.cp(dto, SuStatSummaryResp.class))
            .toList();
        return R.ok(respList);
    }

    @Operation(summary = "2.统计-访问明细", description = "按短码/业务分类/访问时间范围分页查询访问明细")
    @GetMapping(Route.STAT_PAGE)
    public R<PageData<SuVisitLogPageResp>> statPage(@Valid SuVisitLogPageReq req) {
        log.info("访问明细分页查询, req={}", req);
        SuVisitLog entity = BeanUtil.cp(req, SuVisitLog.class);
        PageData<SuVisitLog> page = suVisitLogService.getLogPage(entity);
        PageData<SuVisitLogPageResp> newPage = page.convert(SuVisitLogPageResp.class);
        return R.ok(newPage);
    }

}
