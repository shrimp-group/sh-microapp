package com.wkclz.micro.config.manager.service;

import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.config.client.bean.enums.ConfigType;
import com.wkclz.micro.config.client.event.ConfigRefreshEvent;
import com.wkclz.micro.config.client.service.ConfigSnapshotHolder;
import com.wkclz.micro.config.manager.bean.entity.ConfigHistory;
import com.wkclz.micro.config.manager.bean.entity.ConfigItem;
import com.wkclz.micro.config.manager.bean.enums.ConfigAction;
import com.wkclz.micro.config.manager.bean.req.ConfigItemCreateReq;
import com.wkclz.micro.config.manager.bean.req.ConfigItemPageReq;
import com.wkclz.micro.config.manager.bean.req.ConfigItemRemoveReq;
import com.wkclz.micro.config.manager.bean.req.ConfigItemUpdateReq;
import com.wkclz.micro.config.manager.bean.resp.ConfigItemCreateResp;
import com.wkclz.micro.config.manager.bean.resp.ConfigItemPageResp;
import com.wkclz.micro.config.manager.helper.ConfigVerifyHelper;
import com.wkclz.micro.config.manager.mapper.ConfigHistoryMapper;
import com.wkclz.micro.config.manager.mapper.ConfigItemMapper;
import com.wkclz.mybatis.helper.PageQuery;
import com.wkclz.mybatis.service.BaseService;
import com.wkclz.tool.utils.BeanUtil;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Set;
import java.util.regex.Pattern;

/**
 * Description: 配置项维护服务（分页/详情/新增/修改/删除 + 校验链 + 变更历史 + 变更通知）。
 * 变更落库后：历史同事务写入；快照同步与 ConfigRefreshEvent 发布经 afterCommit 执行（保证提交后 client 生效）
 * @author wangkaicun
 */
@Slf4j
@Service
public class ConfigItemService extends BaseService<ConfigItem, ConfigItemMapper> {

    /**
     * 配置键格式：字母开头，仅含字母/数字/点号/下划线/中划线，长度 2~128（支持 greeting.name 点号分层）
     */
    private static final Pattern KEY_PATTERN = Pattern.compile("^[A-Za-z][A-Za-z0-9._-]{1,127}$");
    private static final int NULLABLE_DEFAULT = 1;
    private static final int SORT_DEFAULT = 0;

    @Resource
    private ApplicationEventPublisher publisher;
    @Resource
    private ConfigVerifyHelper verifyHelper;
    @Resource
    private ConfigHistoryMapper historyMapper;
    @Resource
    private ConfigSnapshotHolder configSnapshotHolder;

    /**
     * 分页查询，configKey 模糊匹配，按 sort,id 排序
     */
    public PageData<ConfigItemPageResp> page(ConfigItemPageReq req) {
        log.info("配置项分页查询, configKey={}", req.getConfigKey());
        PageData<ConfigItem> page = PageQuery.page(req, r -> mapper.selectPageList(r.getConfigKey()));
        return PageData.convert(page, page.getRecords().stream().map(ConfigItemPageResp::copy).toList());
    }

    /**
     * 详情查询，不存在抛 ValidationException
     */
    public ConfigItemPageResp info(Long id) {
        log.info("配置项详情查询, id={}", id);
        ConfigItem item = mapper.selectById(id);
        if (item == null) {
            log.error("配置项不存在, id={}", id);
            throw ValidationException.of("配置项不存在");
        }
        return ConfigItemPageResp.copy(item);
    }

    /**
     * 新增：键格式与唯一性校验（含已逻辑删除记录）→ 类型校验（默认 STRING）→ 校验链 → 落库 → 历史 → 提交后通知
     */
    @Transactional(rollbackFor = Exception.class)
    public ConfigItemCreateResp create(ConfigItemCreateReq req) {
        log.info("配置项新增, configKey={}", req.getConfigKey());
        String key = requiredKey(req.getConfigKey());
        checkKeyFree(key);
        ConfigItem item = BeanUtil.cp(req, ConfigItem.class);
        item.setConfigKey(key);
        item.setConfigType(resolveType(req.getConfigType(), null));
        item.setNullable(req.getNullable() == null ? NULLABLE_DEFAULT : req.getNullable());
        item.setSort(req.getSort() == null ? SORT_DEFAULT : req.getSort());
        verifyHelper.verify(item, item.getConfigValue());
        try {
            mapper.insert(item);
        } catch (DuplicateKeyException e) {
            log.error("配置项键落库冲突, configKey={}", key, e);
            throw ValidationException.of("配置项已存在: {}", key);
        }
        saveHistory(key, null, item.getConfigValue(), ConfigAction.CREATE);
        registerAfterCommit(() -> {
            configSnapshotHolder.update(key, item.getConfigValue(), ConfigType.of(item.getConfigType()));
            publisher.publishEvent(new ConfigRefreshEvent(Set.of(key)));
        });
        log.info("配置项新增完成, configKey={}, action=CREATE", key);
        return ConfigItemCreateResp.copy(item);
    }

    /**
     * 修改：configKey 不可修改（请求值忽略）；configValue/描述/校验规则整表覆盖（可清空），类型/可空/排序留空保持原值；
     * 以请求 version 做乐观锁；成功后写历史并提交后通知
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(ConfigItemUpdateReq req) {
        log.info("配置项修改, id={}, version={}", req.getId(), req.getVersion());
        ConfigItem item = mapper.selectById(req.getId());
        if (item == null) {
            log.error("配置项不存在, id={}", req.getId());
            throw ValidationException.of("配置项不存在");
        }
        String oldValue = item.getConfigValue();
        ConfigItem form = BeanUtil.cp(req, ConfigItem.class);
        item.setConfigValue(form.getConfigValue());
        item.setDescription(form.getDescription());
        item.setVerifyRegex(form.getVerifyRegex());
        item.setVerifyFun(form.getVerifyFun());
        item.setRemark(form.getRemark());
        item.setConfigType(resolveType(form.getConfigType(), item.getConfigType()));
        item.setNullable(form.getNullable() == null ? item.getNullable() : form.getNullable());
        item.setSort(form.getSort() == null ? item.getSort() : form.getSort());
        item.setVersion(form.getVersion());
        verifyHelper.verify(item, item.getConfigValue());
        if (mapper.updateById(item) < 1) {
            log.error("配置项更新失败, id={}, version={}", req.getId(), req.getVersion());
            throw ValidationException.of("配置已被修改，请刷新后重试");
        }
        saveHistory(item.getConfigKey(), oldValue, item.getConfigValue(), ConfigAction.UPDATE);
        String key = item.getConfigKey();
        registerAfterCommit(() -> {
            configSnapshotHolder.update(key, item.getConfigValue(), ConfigType.of(item.getConfigType()));
            publisher.publishEvent(new ConfigRefreshEvent(Set.of(key)));
        });
        log.info("配置项修改完成, configKey={}, action=UPDATE", key);
    }

    /**
     * 逻辑删除（单条）：删除前取旧值写 DELETE 历史；提交后同步 client 快照
     */
    @Transactional(rollbackFor = Exception.class)
    public void remove(ConfigItemRemoveReq req) {
        log.info("配置项删除, id={}", req.getId());
        ConfigItem item = mapper.selectById(req.getId());
        if (item == null) {
            log.error("配置项不存在, id={}", req.getId());
            throw ValidationException.of("配置项不存在");
        }
        if (mapper.deleteById(req.getId()) < 1) {
            log.error("配置项删除失败, id={}", req.getId());
            throw ValidationException.of("配置项不存在");
        }
        saveHistory(item.getConfigKey(), item.getConfigValue(), null, ConfigAction.DELETE);
        String key = item.getConfigKey();
        registerAfterCommit(() -> {
            configSnapshotHolder.remove(key);
            publisher.publishEvent(new ConfigRefreshEvent(Set.of(key)));
        });
        log.info("配置项删除完成, configKey={}, action=DELETE", key);
    }

    /**
     * 配置键：trim 后非空并匹配格式（字母开头，字母/数字/点号/下划线/中划线，长度 2~128）
     */
    private String requiredKey(String configKey) {
        String key = configKey == null ? "" : configKey.trim();
        if (key.isEmpty()) {
            log.error("配置键为空");
            throw ValidationException.of("配置键不能为空");
        }
        if (!KEY_PATTERN.matcher(key).matches()) {
            log.error("配置键格式非法, configKey={}", key);
            throw ValidationException.of("配置键须以字母开头，仅含字母/数字/点号/下划线/中划线，长度 2~128");
        }
        return key;
    }

    /**
     * 键可用性：已存在（含已逻辑删除记录）视为占用，与 uk_config_key(config_key, deleted) 语义一致
     */
    private void checkKeyFree(String key) {
        if (mapper.selectCountByKey(key) > 0) {
            log.error("配置项已存在, configKey={}", key);
            throw ValidationException.of("配置项已存在: {}", key);
        }
    }

    /**
     * 类型：请求类型经 ConfigType.of 校验；留空时新增默认 STRING、修改保持原值
     */
    private String resolveType(String type, String fallback) {
        if (type == null || type.isBlank()) {
            return fallback == null ? ConfigType.STRING.name() : fallback;
        }
        return ConfigType.of(type).name();
    }

    /**
     * 变更历史同事务写入
     */
    private void saveHistory(String configKey, String oldValue, String newValue, ConfigAction action) {
        ConfigHistory history = new ConfigHistory();
        history.setConfigKey(configKey);
        history.setOldValue(oldValue);
        history.setNewValue(newValue);
        history.setAction(action.name());
        historyMapper.insert(history);
    }

    /**
     * 注册事务提交后回调：快照同步与事件发布延迟到提交后执行，保证 client 读到已提交状态
     */
    private void registerAfterCommit(Runnable action) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }

}
