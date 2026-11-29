package com.wkclz.micro.wxapp.service;

import com.wkclz.micro.wxapp.bean.entity.WxappLoginLog;
import com.wkclz.micro.wxapp.mapper.WxappLoginLogMapper;
import com.wkclz.mybatis.service.BaseService;
import org.springframework.stereotype.Service;

/**
 * Description Create by shrimp-gen
 * @author wangkaicun
 * @table wxapp_login_log (小程序用户登录日志) 单表服务类，代码重新生成不覆盖. 只建议完成单表的逻辑，或主表为 wxapp_login_log 的逻辑. 其他逻辑放 custom 中
 */

@Service
public class WxappLoginLogService extends BaseService<WxappLoginLog, WxappLoginLogMapper> {


    public WxappLoginLog create(WxappLoginLog entity) {
        mapper.insert(entity);
        return entity;
    }

}

