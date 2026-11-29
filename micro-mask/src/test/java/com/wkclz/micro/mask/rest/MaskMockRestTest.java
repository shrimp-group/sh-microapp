package com.wkclz.micro.mask.rest;

import com.alibaba.fastjson2.JSONObject;
import com.wkclz.core.base.R;
import com.wkclz.micro.mask.bean.req.MaskRuleTestReq;
import com.wkclz.micro.mask.bean.resp.MaskRuleTestResp;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 脱敏测试 REST 层单元测试：覆盖 JS 脚本 / 正则 / 兜底三种脱敏方式标注与 mock JSON 返回
 */
class MaskMockRestTest {

    private final MaskMockRest rest = new MaskMockRest();

    @Test
    void maskRuleTestShouldUseScriptWhenOnlyScriptPresent() {
        MaskRuleTestReq req = new MaskRuleTestReq();
        req.setMockValue("13812340000");
        req.setMaskRuleScript("function mask(s){return s.substring(0,3)+'****';}");

        R<MaskRuleTestResp> result = rest.maskRuleTest(req);

        assertEquals("138****", result.getData().getMaskValue());
        assertEquals("使用JS脚本进行脱敏！", result.getData().getMaskType());
        assertEquals("13812340000", result.getData().getMockValue());
    }

    @Test
    void maskRuleTestShouldUseRegularWhenRegularPresent() {
        MaskRuleTestReq req = new MaskRuleTestReq();
        req.setMockValue("13812340000");
        req.setMaskRuleRegular("\\d{4}");

        R<MaskRuleTestResp> result = rest.maskRuleTest(req);

        // 命中部分替换为等长 *：1381/2340 两段命中
        assertEquals("********000", result.getData().getMaskValue());
        assertEquals("使用正则表达式进行匹配脱敏！", result.getData().getMaskType());
    }

    @Test
    void maskRuleTestShouldUseDefaultWhenNeitherPresent() {
        MaskRuleTestReq req = new MaskRuleTestReq();
        req.setMockValue("13812340000");

        R<MaskRuleTestResp> result = rest.maskRuleTest(req);

        assertEquals("138****", result.getData().getMaskValue());
        assertEquals("使用兜底规则进行脱敏！", result.getData().getMaskType());
    }

    @Test
    void maskRuleVerifyShouldReturnMockJson() {
        R<JSONObject> result = rest.maskRuleVerify();

        assertNotNull(result.getData());
        assertTrue(result.getData().containsKey("rows"));
        assertEquals(2, result.getData().getJSONArray("rows").size());
    }

}
