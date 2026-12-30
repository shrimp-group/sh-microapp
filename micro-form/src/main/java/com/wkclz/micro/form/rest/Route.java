package com.wkclz.micro.form.rest;


import com.wkclz.core.annotation.Router;

/**
 * Description:
 * Created: wangkaicun @ 2026-12-30
 */



@Router(module = "micro-form", prefix = Route.PREFIX)
public interface Route {

    String PREFIX = "/micro-form";


    String FORM_INFO_PAGE = "/form/info/page";
    String FORM_INFO_DETAIL = "/form/info/detail";
    String FORM_INFO_CREATE = "/form/info/create";
    String FORM_INFO_UPDATE = "/form/info/update";
    String FORM_INFO_REMOVE = "/form/info/remove";


    String VERSION_PAGE = "/form/version/page";
    String VERSION_INFO = "/form/version/info";
    String VERSION_CREATE = "/form/version/create";
    String VERSION_PUBLISH = "/form/version/publish";
    String VERSION_REMOVE = "/form/version/remove";


    String FIELD_LIST = "/form/field/list";
    String FIELD_SAVE = "/form/field/save";


    String DATA_PAGE = "/form/data/page";
    String DATA_INFO = "/form/data/info";
    String DATA_REMOVE = "/form/data/remove";


    // 客户端接入的相关接口

    String COMMON_FORM_PAGE = "/common/form/page";
    String COMMON_FORM_DETAIL = "/common/form/detail";
    String COMMON_FORM_DATA_SUBMIT = "/common/form/data/submit";

}
