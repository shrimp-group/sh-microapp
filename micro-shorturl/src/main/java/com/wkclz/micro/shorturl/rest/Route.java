package com.wkclz.micro.shorturl.rest;

import com.wkclz.core.annotation.Router;

/**
 * Description: 短网址模块路由常量
 * @author wangkaicun
 */
@Router(module = "micro-shorturl", prefix = Route.PREFIX)
public interface Route {

    String PREFIX = "/micro-shorturl";

    String LINK_PAGE = "/link/page";
    String LINK_INFO = "/link/info";
    String LINK_UPDATE = "/link/update";
    String LINK_STATUS = "/link/status";
    String LINK_REMOVE = "/link/remove";
    String STAT_SUMMARY = "/stat/summary";
    String STAT_PAGE = "/stat/page";

    /**
     * 公开跳转路由前缀（免鉴权，宿主应用 whiteList 需放行 /d/**）
     */
    String REDIRECT_PREFIX = "/d";

}
