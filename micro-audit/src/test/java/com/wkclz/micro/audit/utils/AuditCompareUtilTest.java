package com.wkclz.micro.audit.utils;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.audit.AuditTestEntity;
import com.wkclz.micro.audit.bean.entity.MdmChangeLog;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * AuditCompareUtil 单元测试：表名推导（驼峰转下划线）与值 JSON 提取（含异常 getter 容错）
 */
class AuditCompareUtilTest {

    @Test
    void shouldBeInstantiable() {
        // 全静态工具类，实例化覆盖隐式默认构造器
        assertNotNull(new AuditCompareUtil());
    }

    @Test
    void getTableNameShouldConvertCamelToUnderline() {
        MdmChangeLog entity = new MdmChangeLog();
        assertEquals("mdm_change_log", AuditCompareUtil.getTableName(entity));
        assertEquals("mdm_change_log", AuditCompareUtil.getTableName(MdmChangeLog.class));
        assertEquals("audit_test_entity", AuditCompareUtil.getTableName(AuditTestEntity.class));
    }

    @Test
    void getTableNameShouldRejectNull() {
        ValidationException ex1 = assertThrows(ValidationException.class,
                () -> AuditCompareUtil.getTableName((MdmChangeLog) null));
        assertEquals("getTableName data can not be null", ex1.getMessage());

        ValidationException ex2 = assertThrows(ValidationException.class,
                () -> AuditCompareUtil.getTableName((Class<MdmChangeLog>) null));
        assertEquals("getTableName clazz can not be null", ex2.getMessage());
    }

    @Test
    void getDataValueJsonShouldSerializeAllGetterValues() {
        MdmChangeLog entity = new MdmChangeLog();
        entity.setId(1L);
        entity.setBatchNo("B1");
        entity.setTableName("mdm_change_log");
        entity.setOperateType("UPDATE");

        String json = AuditCompareUtil.getDataValueJson(entity);
        assertTrue(json.contains("\"batchNo\":\"B1\""));
        assertTrue(json.contains("\"tableName\":\"mdm_change_log\""));
        assertTrue(json.contains("\"operateType\":\"UPDATE\""));
    }

    @Test
    void getDataValueJsonShouldTolerateBrokenGetter() {
        // boom getter 抛异常：getValues 捕获并 log.error，不影响其余字段序列化
        AuditTestEntity entity = new AuditTestEntity();
        entity.setName("n1");
        entity.setChanged("C1");

        String json = AuditCompareUtil.getDataValueJson(entity);
        assertTrue(json.contains("\"name\":\"n1\""));
        assertTrue(json.contains("\"changed\":\"C1\""));
    }

    @Test
    void getDataValueJsonShouldRejectNull() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> AuditCompareUtil.getDataValueJson(null));
        assertEquals("compare data can not be null", ex.getMessage());
    }

}
