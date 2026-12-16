package com.wkclz.micro.shorturl.mapper;

import com.wkclz.micro.shorturl.bean.entity.SuLink;
import com.wkclz.mybatis.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * Description Create by shrimp-gen
 * @author wangkaicun
 * @table su_link (短链) Mapper 接口，代码重新生成不覆盖
 */

@Mapper
public interface SuLinkMapper extends BaseMapper<SuLink> {

    List<SuLink> getLinkList(@Param("query") SuLink query, @Param("keyword") String keyword, @Param("expired") Boolean expired);

    SuLink getByShortCode(@Param("shortCode") String shortCode);

    SuLink getReusable(@Param("targetUrl") String targetUrl, @Param("bizType") String bizType, @Param("status") Integer status);

    Integer increaseVisitCount(@Param("shortCode") String shortCode);

}
