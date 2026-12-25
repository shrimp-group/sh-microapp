package com.wkclz.micro.dag.mapper;

import com.wkclz.micro.dag.bean.entity.DagProcessVersion;
import com.wkclz.mybatis.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface DagProcessVersionMapper extends BaseMapper<DagProcessVersion> {

    /** 按页内 dagCode 批量取回版本行（流程分页聚合，单次 IN 查询消除 N+1） */
    List<DagProcessVersion> listByDagCodes(@Param("dagCodes") List<String> dagCodes);
}
