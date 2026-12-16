package com.wkclz.micro.shorturl.service;

import com.wkclz.core.base.PageData;
import com.wkclz.micro.shorturl.bean.dto.SuStatSummaryDto;
import com.wkclz.micro.shorturl.bean.entity.SuVisitLog;
import com.wkclz.micro.shorturl.bean.req.SuStatSummaryReq;
import com.wkclz.micro.shorturl.mapper.SuVisitLogMapper;
import com.wkclz.mybatis.helper.PageQuery;
import com.wkclz.mybatis.service.BaseService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Description: 访问明细服务（明细分页/按短码统计/按业务分类统计）
 * @author wangkaicun
 */
@Slf4j
@Service
public class SuVisitLogService extends BaseService<SuVisitLog, SuVisitLogMapper> {

    /**
     * 访问明细分页查询
     */
    public PageData<SuVisitLog> getLogPage(SuVisitLog entity) {
        log.info("访问明细分页查询, entity={}", entity);
        return PageQuery.page(entity, mapper::getLogList);
    }

    /**
     * 按短码聚合统计（PV/UV）
     */
    public List<SuStatSummaryDto> statByCode(SuStatSummaryReq req) {
        log.info("按短码统计, req={}", req);
        return mapper.statByCode(req);
    }

    /**
     * 按业务分类聚合统计（PV/UV）
     */
    public List<SuStatSummaryDto> statByBizType(SuStatSummaryReq req) {
        log.info("按业务分类统计, req={}", req);
        return mapper.statByBizType(req);
    }

}
