package com.wkclz.micro.flowable.service;

import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.flowable.bean.entity.FlowableCallbackConfig;
import com.wkclz.micro.flowable.bean.entity.FlowableNodeConfig;
import com.wkclz.micro.flowable.bean.enums.CallbackEventType;
import com.wkclz.micro.flowable.bean.req.CallbackConfigCreateReq;
import com.wkclz.micro.flowable.bean.req.CallbackConfigUpdateReq;
import com.wkclz.micro.flowable.mapper.FlowableCallbackConfigMapper;
import com.wkclz.mybatis.helper.PageQuery;
import com.wkclz.mybatis.service.BaseService;
import com.wkclz.tool.utils.BeanUtil;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;

/**
 * HTTP 回调配置服务：管理端 CRUD + 回调推送用启用配置查询；
 * 写入校验：processCode 必填、URL 合法性、eventType 合法、节点级配置不得订阅 PROCESS_END 且节点必须存在
 */
@Slf4j
@Service
public class FlowableCallbackConfigService extends BaseService<FlowableCallbackConfig, FlowableCallbackConfigMapper> {

    @Resource
    private FlowableNodeConfigService nodeConfigService;

    /** 回调配置分页：processCode 必填 + nodeKey/eventType/enabled 可选过滤 */
    public PageData<FlowableCallbackConfig> getPage(FlowableCallbackConfig query) {
        log.info("回调配置分页查询: processCode={}, nodeKey={}, eventType={}, enabled={}",
                query.getProcessCode(), query.getNodeKey(), query.getEventType(), query.getEnabled());
        if (StringUtils.isBlank(query.getProcessCode())) {
            log.warn("回调配置分页查询缺少 processCode");
            throw ValidationException.of("processCode 不能为空");
        }
        return PageQuery.page(query, mapper::getPage);
    }

    /** 新增配置：eventType 缺省 ALL、enabled 缺省 1、sort 固定 0（insert 空值显式落库，NOT NULL 列需给定默认值） */
    public FlowableCallbackConfig create(CallbackConfigCreateReq req) {
        log.info("创建回调配置: processCode={}, nodeKey={}, callbackUrl={}", req.getProcessCode(), req.getNodeKey(), req.getCallbackUrl());
        FlowableCallbackConfig config = BeanUtil.cp(req, FlowableCallbackConfig.class);
        if (StringUtils.isBlank(config.getEventType())) {
            config.setEventType(CallbackEventType.ALL.name());
        }
        if (config.getEnabled() == null) {
            config.setEnabled(1);
        }
        config.setSort(0);
        validate(config);
        insert(config);
        log.info("创建回调配置成功: id={}, callbackUrl={}", config.getId(), config.getCallbackUrl());
        return config;
    }

    /**
     * 修改配置（version 乐观锁）：全字段更新，nodeKey 传空可清空（节点级改回流程级）；
     * 签名密钥协议（分页 SQL 掩码回显 6 个 *）：null/空串=用户有意清空、含 *=不变更（掩码原样提交）、明文=覆盖；
     * eventType 缺省 ALL、enabled 缺省保持原值、sort 不参与编辑保持原值
     */
    public FlowableCallbackConfig update(CallbackConfigUpdateReq req) {
        log.info("修改回调配置: id={}, callbackUrl={}", req.getId(), req.getCallbackUrl());
        FlowableCallbackConfig existing = selectById(req.getId());
        if (existing == null) {
            log.warn("回调配置不存在: id={}", req.getId());
            throw ValidationException.of("回调配置不存在: " + req.getId());
        }
        FlowableCallbackConfig update = new FlowableCallbackConfig();
        update.setId(req.getId());
        update.setVersion(req.getVersion());
        update.setProcessCode(req.getProcessCode());
        update.setNodeKey(req.getNodeKey());
        update.setEventType(req.getEventType());
        update.setCallbackUrl(req.getCallbackUrl());
        String secret = req.getCallbackSecret();
        if (secret == null || secret.isBlank()) {
            update.setCallbackSecret("");
        } else if (secret.contains("*")) {
            update.setCallbackSecret(existing.getCallbackSecret());
        } else {
            update.setCallbackSecret(secret.trim());
        }
        update.setEnabled(req.getEnabled());
        update.setRemark(req.getRemark());
        update.setSort(existing.getSort());
        if (StringUtils.isBlank(update.getEventType())) {
            update.setEventType(CallbackEventType.ALL.name());
        }
        if (update.getEnabled() == null) {
            update.setEnabled(existing.getEnabled());
        }
        validate(update);
        if (updateById(update) == 0) {
            log.warn("回调配置乐观锁冲突: id={}, version={}", req.getId(), req.getVersion());
            throw ValidationException.of("回调配置已变更，请刷新后重试");
        }
        return selectById(req.getId());
    }

    /** 删除配置（逻辑删除） */
    public int remove(Long id) {
        log.info("删除回调配置: id={}", id);
        FlowableCallbackConfig existing = selectById(id);
        if (existing == null) {
            log.warn("回调配置不存在: id={}", id);
            throw ValidationException.of("回调配置不存在: " + id);
        }
        FlowableCallbackConfig del = new FlowableCallbackConfig();
        del.setId(id);
        return deleteById(del);
    }

    /** 回调推送用：查询流程全部启用的配置（含流程级与节点级行），event_type 过滤由推送方按事件类型完成 */
    public List<FlowableCallbackConfig> selectEnabledByProcessCode(String processCode) {
        if (StringUtils.isBlank(processCode)) {
            return List.of();
        }
        FlowableCallbackConfig param = new FlowableCallbackConfig();
        param.setProcessCode(processCode);
        param.setEnabled(1);
        return selectByEntity(param);
    }

    /** 写入校验：processCode 必填、URL 合法、eventType 合法、节点级配置事件与节点存在性 */
    private void validate(FlowableCallbackConfig config) {
        if (StringUtils.isBlank(config.getProcessCode())) {
            log.warn("回调配置校验失败（processCode 缺失）");
            throw ValidationException.of("processCode 不能为空");
        }
        validateCallbackUrl(config.getCallbackUrl());
        validateEventType(config.getEventType());
        if (StringUtils.isNotBlank(config.getNodeKey())) {
            if (CallbackEventType.PROCESS_END.name().equals(config.getEventType())) {
                log.warn("回调配置校验失败（节点级订阅 PROCESS_END）: nodeKey={}", config.getNodeKey());
                throw ValidationException.of("节点级配置不支持订阅流程结束事件");
            }
            validateNodeKey(config.getProcessCode(), config.getNodeKey());
        }
    }

    /** URL 校验：必须 http/https 前缀且可构造出带 host 的合法 URI */
    private void validateCallbackUrl(String callbackUrl) {
        if (callbackUrl == null || (!callbackUrl.startsWith("http://") && !callbackUrl.startsWith("https://"))) {
            log.warn("回调 URL 校验失败（协议前缀）: {}", callbackUrl);
            throw ValidationException.of("callbackUrl 必须以 http:// 或 https:// 开头");
        }
        URI uri;
        try {
            uri = new URI(callbackUrl);
        } catch (URISyntaxException e) {
            log.warn("回调 URL 校验失败（格式非法）: {}", callbackUrl);
            throw ValidationException.of("callbackUrl 格式非法: " + callbackUrl);
        }
        if (StringUtils.isBlank(uri.getHost())) {
            log.warn("回调 URL 校验失败（host 缺失）: {}", callbackUrl);
            throw ValidationException.of("callbackUrl 缺少 host: " + callbackUrl);
        }
    }

    /** eventType 校验：必须是 CallbackEventType 合法枚举值 */
    private void validateEventType(String eventType) {
        for (CallbackEventType type : CallbackEventType.values()) {
            if (type.name().equals(eventType)) {
                return;
            }
        }
        log.warn("回调配置校验失败（eventType 非法）: {}", eventType);
        throw ValidationException.of("eventType 非法: " + eventType);
    }

    /** 节点存在性校验：nodeKey 存在于该流程任一版本的节点配置即可（查全部版本，任一行命中） */
    private void validateNodeKey(String processCode, String nodeKey) {
        FlowableNodeConfig param = new FlowableNodeConfig();
        param.setProcessCode(processCode);
        param.setNodeKey(nodeKey);
        if (nodeConfigService.selectByEntity(param).isEmpty()) {
            log.warn("回调配置校验失败（节点不存在）: processCode={}, nodeKey={}", processCode, nodeKey);
            throw ValidationException.of("节点[" + nodeKey + "]不存在于流程[" + processCode + "]的节点配置");
        }
    }
}
