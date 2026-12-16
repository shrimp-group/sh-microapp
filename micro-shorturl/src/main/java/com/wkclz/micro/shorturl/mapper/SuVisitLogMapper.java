package com.wkclz.micro.shorturl.mapper;

import com.wkclz.micro.shorturl.bean.dto.SuStatSummaryDto;
import com.wkclz.micro.shorturl.bean.entity.SuVisitLog;
import com.wkclz.micro.shorturl.bean.req.SuStatSummaryReq;
import com.wkclz.mybatis.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * Description Create by shrimp-gen
 * @author wangkaicun
 * @table su_visit_log (短链访问明细) Mapper 接口，代码重新生成不覆盖
 */

@Mapper
public interface SuVisitLogMapper extends BaseMapper<SuVisitLog> {

    List<SuVisitLog> getLogList(SuVisitLog entity);

    List<SuStatSummaryDto> statByCode(SuStatSummaryReq req);

    List<SuStatSummaryDto> statByBizType(SuStatSummaryReq req);

}
