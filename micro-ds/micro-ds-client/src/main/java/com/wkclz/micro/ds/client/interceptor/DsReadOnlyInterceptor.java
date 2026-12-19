package com.wkclz.micro.ds.client.interceptor;

import com.baomidou.dynamic.datasource.toolkit.DynamicDataSourceContextHolder;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.ds.client.service.DsPoolManager;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.plugin.Interceptor;
import org.apache.ibatis.plugin.Intercepts;
import org.apache.ibatis.plugin.Invocation;
import org.apache.ibatis.plugin.Plugin;
import org.apache.ibatis.plugin.Signature;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.Properties;

/**
 * Description: 只读强制（MyBatis 级）：拦截 Executor.update（INSERT/UPDATE/DELETE），
 * 当前路由 key 对应的池为只读时抛 ValidationException，SQL 不下发；主库不受影响
 * @author wangkaicun
 */
@Slf4j
@Component
@Intercepts({@Signature(type = Executor.class, method = "update", args = {MappedStatement.class, Object.class})})
public class DsReadOnlyInterceptor implements Interceptor {

    /**
     * 延迟获取池注册表：SqlSessionFactory 装配拦截器时池注册表（经 Loader → Mapper）尚未就绪，直接注入会形成循环依赖
     */
    @Resource
    private ObjectProvider<DsPoolManager> poolManagerProvider;

    @Override
    public Object intercept(Invocation invocation) throws Throwable {
        String dsCode = DynamicDataSourceContextHolder.peek();
        if (dsCode != null && poolManagerProvider.getObject().isReadonly(dsCode)) {
            log.error("ds readonly write rejected, code: {}", dsCode);
            throw ValidationException.of("数据源[{}]为只读，禁止写操作", dsCode);
        }
        return invocation.proceed();
    }

    @Override
    public Object plugin(Object target) {
        return Plugin.wrap(target, this);
    }

    @Override
    public void setProperties(Properties properties) {
    }

}
