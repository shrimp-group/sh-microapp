package com.wkclz.micro.flowable.spi;

import cn.hutool.crypto.digest.HMac;
import cn.hutool.crypto.digest.HmacAlgorithm;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.flowable.bean.constant.FlowableConstants;
import com.wkclz.micro.flowable.bean.dto.FlowableNodeTransitionContext;
import com.wkclz.micro.flowable.bean.dto.FlowableProcessEndContext;
import com.wkclz.micro.flowable.bean.entity.FlowableCallbackConfig;
import com.wkclz.micro.flowable.bean.enums.CallbackEventType;
import com.wkclz.micro.flowable.service.FlowableCallbackConfigService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 内置 HTTP 回调 SPI 实现：读 flowable_callback_config 启用配置，按 event_type/节点范围过滤后
 * POST 业务方 REST 接口（body=回调上下文原样 JSON）；secret 非空带 X-Callback-Timestamp/X-Callback-Sign
 * 签名头（HMAC-SHA256，hex 小写）；失败抛业务异常由 FlowableCallbackService 统一降级落
 * flowable_error_log（CALLBACK_ERROR）后继续后续配置组，不影响审批主流程；无启用配置时静默跳过
 */
@Slf4j
@Component
public class FlowableHttpCallbackSpi implements FlowableCallbackSpi {

    /** 连接超时毫秒（一期常量） */
    private static final int CONNECT_TIMEOUT_MILLIS = 5000;

    /** 读取超时毫秒（一期常量） */
    private static final int READ_TIMEOUT_MILLIS = 10000;

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @Resource
    private FlowableCallbackConfigService callbackConfigService;

    @Override
    public void onProcessEnd(FlowableProcessEndContext context) {
        log.info("流程结束 HTTP 回调: procInsId={}, processCode={}, status={}",
                context.getProcInsId(), context.getDesignCode(), context.getStatus());
        List<FlowableCallbackConfig> configs = callbackConfigService.selectEnabledByProcessCode(context.getDesignCode());
        if (configs.isEmpty()) {
            return;
        }
        String body = toJson(context);
        for (FlowableCallbackConfig config : configs) {
            // 节点级配置仅订阅节点流转，流程结束仅推送流程级行
            if (!isScopeMatched(config, null)
                    || !isEventMatched(config.getEventType(), CallbackEventType.PROCESS_END)) {
                continue;
            }
            push(config, body);
        }
    }

    @Override
    public void onNodeTransition(FlowableNodeTransitionContext context) {
        log.info("节点流转 HTTP 回调: procInsId={}, processCode={}, nodeKey={}, action={}",
                context.getProcInsId(), context.getDesignCode(), context.getNodeKey(), context.getAction());
        List<FlowableCallbackConfig> configs = callbackConfigService.selectEnabledByProcessCode(context.getDesignCode());
        if (configs.isEmpty()) {
            return;
        }
        String body = toJson(context);
        String nodeKey = context.getNodeKey();
        for (FlowableCallbackConfig config : configs) {
            if (!isScopeMatched(config, nodeKey)
                    || !isEventMatched(config.getEventType(), CallbackEventType.NODE_TRANSITION)) {
                continue;
            }
            push(config, body);
        }
    }

    /** 组装签名头并推送：secret 非空带签名头，否则不带 */
    private void push(FlowableCallbackConfig config, String body) {
        Map<String, String> headers = new HashMap<>();
        if (StringUtils.isNotBlank(config.getCallbackSecret())) {
            String timestamp = String.valueOf(System.currentTimeMillis());
            headers.put(FlowableConstants.CALLBACK_HEADER_TIMESTAMP, timestamp);
            headers.put(FlowableConstants.CALLBACK_HEADER_SIGN, sign(config.getCallbackSecret(), timestamp, body));
        }
        doPost(config.getCallbackUrl(), headers, body);
    }

    /** 推送范围匹配：流程级行（node_key 为空）恒在范围；节点级行仅 nodeKey 与发生节点一致时在范围（nodeKey 为 null 仅流程级行） */
    private boolean isScopeMatched(FlowableCallbackConfig config, String nodeKey) {
        if (StringUtils.isBlank(config.getNodeKey())) {
            return true;
        }
        return nodeKey != null && nodeKey.equals(config.getNodeKey());
    }

    /** 事件匹配：配置 eventType 为 ALL 或与发生事件一致；非法 eventType 不推送 */
    private boolean isEventMatched(String eventType, CallbackEventType occurred) {
        for (CallbackEventType type : CallbackEventType.values()) {
            if (type.name().equals(eventType)) {
                return type == CallbackEventType.ALL || type == occurred;
            }
        }
        return false;
    }

    /**
     * HTTP POST JSON（包内可见便于测试覆盖）：非 2xx 或请求异常抛业务异常（message 含 URL 与状态/异常摘要），
     * 交由 FlowableCallbackService 降级落 error_log
     */
    void doPost(String url, Map<String, String> headers, String body) {
        try {
            HttpRequest request = HttpRequest.post(url)
                    .setConnectionTimeout(CONNECT_TIMEOUT_MILLIS)
                    .setReadTimeout(READ_TIMEOUT_MILLIS);
            headers.forEach(request::header);
            HttpResponse response = request.body(body, FlowableConstants.CALLBACK_CONTENT_TYPE).execute();
            if (!response.isOk()) {
                log.error("HTTP 回调响应非 2xx: url={}, status={}", url, response.getStatus());
                throw ValidationException.of("HTTP 回调响应非 2xx: url=" + url + ", status=" + response.getStatus());
            }
        } catch (ValidationException e) {
            throw e;
        } catch (Exception e) {
            log.error("HTTP 回调请求失败: url={}", url, e);
            throw ValidationException.of("HTTP 回调请求失败: url=" + url + ", error=" + e.getMessage());
        }
    }

    /** HMAC-SHA256 签名（hex 小写），包内可见便于测试验签 */
    static String sign(String secret, String timestamp, String body) {
        return new HMac(HmacAlgorithm.HmacSHA256, secret.getBytes(StandardCharsets.UTF_8))
                .digestHex(timestamp + "." + body);
    }

    /** 上下文原样序列化为 JSON（包内可见便于测试覆盖序列化失败分支） */
    static String toJson(Object context) {
        try {
            return OBJECT_MAPPER.writeValueAsString(context);
        } catch (JsonProcessingException e) {
            log.error("回调上下文 JSON 序列化失败", e);
            throw ValidationException.of("回调上下文 JSON 序列化失败: " + e.getMessage());
        }
    }
}
