package com.wkclz.micro.ds.manager.mapper;

import com.wkclz.micro.ds.client.bean.entity.DsSource;
import com.wkclz.mybatis.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * Description Create by shrimp-gen
 * @author wangkaicun
 * @table ds_source (数据源信息) Mapper 接口，代码重新生成不覆盖
 */

@Mapper
public interface DsSourceMapper extends BaseMapper<DsSource> {

    /**
     * 分页查询：keyword 模糊匹配编码/名称，status/readonly 精确，按 sort, id 排序
     */
    List<DsSource> selectPageList(@Param("keyword") String keyword, @Param("status") Integer status, @Param("readonly") Integer readonly);

    /**
     * 按编码统计（含已逻辑删除记录，用于编码唯一性校验）
     */
    long selectCountByCode(@Param("dsCode") String dsCode);

}
