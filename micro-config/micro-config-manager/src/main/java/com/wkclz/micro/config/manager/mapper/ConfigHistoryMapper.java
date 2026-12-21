package com.wkclz.micro.config.manager.mapper;

import com.wkclz.micro.config.manager.bean.entity.ConfigHistory;
import com.wkclz.mybatis.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * Description: 配置变更历史 Mapper，代码重新生成不覆盖
 * @author wangkaicun
 * @table config_history (配置变更历史表)
 */
@Mapper
public interface ConfigHistoryMapper extends BaseMapper<ConfigHistory> {

    /**
     * 分页查询：configKey 精确匹配（前端按行查），create_time 倒序
     */
    List<ConfigHistory> selectPageList(@Param("configKey") String configKey);

}
