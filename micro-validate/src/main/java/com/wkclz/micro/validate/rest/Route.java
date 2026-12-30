package com.wkclz.micro.validate.rest;


import com.wkclz.core.annotation.Router;

/**
 * Description:
 * Created: wangkaicun @ 2026-12-30
 */



@Router(module = "micro-validate", prefix = Route.PREFIX)
public interface Route {

    String PREFIX = "/micro-validate";



    String RULE_PAGE = "/rule/page";
    String RULE_INFO = "/rule/info";
    String RULE_CREATE = "/rule/create";
    String RULE_UPDATE = "/rule/update";
    String RULE_REMOVE = "/rule/remove";


    String RULE_FIELD_AND_VALIDATOR = "/rule/field_and_validator";
    String RULE_FIELD_AND_VALIDATOR_SAVE = "/rule/field_and_validator/save";



    String RULE_VALIDATOR_TEMPLATE_PAGE = "/rule/validator/template/page";
    String RULE_VALIDATOR_TEMPLATE_INFO = "/rule/validator/template/info";
    String RULE_VALIDATOR_TEMPLATE_CREATE = "/rule/validator/template/create";
    String RULE_VALIDATOR_TEMPLATE_UPDATE = "/rule/validator/template/update";
    String RULE_VALIDATOR_TEMPLATE_REMOVE = "/rule/validator/template/remove";



    // 客户端接入的相关接口

    String COMMON_RULE = "/common/rule";

}
