package com.wkclz.micro.config.manager.service;

import com.wkclz.core.base.PageData;
import com.wkclz.micro.config.manager.bean.entity.ConfigHistory;
import com.wkclz.micro.config.manager.bean.req.ConfigHistoryPageReq;
import com.wkclz.micro.config.manager.bean.resp.ConfigHistoryPageResp;
import com.wkclz.micro.config.manager.mapper.ConfigHistoryMapper;
import com.wkclz.mybatis.helper.PageQuery;
import com.wkclz.mybatis.service.BaseService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Description: 配置变更历史服务（按 config_key 分页查询，时间倒序）
 * @author wangkaicun
 */
@Slf4j
@Service
public class ConfigHistoryService extends BaseService<ConfigHistory, ConfigHistoryMapper> {

    /**
     * 按 config_key 分页查询变更历史（精确匹配，create_time 倒序）
     */
    public PageData<ConfigHistoryPageResp> page(ConfigHistoryPageReq req) {
        log.info("变更历史分页查询, configKey={}", req.getConfigKey());
        PageData<ConfigHistory> page = PageQuery.page(req, r -> mapper.selectPageList(r.getConfigKey()));
        return PageData.convert(page, page.getRecords().stream().map(ConfigHistoryPageResp::copy).toList());
    }

}
