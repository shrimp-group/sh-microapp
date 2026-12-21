package com.wkclz.micro.config.manager.rest;

import com.wkclz.core.annotation.Router;

/**
 * Description: 配置中心管理模块路由常量
 * @author wangkaicun
 */
@Router(module = "micro-config", prefix = Route.PREFIX)
public interface Route {

    String PREFIX = "/micro-config";

    /**
     * 配置项-分页查询
     */
    String ITEM_PAGE = "/item/page";

    /**
     * 配置项-详情
     */
    String ITEM_INFO = "/item/info";

    /**
     * 配置项-新增
     */
    String ITEM_CREATE = "/item/create";

    /**
     * 配置项-修改
     */
    String ITEM_UPDATE = "/item/update";

    /**
     * 配置项-删除
     */
    String ITEM_REMOVE = "/item/remove";

    /**
     * 变更历史-分页查询
     */
    String HISTORY_PAGE = "/history/page";

}
