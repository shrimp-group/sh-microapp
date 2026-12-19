package com.wkclz.micro.ds.client.helper;

import com.wkclz.core.exception.CommonException;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.ds.client.bean.dto.DsParam;
import com.wkclz.micro.ds.client.bean.entity.DsSource;
import com.wkclz.micro.ds.client.bean.enums.DsReadonlyEnum;
import com.wkclz.micro.ds.client.bean.enums.DsTypeEnum;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Description: JDBC URL 组装与连接参数 JSON 互转
 * @author wangkaicun
 */
@Slf4j
public final class DsJdbcUrlHelper {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<List<DsParam>> PARAM_LIST = new TypeReference<>() {
    };
    private static final String SESSION_VARIABLES = "sessionVariables";
    private static final String READ_ONLY_SESSION = "transaction_read_only=1";

    private DsJdbcUrlHelper() {
    }

    /**
     * {urlPrefix}host:port/db?k=v&k2=v2（前缀取 DsTypeEnum）；只读 MySQL 数据源追加 sessionVariables=transaction_read_only=1（用户值在前合并）
     */
    public static String buildUrl(DsSource ds) {
        log.info("ds jdbc url build, code: {}", ds.getDsCode());
        try {
            DsTypeEnum dbType = DsTypeEnum.of(ds.getDbType());
            List<DsParam> params = new ArrayList<>(parseParams(ds.getConnectParams()));
            if (dbType == DsTypeEnum.MYSQL && DsReadonlyEnum.READONLY.getCode().equals(ds.getReadonly())) {
                mergeReadOnly(params);
            }
            String query = toQuery(params);
            StringBuilder url = new StringBuilder(dbType.getUrlPrefix())
                .append(ds.getHost()).append(':').append(ds.getPort()).append('/').append(ds.getDatabaseName());
            if (!query.isEmpty()) {
                url.append('?').append(query);
            }
            return url.toString();
        } catch (CommonException e) {
            log.error("ds jdbc url build failed, code: {}", ds.getDsCode());
            throw e;
        }
    }

    /**
     * 连接参数 JSON 数组转列表；空白返回空列表，非法 JSON 抛 ValidationException
     */
    public static List<DsParam> parseParams(String json) {
        if (json == null || json.isBlank()) {
            return new ArrayList<>();
        }
        try {
            List<DsParam> params = MAPPER.readValue(json, PARAM_LIST);
            return params == null ? new ArrayList<>() : new ArrayList<>(params);
        } catch (JacksonException e) {
            log.error("ds connect params parse failed", e);
            throw ValidationException.of("连接参数格式错误");
        }
    }

    /**
     * 连接参数列表转 JSON 数组
     */
    public static String toParamsJson(List<DsParam> params) {
        return MAPPER.writeValueAsString(params == null ? List.of() : params);
    }

    private static void mergeReadOnly(List<DsParam> params) {
        for (DsParam param : params) {
            if (SESSION_VARIABLES.equalsIgnoreCase(param.getKey())) {
                param.setValue(param.getValue() + "," + READ_ONLY_SESSION);
                return;
            }
        }
        params.add(new DsParam(SESSION_VARIABLES, READ_ONLY_SESSION));
    }

    private static String toQuery(List<DsParam> params) {
        Set<String> keys = new HashSet<>();
        StringBuilder query = new StringBuilder();
        for (DsParam param : params) {
            String key = param.getKey();
            if (key == null || key.isBlank()) {
                throw ValidationException.of("连接参数名不能为空");
            }
            if (!keys.add(key)) {
                throw ValidationException.of("连接参数重复: {}", key);
            }
            if (!query.isEmpty()) {
                query.append('&');
            }
            query.append(URLEncoder.encode(key, StandardCharsets.UTF_8))
                .append('=').append(URLEncoder.encode(param.getValue() == null ? "" : param.getValue(), StandardCharsets.UTF_8));
        }
        return query.toString();
    }

}
