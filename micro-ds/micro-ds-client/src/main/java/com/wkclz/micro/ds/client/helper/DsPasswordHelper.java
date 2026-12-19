package com.wkclz.micro.ds.client.helper;

import com.wkclz.micro.ds.client.config.DsClientConfig;
import com.wkclz.spring.config.ConfigCryptoHelper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Description: 数据源密码加解密（AES-GCM，密文 ENC(...) 格式）；未配置 micro-ds.aes-key 时按明文原样处理
 * @author wangkaicun
 */
@Slf4j
@Component
public class DsPasswordHelper {

    @Resource
    private DsClientConfig dsClientConfig;

    /**
     * 密钥缺失仅告警一次
     */
    private boolean keyMissingWarned;

    public String encrypt(String password) {
        return apply(password, true);
    }

    /**
     * 非 ENC(...) 格式的历史明文在已配置密钥时同样原样返回
     */
    public String decrypt(String password) {
        return apply(password, false);
    }

    private String apply(String password, boolean encrypt) {
        String aesKey = dsClientConfig.getAesKey();
        if (aesKey == null || aesKey.isBlank()) {
            if (!keyMissingWarned) {
                keyMissingWarned = true;
                log.warn("micro-ds.aes-key 未配置，数据源密码按明文处理");
            }
            return password;
        }
        return encrypt ? ConfigCryptoHelper.encrypt(password, aesKey) : ConfigCryptoHelper.decrypt(password, aesKey);
    }

}
