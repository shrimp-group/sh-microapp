package com.wkclz.micro.ds.client.config;

import com.baomidou.dynamic.datasource.toolkit.DynamicDataSourceContextHolder;
import com.wkclz.micro.ds.client.bean.constant.DsConstants;
import io.micrometer.context.ContextRegistry;
import io.micrometer.context.ThreadLocalAccessor;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Description: 路由栈跨线程传递：注册为 Micrometer ThreadLocalAccessor（key sh.datasource），
 * @Async / Boot task executor 经 ContextPropagatingTaskDecorator 自动快照-恢复-清理，与 IdentityContext 同机制；
 * 自建线程池需业务用 ContextSnapshot.wrap 包装任务（框架既有约定，client 不额外封装）
 * @author wangkaicun
 */
@Slf4j
@Component
public class DsContextAccessor implements ThreadLocalAccessor<List<String>> {

    private final ContextRegistry contextRegistry = ContextRegistry.getInstance();

    /**
     * 注册即生效：同 key 重复注册（应用重启/多次装配）由 ContextRegistry 按替换语义防重
     */
    @PostConstruct
    void register() {
        log.info("ds context accessor registered, key: {}", DsConstants.CONTEXT_PROPAGATION_KEY);
        contextRegistry.registerThreadLocalAccessor(this);
    }

    @PreDestroy
    void unregister() {
        // 多上下文并存（如测试串行启动）时同 key 已被后者顶替，仅当前注册者为自己才注销
        if (contextRegistry.getThreadLocalAccessors().contains(this)) {
            contextRegistry.removeThreadLocalAccessor(DsConstants.CONTEXT_PROPAGATION_KEY);
            log.info("ds context accessor unregistered, key: {}", DsConstants.CONTEXT_PROPAGATION_KEY);
        }
    }

    @Override
    public Object key() {
        return DsConstants.CONTEXT_PROPAGATION_KEY;
    }

    /**
     * 捕获当前路由栈整栈内容（栈顶在前）；空栈返回 null，快照不含该 key（恢复后路由主库）
     */
    @Override
    public List<String> getValue() {
        List<String> stack = captureStack();
        restoreStack(stack);
        return stack.isEmpty() ? null : stack;
    }

    /**
     * 清空当前栈并按快照原顺序压入，恢复后进先出语义；null 视为清空
     */
    @Override
    public void setValue(List<String> stack) {
        reset();
        if (stack != null) {
            restoreStack(stack);
        }
    }

    /**
     * 清空当前栈：异步任务结束后（Scope.close 的 restore()）由 default setValue() 委托调用
     */
    @Override
    public void reset() {
        DynamicDataSourceContextHolder.clear();
    }

    /**
     * 取出当前路由栈整栈内容（栈顶在前），取出后栈为空；主库查询挂起路由与跨线程快照共用
     */
    public static List<String> captureStack() {
        List<String> stack = new ArrayList<>();
        for (String key = DynamicDataSourceContextHolder.peek(); key != null; key = DynamicDataSourceContextHolder.peek()) {
            stack.add(key);
            DynamicDataSourceContextHolder.poll();
        }
        return stack;
    }

    /**
     * 按快照原顺序压回路由栈：列表尾部先压、栈顶最后压，保持后进先出
     */
    public static void restoreStack(List<String> stack) {
        for (int i = stack.size() - 1; i >= 0; i--) {
            DynamicDataSourceContextHolder.push(stack.get(i));
        }
    }

}
