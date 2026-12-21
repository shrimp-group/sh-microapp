package com.wkclz.micro.config.manager.bean;

import com.wkclz.micro.config.manager.bean.entity.ConfigHistory;
import com.wkclz.micro.config.manager.bean.entity.ConfigItem;
import com.wkclz.micro.config.manager.bean.req.ConfigHistoryPageReq;
import com.wkclz.micro.config.manager.bean.req.ConfigItemCreateReq;
import com.wkclz.micro.config.manager.bean.req.ConfigItemPageReq;
import com.wkclz.micro.config.manager.bean.req.ConfigItemRemoveReq;
import com.wkclz.micro.config.manager.bean.req.ConfigItemUpdateReq;
import com.wkclz.micro.config.manager.bean.resp.ConfigHistoryPageResp;
import com.wkclz.micro.config.manager.bean.resp.ConfigItemCreateResp;
import com.wkclz.micro.config.manager.bean.resp.ConfigItemPageResp;
import com.wkclz.micro.testsupport.CopyCoverageTestSupport;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * bean 包拷贝方法覆盖测试：Req/Resp 无手写同类型 copy/copyIfNotNull，由 coverAll 遍历与实例化检查兜底；
 * Resp 的 copy(source) 胶水方法显式断言
 */
class BeanCopyCoverageTest {

    @Test
    void shouldEnumerateAndInstantiateAllBeanClasses() throws Exception {
        List<Class<?>> beanClasses = List.of(
            ConfigItem.class,
            ConfigHistory.class,
            ConfigItemPageReq.class,
            ConfigItemCreateReq.class,
            ConfigItemUpdateReq.class,
            ConfigItemRemoveReq.class,
            ConfigHistoryPageReq.class,
            ConfigItemPageResp.class,
            ConfigItemCreateResp.class,
            ConfigHistoryPageResp.class
        );
        CopyCoverageTestSupport.coverAll(beanClasses);
        for (Class<?> type : beanClasses) {
            var ctor = type.getDeclaredConstructor();
            ctor.setAccessible(true);
            assertNotNull(ctor.newInstance(), type.getSimpleName() + " should be instantiable");
        }
    }

    @Test
    void itemPageRespCopyShouldCopyEntityFields() {
        ConfigItem item = new ConfigItem();
        item.setId(1L);
        item.setConfigKey("greeting.name");
        item.setConfigValue("hello");
        item.setConfigType("STRING");
        item.setNullable(1);
        item.setVerifyRegex("^[a-z]+$");
        item.setVerifyFun("#value.length() > 0");
        item.setSort(2);
        item.setRemark("r");
        item.setVersion(3);
        LocalDateTime updateTime = LocalDateTime.of(2026, 12, 20, 10, 0);
        item.setUpdateTime(updateTime);

        ConfigItemPageResp resp = ConfigItemPageResp.copy(item);

        assertEquals(1L, resp.getId());
        assertEquals("greeting.name", resp.getConfigKey());
        assertEquals("hello", resp.getConfigValue());
        assertEquals("STRING", resp.getConfigType());
        assertEquals(1, resp.getNullable());
        assertEquals("^[a-z]+$", resp.getVerifyRegex());
        assertEquals("#value.length() > 0", resp.getVerifyFun());
        assertEquals(2, resp.getSort());
        assertEquals("r", resp.getRemark());
        assertEquals(3, resp.getVersion());
        assertEquals(updateTime, resp.getUpdateTime());
    }

    @Test
    void itemCreateRespCopyShouldCopyIdAndKey() {
        ConfigItem item = new ConfigItem();
        item.setId(7L);
        item.setConfigKey("greeting.name");

        ConfigItemCreateResp resp = ConfigItemCreateResp.copy(item);

        assertEquals(7L, resp.getId());
        assertEquals("greeting.name", resp.getConfigKey());
    }

    @Test
    void historyPageRespCopyShouldCopyEntityFields() {
        ConfigHistory history = new ConfigHistory();
        history.setId(9L);
        history.setConfigKey("greeting.name");
        history.setOldValue("old");
        history.setNewValue("new");
        history.setAction("UPDATE");
        history.setCreateBy("wangkaicun");
        LocalDateTime createTime = LocalDateTime.of(2026, 12, 20, 10, 0);
        history.setCreateTime(createTime);

        ConfigHistoryPageResp resp = ConfigHistoryPageResp.copy(history);

        assertEquals(9L, resp.getId());
        assertEquals("greeting.name", resp.getConfigKey());
        assertEquals("old", resp.getOldValue());
        assertEquals("new", resp.getNewValue());
        assertEquals("UPDATE", resp.getAction());
        assertEquals("wangkaicun", resp.getCreateBy());
        assertEquals(createTime, resp.getCreateTime());
    }

}
