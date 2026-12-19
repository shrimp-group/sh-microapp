package com.wkclz.micro.ds.client.config;

import com.wkclz.micro.ds.client.bean.constant.DsConstants;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.EnvironmentAware;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.Environment;
import org.springframework.core.env.PropertySource;
import org.springframework.stereotype.Component;

/**
 * Description: micro-ds.aes-key 来源约束：约定仅经环境变量注入，装配时检测到其他来源输出告警（不阻断运行）
 * @author wangkaicun
 */
@Slf4j
@Component
public class DsAesKeySourceChecker implements EnvironmentAware {

    private ConfigurableEnvironment environment;

    @Override
    public void setEnvironment(Environment environment) {
        this.environment = (ConfigurableEnvironment) environment;
    }

    @PostConstruct
    void checkAesKeySource() {
        String warning = resolveWarning();
        if (warning != null) {
            log.warn(warning);
        }
    }

    /**
     * 解析密钥实际来源：按属性源优先级取首个包含该键的源（跳过 Boot 附加的 configurationProperties 适配源，
     * 该合成源对任意已配置键均报告命中，不能作为实际来源）；环境变量来源或未配置返回 null，其余来源返回告警文案
     */
    String resolveWarning() {
        for (PropertySource<?> source : environment.getPropertySources()) {
            if (DsConstants.CONFIGURATION_PROPERTIES_SOURCE.equals(source.getName())) {
                continue;
            }
            if (!source.containsProperty(DsConstants.AES_KEY_PROPERTY)) {
                continue;
            }
            if (DsConstants.SYSTEM_ENVIRONMENT_SOURCE.equals(source.getName())) {
                return null;
            }
            return DsConstants.AES_KEY_PROPERTY + " 来源于属性源[" + source.getName()
                + "]，约定仅经环境变量注入，请调整以避免配置文件明文口令";
        }
        return null;
    }

}
