package com.wkclz.micro.ds.client.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 测试专用 Mapper：验证路由与只读拦截（insert 经 Executor.update 路径）
 */
public interface DsRoutingTestMapper {

    @Insert("insert into t_item(name) values(#{name})")
    int insert(@Param("name") String name);

    @Select("select count(*) from t_item")
    long count();

    @Select("select name from t_item order by id")
    List<String> names();

}
