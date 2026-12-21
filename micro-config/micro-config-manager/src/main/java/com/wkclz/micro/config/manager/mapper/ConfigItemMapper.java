package com.wkclz.micro.config.manager.mapper;

import com.wkclz.micro.config.manager.bean.entity.ConfigItem;
import com.wkclz.mybatis.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * Description: 配置项 Mapper，代码重新生成不覆盖
 * @author wangkaicun
 * @table config_item (配置项表)
 */
@Mapper
public interface ConfigItemMapper extends BaseMapper<ConfigItem> {

    /**
     * 分页查询：configKey 模糊匹配（有值时），按 sort, id 排序
     */
    List<ConfigItem> selectPageList(@Param("configKey") String configKey);

    /**
     * 按配置键统计（含已逻辑删除记录，uk_config_key 含 deleted，用于键唯一性校验）
     */
    long selectCountByKey(@Param("configKey") String configKey);

}
