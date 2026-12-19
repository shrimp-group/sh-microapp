package com.wkclz.micro.ds.client.api;

import com.baomidou.dynamic.datasource.toolkit.DynamicDataSourceContextHolder;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.ds.client.bean.dto.DsOptionDto;
import com.wkclz.micro.ds.client.service.DsPoolEntry;
import com.wkclz.micro.ds.client.service.DsPoolManager;
import com.wkclz.micro.ds.client.service.DsSourceLoader;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.function.Supplier;

/**
 * Description: 唯一路由入口。校验编码 → 事务检查 → 获取池引用 → 压栈执行 action → 弹栈并释放引用；
 * 数据源无效一律抛异常，绝不回退主库
 * @author wangkaicun
 */
@Slf4j
@Component
public class DsApi {

    @Resource
    private DsPoolManager poolManager;
    @Resource
    private DsSourceLoader sourceLoader;

    /**
     * 在指定数据源上执行有返回值的操作，action 在调用线程同步执行
     */
    public <T> T use(String dsCode, Supplier<T> action) {
        log.info("ds use, code: {}", dsCode);
        checkSwitch(dsCode);
        DsPoolEntry entry = poolManager.acquire(dsCode);
        DynamicDataSourceContextHolder.push(dsCode);
        try {
            return action.get();
        } catch (RuntimeException e) {
            log.error("ds use failed, code: {}", dsCode, e);
            throw e;
        } finally {
            DynamicDataSourceContextHolder.poll();
            poolManager.release(entry);
        }
    }

    /**
     * 在指定数据源上执行无返回值的操作
     */
    public void use(String dsCode, Runnable action) {
        use(dsCode, () -> {
            action.run();
            return null;
        });
    }

    /**
     * 数据源信息变更后调用：标记活跃池失效，引用归零即销毁，下次使用按最新信息重建
     */
    public void refresh(String dsCode) {
        poolManager.refresh(dsCode);
    }

    /**
     * 启用中的数据源选项（dsCode/dsName/readonly）
     */
    public List<DsOptionDto> options() {
        log.info("ds options");
        return sourceLoader.loadEnabled().stream().map(DsOptionDto::copy).toList();
    }

    public boolean pooled(String dsCode) {
        return poolManager.pooled(dsCode);
    }

    /**
     * 编码为空直接拒绝；事务已开启且当前数据源与目标不同则拒绝，杜绝事务内切换静默写主库
     */
    private void checkSwitch(String dsCode) {
        String current = DynamicDataSourceContextHolder.peek();
        if (dsCode == null || dsCode.isBlank()) {
            log.error("ds use rejected, blank code");
            throw ValidationException.of("数据源编码不能为空");
        }
        if (TransactionSynchronizationManager.isActualTransactionActive() && !dsCode.equals(current)) {
            log.error("ds use rejected, switch in transaction: {} -> {}", current, dsCode);
            throw ValidationException.of("事务内禁止切换数据源: {} -> {}", current, dsCode);
        }
    }

}
