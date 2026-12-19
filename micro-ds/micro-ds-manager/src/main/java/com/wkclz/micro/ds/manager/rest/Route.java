package com.wkclz.micro.ds.manager.rest;

import com.wkclz.core.annotation.Router;

/**
 * Description: 动态数据源管理模块路由常量
 * @author wangkaicun
 */
@Router(module = "micro-ds", prefix = Route.PREFIX)
public interface Route {

    String PREFIX = "/micro-ds";

    /**
     * 数据源-分页查询
     */
    String SOURCE_PAGE = "/source/page";

    /**
     * 数据源-详情
     */
    String SOURCE_INFO = "/source/info";

    /**
     * 数据源-启用中的选项列表
     */
    String SOURCE_OPTIONS = "/source/options";

    /**
     * 数据源-新增
     */
    String SOURCE_CREATE = "/source/create";

    /**
     * 数据源-修改
     */
    String SOURCE_UPDATE = "/source/update";

    /**
     * 数据源-删除
     */
    String SOURCE_REMOVE = "/source/remove";

    /**
     * 数据源-测试连接
     */
    String SOURCE_TEST = "/source/test";

}
