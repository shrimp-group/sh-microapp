package com.wkclz.micro.ds.client.helper;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.ds.client.bean.dto.DsParam;
import com.wkclz.micro.ds.client.bean.entity.DsSource;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DsJdbcUrlHelperTest {

    private DsSource ds(String dbType, Integer readonly, String connectParams) {
        DsSource ds = new DsSource();
        ds.setDsCode("order_db");
        ds.setDbType(dbType);
        ds.setReadonly(readonly);
        ds.setHost("h");
        ds.setPort(3306);
        ds.setDatabaseName("order");
        ds.setConnectParams(connectParams);
        return ds;
    }

    @Test
    void buildUrlShouldAppendParamsInOrderWithEncoding() {
        String url = DsJdbcUrlHelper.buildUrl(ds("MYSQL", 0,
            "[{\"key\":\"useSSL\",\"value\":\"false\"},{\"key\":\"serverTimezone\",\"value\":\"Asia/Shanghai\"}]"));
        assertEquals("jdbc:mysql://h:3306/order?useSSL=false&serverTimezone=Asia%2FShanghai", url);
    }

    @Test
    void buildUrlShouldReturnBareUrlWithoutParams() {
        assertEquals("jdbc:mysql://h:3306/order", DsJdbcUrlHelper.buildUrl(ds("MYSQL", 0, null)));
        assertEquals("jdbc:mysql://h:3306/order", DsJdbcUrlHelper.buildUrl(ds("MYSQL", 0, "[]")));
        assertEquals("jdbc:mysql://h:3306/order?useSSL=", DsJdbcUrlHelper.buildUrl(ds("MYSQL", 0,
            toParamsJson(List.of(new DsParam("useSSL", null))))));
    }

    @Test
    void buildUrlShouldInjectReadOnlySessionForMysql() {
        assertEquals("jdbc:mysql://h:3306/order?sessionVariables=transaction_read_only%3D1",
            DsJdbcUrlHelper.buildUrl(ds("MYSQL", 1, "[]")));
        assertEquals("jdbc:mysql://h:3306/order?useSSL=false&sessionVariables=transaction_read_only%3D1",
            DsJdbcUrlHelper.buildUrl(ds("MYSQL", 1, "[{\"key\":\"useSSL\",\"value\":\"false\"}]")));
        assertEquals("jdbc:mysql://h:3306/order?SessionVariables=a%3D1%2Ctransaction_read_only%3D1",
            DsJdbcUrlHelper.buildUrl(ds("mysql", 1, toParamsJson(List.of(new DsParam("SessionVariables", "a=1"))))));
    }

    @Test
    void buildUrlShouldSkipReadOnlySessionWhenWritable() {
        assertEquals("jdbc:mysql://h:3306/order", DsJdbcUrlHelper.buildUrl(ds("MYSQL", 0, "[]")));
        assertEquals("jdbc:mysql://h:3306/order", DsJdbcUrlHelper.buildUrl(ds("mysql", 0, "[]")));
    }

    @Test
    void buildUrlShouldRejectUnsupportedDbType() {
        Exception e = assertThrows(ValidationException.class, () -> DsJdbcUrlHelper.buildUrl(ds("ORACLE", 1, "[]")));
        assertEquals("不支持的数据库类型: ORACLE", e.getMessage());
        assertThrows(ValidationException.class, () -> DsJdbcUrlHelper.buildUrl(ds(null, 0, "[]")));
    }

    @Test
    void buildUrlShouldRejectDuplicateOrBlankKey() {
        String duplicate = toParamsJson(List.of(new DsParam("a", "1"), new DsParam("a", "2")));
        Exception e = assertThrows(ValidationException.class, () -> DsJdbcUrlHelper.buildUrl(ds("MYSQL", 0, duplicate)));
        assertEquals("连接参数重复: a", e.getMessage());

        String blank = toParamsJson(List.of(new DsParam(" ", "1")));
        assertThrows(ValidationException.class, () -> DsJdbcUrlHelper.buildUrl(ds("MYSQL", 0, blank)));
    }

    @Test
    void buildUrlShouldRejectInvalidJson() {
        assertThrows(ValidationException.class, () -> DsJdbcUrlHelper.buildUrl(ds("MYSQL", 0, "not json")));
        assertThrows(ValidationException.class, () -> DsJdbcUrlHelper.buildUrl(ds("MYSQL", 0, "{\"key\":\"a\"}")));
    }

    @Test
    void parseParamsShouldHandleBlankAndValidJson() {
        assertTrue(DsJdbcUrlHelper.parseParams(null).isEmpty());
        assertTrue(DsJdbcUrlHelper.parseParams("  ").isEmpty());
        assertTrue(DsJdbcUrlHelper.parseParams("null").isEmpty());

        List<DsParam> params = DsJdbcUrlHelper.parseParams("[{\"key\":\"a\",\"value\":\"1\"},{\"key\":\"b\",\"value\":\"2\"}]");
        assertEquals(2, params.size());
        assertEquals("a", params.get(0).getKey());
        assertEquals("2", params.get(1).getValue());
    }

    @Test
    void toParamsJsonShouldSerializeList() {
        assertEquals("[]", DsJdbcUrlHelper.toParamsJson(null));
        assertEquals("[]", DsJdbcUrlHelper.toParamsJson(List.of()));
        assertEquals("[{\"key\":\"a\",\"value\":\"1\"},{\"key\":\"b\",\"value\":\"2\"}]",
            toParamsJson(Arrays.asList(new DsParam("a", "1"), new DsParam("b", "2"))));
    }

    private static String toParamsJson(List<DsParam> params) {
        return DsJdbcUrlHelper.toParamsJson(params);
    }

}
