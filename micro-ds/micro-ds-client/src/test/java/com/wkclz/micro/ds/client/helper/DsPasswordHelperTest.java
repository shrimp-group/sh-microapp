package com.wkclz.micro.ds.client.helper;

import com.wkclz.micro.ds.client.config.DsClientConfig;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class DsPasswordHelperTest {

    private DsPasswordHelper helper(String aesKey) {
        DsClientConfig config = new DsClientConfig();
        config.setAesKey(aesKey);
        DsPasswordHelper helper = new DsPasswordHelper();
        ReflectionTestUtils.setField(helper, "dsClientConfig", config);
        return helper;
    }

    @Test
    void shouldRoundTripWithAesKey() {
        DsPasswordHelper helper = helper("1234567890abcdef");
        String encrypted = helper.encrypt("pwd#1");
        assertNotEquals("pwd#1", encrypted);
        assertEquals("pwd#1", helper.decrypt(encrypted));
        // 已配置密钥时，历史明文（非 ENC 格式）原样返回
        assertEquals("plain", helper.decrypt("plain"));
    }

    @Test
    void shouldReturnPlainTextWhenKeyMissing() {
        DsPasswordHelper nullKey = helper(null);
        assertEquals("pwd#1", nullKey.encrypt("pwd#1"));
        assertEquals("pwd#1", nullKey.decrypt("pwd#1"));
        assertEquals("pwd#1", helper(" ").decrypt("pwd#1"));
    }

}
