package com.wkclz.micro.audit.bean;

import com.wkclz.micro.audit.bean.dto.ChangeLog;
import com.wkclz.micro.audit.bean.dto.ChangeLogItem;
import com.wkclz.micro.audit.bean.entity.MdmChangeLog;
import com.wkclz.micro.audit.bean.req.ChangeLogInfoReq;
import com.wkclz.micro.audit.bean.req.ChangeLogPageReq;
import com.wkclz.micro.audit.bean.resp.ChangeLogInfoResp;
import com.wkclz.micro.audit.bean.resp.ChangeLogPageResp;
import com.wkclz.micro.testsupport.CopyCoverageTestSupport;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * bean 包全量覆盖测试：实体手写 copy/copyIfNotNull 由 CopyCoverageTestSupport
 * 断言；ChangeLog.copy(MdmChangeLog) 为单参 Dto 胶水拷贝（工具不匹配）单独覆盖；
 * 其余 Req/Resp/Dto 无手写拷贝方法，由工具安全空遍历 + 实例化检查兜底。
 */
class BeanCopyCoverageTest {

    /**
     * bean 包下全部类（entity/dto/req/resp），供 coverAll 遍历与实例化检查使用
     */
    private static List<Class<?>> allBeanClasses() {
        return List.of(
                MdmChangeLog.class,
                ChangeLog.class,
                ChangeLogItem.class,
                ChangeLogInfoReq.class,
                ChangeLogPageReq.class,
                ChangeLogInfoResp.class,
                ChangeLogPageResp.class
        );
    }

    @Test
    void shouldEnumerateAllBeanClasses() {
        CopyCoverageTestSupport.coverAll(allBeanClasses());
    }

    @Test
    void shouldInstantiateAllBeanClasses() throws Exception {
        for (Class<?> type : allBeanClasses()) {
            var ctor = type.getDeclaredConstructor();
            ctor.setAccessible(true);
            assertNotNull(ctor.newInstance(), type.getSimpleName() + " should be instantiable");
        }
    }

    @Test
    void changeLogCopyShouldCopyAllEntityFields() {
        // 全字段源数据
        MdmChangeLog source = filledChangeLog();
        ChangeLog<MdmChangeLog> copied = ChangeLog.copy(source);
        assertEquals(source.getId(), copied.getId());
        assertEquals(source.getBatchNo(), copied.getBatchNo());
        assertEquals(source.getTableName(), copied.getTableName());
        assertEquals(source.getDataId(), copied.getDataId());
        assertEquals(source.getDataVersion(), copied.getDataVersion());
        assertEquals(source.getOperateType(), copied.getOperateType());
        assertEquals(source.getDataFrom(), copied.getDataFrom());
        assertEquals(source.getDataTo(), copied.getDataTo());
        assertEquals(source.getSort(), copied.getSort());
        assertEquals(source.getCreateBy(), copied.getCreateBy());
        assertEquals(source.getRemark(), copied.getRemark());
        assertEquals(source.getVersion(), copied.getVersion());

        // source 为 null：返回空目标对象
        ChangeLog<MdmChangeLog> empty = ChangeLog.copy(null);
        assertNotNull(empty);
        assertNull(empty.getBatchNo());
    }

    private MdmChangeLog filledChangeLog() {
        MdmChangeLog entity = new MdmChangeLog();
        entity.setId(1L);
        entity.setBatchNo("B1");
        entity.setTableName("mdm_change_log");
        entity.setDataId(100L);
        entity.setDataVersion(2);
        entity.setOperateType("UPDATE");
        entity.setDataFrom("{\"name\":\"from\"}");
        entity.setDataTo("{\"name\":\"to\"}");
        entity.setSort(1);
        entity.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        entity.setCreateBy("admin");
        entity.setUpdateTime(LocalDateTime.of(2026, 1, 2, 0, 0));
        entity.setUpdateBy("ops");
        entity.setRemark("remark");
        entity.setVersion(3);
        return entity;
    }

}
