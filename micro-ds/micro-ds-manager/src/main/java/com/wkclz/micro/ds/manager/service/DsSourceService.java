package com.wkclz.micro.ds.manager.service;

import com.baomidou.dynamic.datasource.DynamicRoutingDataSource;
import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.ds.client.api.DsApi;
import com.wkclz.micro.ds.client.bean.entity.DsSource;
import com.wkclz.micro.ds.client.bean.enums.DsReadonlyEnum;
import com.wkclz.micro.ds.client.bean.enums.DsStatusEnum;
import com.wkclz.micro.ds.client.bean.enums.DsTypeEnum;
import com.wkclz.micro.ds.client.helper.DsJdbcUrlHelper;
import com.wkclz.micro.ds.client.helper.DsPasswordHelper;
import com.wkclz.micro.ds.manager.bean.req.DsSourceCreateReq;
import com.wkclz.micro.ds.manager.bean.req.DsSourceInfoReq;
import com.wkclz.micro.ds.manager.bean.req.DsSourcePageReq;
import com.wkclz.micro.ds.manager.bean.req.DsSourceRemoveReq;
import com.wkclz.micro.ds.manager.bean.req.DsSourceUpdateReq;
import com.wkclz.micro.ds.manager.bean.resp.DsSourceCreateResp;
import com.wkclz.micro.ds.manager.bean.resp.DsSourceOptionResp;
import com.wkclz.micro.ds.manager.bean.resp.DsSourcePageResp;
import com.wkclz.micro.ds.manager.bean.resp.DsSourceResp;
import com.wkclz.micro.ds.manager.config.DsManagerConfig;
import com.wkclz.micro.ds.manager.helper.DsCodeHelper;
import com.wkclz.micro.ds.manager.mapper.DsSourceMapper;
import com.wkclz.mybatis.helper.PageQuery;
import com.wkclz.mybatis.service.BaseService;
import com.wkclz.tool.utils.BeanUtil;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Description: 数据源维护服务（分页/详情/新增/修改/删除/选项），变更后调用 client 刷新活跃池
 * @author wangkaicun
 */
@Slf4j
@Service
public class DsSourceService extends BaseService<DsSource, DsSourceMapper> {

    private static final int MAX_CODE_RETRY = 5;
    private static final int PORT_MIN = 1;
    private static final int PORT_MAX = 65535;

    @Resource
    private DsApi dsApi;
    @Resource
    private DsPasswordHelper passwordHelper;
    @Resource
    private DsManagerConfig dsManagerConfig;
    @Resource
    private DynamicRoutingDataSource routingDataSource;

    /**
     * 分页查询，记录附带连接参数列表、JDBC URL、是否已设置密码与 pooled 状态，不返回密码
     */
    public PageData<DsSourcePageResp> page(DsSourcePageReq req) {
        log.info("数据源分页查询, req={}", req);
        PageData<DsSource> page = PageQuery.page(req, r -> mapper.selectPageList(r.getKeyword(), r.getStatus(), r.getReadonly()));
        List<DsSourcePageResp> records = page.getRecords().stream().map(ds -> {
            DsSourcePageResp resp = fill(ds, DsSourcePageResp.copy(ds));
            resp.setPooled(dsApi.pooled(ds.getDsCode()));
            return resp;
        }).toList();
        return PageData.convert(page, records);
    }

    public DsSourceResp info(DsSourceInfoReq req) {
        log.info("数据源详情查询, id={}", req.getId());
        DsSource ds = mapper.selectById(req.getId());
        if (ds == null) {
            log.error("数据源不存在, id={}", req.getId());
            throw ValidationException.of("数据源不存在");
        }
        return fill(ds, DsSourceResp.copy(ds));
    }

    /**
     * 启用中的数据源选项，委托 client
     */
    public List<DsSourceOptionResp> options() {
        log.info("数据源选项查询");
        return dsApi.options().stream().map(DsSourceOptionResp::copy).toList();
    }

    /**
     * 新增：编码留空自动生成，密码加密落库；新增不建池，首次使用时建池
     */
    @Transactional(rollbackFor = Exception.class)
    public DsSourceCreateResp create(DsSourceCreateReq req) {
        log.info("数据源新增, dsCode={}, dsName={}", req.getDsCode(), req.getDsName());
        DsSource ds = BeanUtil.cp(req, DsSource.class);
        ds.setDsCode(resolveCode(req.getDsCode()));
        ds.setDbType(ds.getDbType() == null ? DsTypeEnum.MYSQL.name() : ds.getDbType().trim());
        ds.setReadonly(ds.getReadonly() == null ? DsReadonlyEnum.READONLY.getCode() : ds.getReadonly());
        ds.setStatus(ds.getStatus() == null ? DsStatusEnum.ENABLE.getCode() : ds.getStatus());
        ds.setPassword(required(ds.getPassword(), "密码"));
        validateConnection(ds);
        ds.setConnectParams(DsJdbcUrlHelper.toParamsJson(req.getConnectParams()));
        DsJdbcUrlHelper.buildUrl(ds);
        ds.setPassword(passwordHelper.encrypt(ds.getPassword()));
        try {
            mapper.insert(ds);
        } catch (DuplicateKeyException e) {
            log.error("数据源编码落库冲突, dsCode={}", ds.getDsCode(), e);
            throw ValidationException.of("数据源编码已存在: {}", ds.getDsCode());
        }
        // 新增不建池也不刷新：活跃池注册表不含新编码，首次 use 时才建池
        log.info("数据源新增完成, id={}, dsCode={}", ds.getId(), ds.getDsCode());
        return DsSourceCreateResp.copy(ds);
    }

    /**
     * 修改：以库中记录为基础覆盖表单字段（编码不可修改），密码留空保持原值；成功后刷新活跃池
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(DsSourceUpdateReq req) {
        log.info("数据源修改, id={}, version={}", req.getId(), req.getVersion());
        DsSource ds = mapper.selectById(req.getId());
        if (ds == null) {
            log.error("数据源不存在, id={}", req.getId());
            throw ValidationException.of("数据源不存在");
        }
        DsSource form = BeanUtil.cp(req, DsSource.class);
        form.setPassword(isBlank(form.getPassword()) ? null : form.getPassword());
        ds = DsSource.copyIfNotNull(form, DsSource.copy(ds, null));
        validateConnection(ds);
        ds.setConnectParams(DsJdbcUrlHelper.toParamsJson(req.getConnectParams()));
        DsJdbcUrlHelper.buildUrl(ds);
        if (form.getPassword() != null) {
            ds.setPassword(passwordHelper.encrypt(form.getPassword()));
        }
        if (mapper.updateById(ds) < 1) {
            log.error("数据源更新失败, id={}", req.getId());
            throw ValidationException.of("数据不存在或已不是最新的！");
        }
        dsApi.refresh(ds.getDsCode());
        log.info("数据源修改完成, dsCode={}", ds.getDsCode());
    }

    /**
     * 逻辑删除（id 或 ids），删除后逐个刷新活跃池
     */
    @Transactional(rollbackFor = Exception.class)
    public int remove(DsSourceRemoveReq req) {
        log.info("数据源删除, req={}", req);
        List<Long> ids = req.getAllIds();
        if (ids.isEmpty()) {
            log.error("删除参数缺失");
            throw ValidationException.of("id 或 ids 必须填写其中一个");
        }
        List<DsSource> list = mapper.selectByIds(ids);
        int rows = mapper.deleteByIds(ids);
        if (rows > 0) {
            for (DsSource ds : list) {
                dsApi.refresh(ds.getDsCode());
            }
        }
        log.info("数据源删除完成, rows={}", rows);
        return rows;
    }

    /**
     * 回填连接参数列表、JDBC URL 与密码标记
     */
    private <T extends DsSourceResp> T fill(DsSource ds, T resp) {
        resp.setConnectParams(DsJdbcUrlHelper.parseParams(ds.getConnectParams()));
        resp.setJdbcUrl(DsJdbcUrlHelper.buildUrl(ds));
        resp.setHasPassword(!isBlank(ds.getPassword()));
        return resp;
    }

    /**
     * 编码：trim 后非空则校验格式与唯一性；为空则按 codePrefix + 6 位随机码生成，冲突重试最多 5 次
     */
    private String resolveCode(String dsCode) {
        String code = dsCode == null ? "" : dsCode.trim();
        if (!code.isEmpty()) {
            if (!DsCodeHelper.isValidFormat(code)) {
                log.error("数据源编码格式非法, dsCode={}", code);
                throw ValidationException.of("数据源编码须以字母开头，仅含字母/数字/下划线/中划线，长度 2~64");
            }
            if (!codeFree(code)) {
                log.error("数据源编码已存在, dsCode={}", code);
                throw ValidationException.of("数据源编码已存在: {}", code);
            }
            return code;
        }
        for (int retry = 0; retry < MAX_CODE_RETRY; retry++) {
            code = dsManagerConfig.getCodePrefix() + DsCodeHelper.randomCode();
            if (codeFree(code)) {
                return code;
            }
            log.warn("数据源编码冲突重试, code={}", code);
        }
        log.error("数据源编码生成冲突次数过多");
        throw ValidationException.of("数据源编码生成冲突次数过多，请稍后重试");
    }

    /**
     * 编码可用性：与主库路由 key 冲突直接拒绝（与 client DsPoolManager 建池规则一致），已存在（含已删除）视为占用
     */
    private boolean codeFree(String code) {
        if (routingDataSource.getDataSources().containsKey(code)) {
            log.error("数据源编码与主库编码冲突, code={}", code);
            throw ValidationException.of("数据源编码[{}]与主库编码冲突", code);
        }
        return mapper.selectCountByCode(code) == 0;
    }

    /**
     * 连接信息校验：名称/主机/数据库名/用户名必填（trim 后落库），端口 1~65535
     */
    private void validateConnection(DsSource ds) {
        ds.setDsName(required(ds.getDsName(), "数据源名称"));
        ds.setHost(required(ds.getHost(), "主机地址"));
        ds.setDatabaseName(required(ds.getDatabaseName(), "数据库名"));
        ds.setUsername(required(ds.getUsername(), "用户名"));
        if (ds.getPort() == null || ds.getPort() < PORT_MIN || ds.getPort() > PORT_MAX) {
            log.error("端口非法, port={}", ds.getPort());
            throw ValidationException.of("端口必须在 {}~{} 之间", PORT_MIN, PORT_MAX);
        }
    }

    private String required(String value, String label) {
        if (isBlank(value)) {
            log.error("必填项为空, field={}", label);
            throw ValidationException.of("{}不能为空", label);
        }
        return value.trim();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

}
