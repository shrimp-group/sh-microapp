package com.wkclz.micro.form.rest;


import com.wkclz.core.annotation.Router;

/**
 * Description:
 * Created: wangkaicun @ 2026-12-30
 */



@Router(module = "micro-form", prefix = Route.PREFIX)
public interface Route {

    String PREFIX = "/micro-form";


    String FORM_PAGE = "/form/page";
    String FORM_INFO = "/form/info";
    String FORM_CREATE = "/form/create";
    String FORM_UPDATE = "/form/update";
    String FORM_REMOVE = "/form/remove";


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
