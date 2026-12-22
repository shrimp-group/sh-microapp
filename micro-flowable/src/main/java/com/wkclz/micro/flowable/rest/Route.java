package com.wkclz.micro.flowable.rest;

import com.wkclz.core.annotation.Router;

@Router(module = "micro-flowable", prefix = Route.PREFIX)
public interface Route {

    String PREFIX = "/micro-flowable";

    // 管理端 - 流程管理
    String ADMIN_PROCESS_PAGE = "/admin/process/page";
    String ADMIN_PROCESS_INFO = "/admin/process/info";
    String ADMIN_PROCESS_CREATE = "/admin/process/create";
    String ADMIN_PROCESS_UPDATE = "/admin/process/update";
    String ADMIN_PROCESS_REMOVE = "/admin/process/remove";
    String ADMIN_PROCESS_DEPLOY = "/admin/process/deploy";
    String ADMIN_PROCESS_VERSION_REMOVE = "/admin/process/version/remove";
    String ADMIN_PROCESS_VERSION_LIST = "/admin/process/version/list";

    // 管理端 - 节点配置
    String ADMIN_NODE_LIST = "/admin/node/list";
    String ADMIN_NODE_INFO = "/admin/node/info";
    String ADMIN_NODE_UPDATE = "/admin/node/update";

    // 管理端 - 流程分类
    String ADMIN_CATEGORY_PAGE = "/admin/category/page";
    String ADMIN_CATEGORY_LIST = "/admin/category/list";
    String ADMIN_CATEGORY_CREATE = "/admin/category/create";
    String ADMIN_CATEGORY_UPDATE = "/admin/category/update";
    String ADMIN_CATEGORY_REMOVE = "/admin/category/remove";

    // 管理端 - 透传（流程定义，命名对齐 SDK ProcessDef*）
    String ADMIN_PROC_DEF_PAGE = "/admin/proc-def/page";
    String ADMIN_PROC_DEF_INFO = "/admin/proc-def/info";
    String ADMIN_PROC_DEF_LIST = "/admin/proc-def/list";

    // 管理端 - 透传（部署记录）
    String ADMIN_DEPLOY_PAGE = "/admin/deploy/page";
    String ADMIN_DEPLOY_REMOVE = "/admin/deploy/remove";

    // 管理端 - 回调配置
    String CALLBACK_PAGE = "/callback/page";
    String CALLBACK_CREATE = "/callback/create";
    String CALLBACK_UPDATE = "/callback/update";
    String CALLBACK_REMOVE = "/callback/remove";

    // 业务端 - 申请
    String APPLY_CREATE = "/apply/create";
    String APPLY_CREATE_DRAFT = "/apply/create_draft";
    String APPLY_SUBMIT = "/apply/submit";
    String APPLY_PAGE = "/apply/page";
    String APPLY_INFO = "/apply/info";
    String APPLY_NODE_LIST = "/apply/node/list";

    // 业务端 - 任务
    String TASK_TODO_PAGE = "/task/todo/page";
    String TASK_DONE_PAGE = "/task/done/page";
    String TASK_INFO = "/task/info";
    String TASK_COMPLETE = "/task/complete";
    String TASK_CLAIM = "/task/claim";
    String TASK_UNCLAIM = "/task/unclaim";
    String TASK_REJECT = "/task/reject";
    String TASK_TRANSFER = "/task/transfer";
    String TASK_DELEGATE = "/task/delegate";
    String TASK_ADD_SIGN = "/task/add-sign";
    String TASK_REMOVE_SIGN = "/task/remove-sign";
    String TASK_URGE = "/task/urge";

    // 业务端 - 实例/历史
    String INSTANCE_PAGE = "/instance/page";
    String INSTANCE_INFO = "/instance/info";
    String INSTANCE_WITHDRAW = "/instance/withdraw";
    String HISTORY_INSTANCE_PAGE = "/history/instance/page";
    String HISTORY_TASK_PAGE = "/history/task/page";
    String HISTORY_ACTIVITY_LIST = "/history/activity/list";

    // 业务端 - 审批意见
    String APPROVAL_LIST = "/approval/list";

    // 业务端 - 我的抄送
    String CC_PAGE = "/cc/page";
    String CC_INFO = "/cc/info";
    String CC_READ = "/cc/read";

    // 异常监控
    String ERROR_PAGE = "/error/page";
    String ERROR_INFO = "/error/info";
    String ERROR_HANDLE = "/error/handle";
}
