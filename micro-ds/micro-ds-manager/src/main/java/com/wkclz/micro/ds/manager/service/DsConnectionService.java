package com.wkclz.micro.ds.manager.service;

import com.alibaba.druid.pool.DruidDataSource;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.ds.client.bean.entity.DsSource;
import com.wkclz.micro.ds.client.bean.enums.DsTypeEnum;
import com.wkclz.micro.ds.client.helper.DsJdbcUrlHelper;
import com.wkclz.micro.ds.client.helper.DsPasswordHelper;
import com.wkclz.micro.ds.manager.bean.req.DsSourceTestReq;
import com.wkclz.micro.ds.manager.bean.resp.DsSourceTestResp;
import com.wkclz.micro.ds.manager.mapper.DsSourceMapper;
import com.wkclz.tool.utils.BeanUtil;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.sql.Connection;

/**
 * Description: 数据源测试连接：以表单内容或已保存配置建临时连接，取一个连接后立即关闭并销毁临时池，
 * 不使用 DataSourceInfo 静态池缓存、不注册路由
 * @author wangkaicun
 */
@Slf4j
@Service
public class DsConnectionService {

    private static final int TIMEOUT_MILLIS = 5000;

    @Resource
    private DsSourceMapper sourceMapper;
    @Resource
    private DsPasswordHelper passwordHelper;

    /**
     * 测试连接：连接失败不抛异常，返回 success=false 与失败原因
     */
    public DsSourceTestResp test(DsSourceTestReq req) {
        log.info("数据源测试连接, id={}, host={}", req.getId(), req.getHost());
        long start = System.currentTimeMillis();
        DsSourceTestResp resp = new DsSourceTestResp();
        try {
            DsSource ds = assemble(req);
            // URL 组装前置：连接参数非法在此失败，不建临时池
            DsJdbcUrlHelper.buildUrl(ds);
            DruidDataSource dataSource = createDataSource(ds);
            try (Connection connection = dataSource.getConnection()) {
                log.info("数据源测试连接成功, costMs={}", System.currentTimeMillis() - start);
            } finally {
                dataSource.close();
            }
            resp.setSuccess(true);
            resp.setMessage("连接成功");
        } catch (Exception e) {
            // 测试连接失败可容忍：记录原因并返回给前端
            log.warn("数据源测试连接失败: {}", e.toString());
            resp.setSuccess(false);
            resp.setMessage(e.getMessage());
        }
        resp.setCostMs(System.currentTimeMillis() - start);
        return resp;
    }

    /**
     * 组装数据源：传 id 时以已保存记录为基础，表单非空字段覆盖（表单密码已填直接使用，为空时取已存密码解密）；
     * 未传 id 时直接使用表单内容
     */
    private DsSource assemble(DsSourceTestReq req) {
        DsSource form = BeanUtil.cp(req, DsSource.class);
        form.setPassword(isBlank(form.getPassword()) ? null : form.getPassword());
        if (req.getId() == null) {
            form.setConnectParams(DsJdbcUrlHelper.toParamsJson(req.getConnectParams()));
            return form;
        }
        DsSource stored = sourceMapper.selectById(req.getId());
        if (stored == null) {
            log.error("数据源不存在, id={}", req.getId());
            throw ValidationException.of("数据源不存在");
        }
        DsSource ds = DsSource.copy(stored, null);
        ds.setPassword(form.getPassword() != null ? form.getPassword() : passwordHelper.decrypt(ds.getPassword()));
        DsSource.copyIfNotNull(form, ds);
        if (req.getConnectParams() != null) {
            ds.setConnectParams(DsJdbcUrlHelper.toParamsJson(req.getConnectParams()));
        }
        return ds;
    }

    /**
     * 临时 Druid 池：连接/读取超时约 5s，初始/最大连接 1；URL 与驱动按 client 规则组装
     */
    DruidDataSource createDataSource(DsSource ds) {
        DruidDataSource dataSource = new DruidDataSource();
        dataSource.setDriverClassName(DsTypeEnum.of(ds.getDbType()).getDriverClassName());
        dataSource.setUrl(DsJdbcUrlHelper.buildUrl(ds));
        dataSource.setUsername(ds.getUsername());
        dataSource.setPassword(ds.getPassword());
        dataSource.setInitialSize(1);
        dataSource.setMinIdle(1);
        dataSource.setMaxActive(1);
        dataSource.setConnectTimeout(TIMEOUT_MILLIS);
        dataSource.setSocketTimeout(TIMEOUT_MILLIS);
        return dataSource;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

}
