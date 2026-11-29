package com.wkclz.micro.audit.api;

import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.audit.AuditTestEntity;
import com.wkclz.micro.audit.api.impl.AuditImpl;
import com.wkclz.micro.audit.bean.dto.ChangeLog;
import com.wkclz.micro.audit.bean.dto.ChangeLogItem;
import com.wkclz.micro.audit.bean.entity.MdmChangeLog;
import com.wkclz.micro.audit.service.MdmChangeLogService;
import com.wkclz.mybatis.bean.ColumnQuery;
import com.wkclz.mybatis.service.TableInfoService;
import com.wkclz.redis.helper.RedisIdGenerator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * AuditImpl 单元测试（mock Service/RedisIdGenerator/TableInfoService）：
 * 覆盖 create/modify/delete 全部重载与入参校验、getLogPage 空数据早退与
 * 字段差异对比（相等跳过/新增/修改/删除/字段缺失/无 getter/异常 getter 容错）
 */
@ExtendWith(MockitoExtension.class)
class AuditImplTest {

    @Mock
    private TableInfoService tableInfoService;
    @Mock
    private RedisIdGenerator redisIdGenerator;
    @Mock
    private MdmChangeLogService mdmChangeLogService;

    @InjectMocks
    private AuditImpl auditImpl;

    // ---------- getBatchNo ----------

    @Test
    void getBatchNoShouldDelegateToRedis() {
        when(redisIdGenerator.generateIdWithPrefix("audit_")).thenReturn("audit_001");
        assertEquals("audit_001", auditImpl.getBatchNo());
    }

    // ---------- create ----------

    @Test
    void createShouldRejectInvalidInput() {
        ValidationException ex1 = assertThrows(ValidationException.class, () -> auditImpl.create((MdmChangeLog) null));
        assertEquals("audit create, from can not be null!", ex1.getMessage());

        ValidationException ex2 = assertThrows(ValidationException.class, () -> auditImpl.create(Collections.emptyList()));
        assertEquals("audit create, from can not be empty!", ex2.getMessage());

        ValidationException ex3 = assertThrows(ValidationException.class, () -> auditImpl.create((MdmChangeLog) null, "B1"));
        assertEquals("audit create, to can not be null!", ex3.getMessage());

        ValidationException ex4 = assertThrows(ValidationException.class, () -> auditImpl.create(Collections.emptyList(), "B1"));
        assertEquals("audit create, to can not be empty!", ex4.getMessage());
    }

    @Test
    @SuppressWarnings("unchecked")
    void createSingleShouldGenerateBatchNoAndInitVersion() {
        when(redisIdGenerator.generateIdWithPrefix("audit_")).thenReturn("audit_001");

        MdmChangeLog to = new MdmChangeLog();
        to.setId(1L);
        to.setTableName("t1");
        auditImpl.create(to);

        ArgumentCaptor<List<MdmChangeLog>> captor = ArgumentCaptor.forClass(List.class);
        verify(mdmChangeLogService).insertBatch(captor.capture());
        MdmChangeLog log = captor.getValue().get(0);
        assertEquals("audit_001", log.getBatchNo());
        assertEquals(1L, log.getDataId());
        assertEquals(0, log.getDataVersion());
        assertEquals("mdm_change_log", log.getTableName());
        assertEquals("INSERT", log.getOperateType());
        assertEquals(0, log.getSort());
        assertNotNull(log.getDataTo());
        // dataTo JSON 由 getValues 提取实体自身业务字段
        assertTrue(log.getDataTo().contains("\"tableName\":\"t1\""));
    }

    @Test
    @SuppressWarnings("unchecked")
    void createListShouldUseExplicitBatchNoAndIncreaseVersion() {
        MdmChangeLog toNullVersion = new MdmChangeLog();
        toNullVersion.setId(1L);

        MdmChangeLog toWithVersion = new MdmChangeLog();
        toWithVersion.setId(2L);
        toWithVersion.setVersion(5);

        auditImpl.create(List.of(toNullVersion, toWithVersion), "B1");

        ArgumentCaptor<List<MdmChangeLog>> captor = ArgumentCaptor.forClass(List.class);
        verify(mdmChangeLogService).insertBatch(captor.capture());
        List<MdmChangeLog> logs = captor.getValue();
        assertEquals(2, logs.size());
        assertEquals("B1", logs.get(0).getBatchNo());
        // create 日志 dataVersion 固定为 0；实体版本号在原对象上自增
        assertEquals(0, logs.get(0).getDataVersion());
        assertEquals(0, logs.get(1).getDataVersion());
        assertEquals(6, toWithVersion.getVersion());
    }

    // ---------- modify ----------

    @Test
    void modifyShouldRejectInvalidInput() {
        MdmChangeLog from = new MdmChangeLog();
        MdmChangeLog to = new MdmChangeLog();

        ValidationException ex1 = assertThrows(ValidationException.class, () -> auditImpl.modify(null, to));
        assertEquals("audit modify, from or to can not be null!", ex1.getMessage());
        ValidationException ex2 = assertThrows(ValidationException.class, () -> auditImpl.modify(from, null));
        assertEquals("audit modify, from or to can not be null!", ex2.getMessage());

        ValidationException ex3 = assertThrows(ValidationException.class, () -> auditImpl.modify(Collections.emptyList(), List.of(to)));
        assertEquals("audit modify, from or to can not be null!", ex3.getMessage());
        ValidationException ex4 = assertThrows(ValidationException.class, () -> auditImpl.modify(List.of(from), Collections.emptyList()));
        assertEquals("audit modify, from or to can not be null!", ex4.getMessage());

        ValidationException ex5 = assertThrows(ValidationException.class, () -> auditImpl.modify(null, to, "B1"));
        assertEquals("audit modify, from or to can not be null!", ex5.getMessage());
        ValidationException ex6 = assertThrows(ValidationException.class, () -> auditImpl.modify(from, null, "B1"));
        assertEquals("audit modify, from or to can not be null!", ex6.getMessage());

        ValidationException ex7 = assertThrows(ValidationException.class,
                () -> auditImpl.modify(Collections.emptyList(), List.of(to), "B1"));
        assertEquals("audit modify, from or to can not be null!", ex7.getMessage());
        ValidationException ex8 = assertThrows(ValidationException.class,
                () -> auditImpl.modify(List.of(from), Collections.emptyList(), "B1"));
        assertEquals("audit modify, from or to can not be null!", ex8.getMessage());
    }

    @Test
    void modifyShouldRejectSizeMismatchAndInvalidIds() {
        MdmChangeLog from = new MdmChangeLog();
        from.setId(1L);
        MdmChangeLog to = new MdmChangeLog();
        to.setId(1L);

        ValidationException ex1 = assertThrows(ValidationException.class,
                () -> auditImpl.modify(List.of(from), List.of(to, to), null));
        assertEquals("audit modify, from count must be the same with to count!", ex1.getMessage());

        MdmChangeLog fromNoId = new MdmChangeLog();
        ValidationException ex2 = assertThrows(ValidationException.class,
                () -> auditImpl.modify(List.of(fromNoId), List.of(to), null));
        assertEquals("modify, from can not without id!", ex2.getMessage());

        MdmChangeLog toNoId = new MdmChangeLog();
        ValidationException ex3 = assertThrows(ValidationException.class,
                () -> auditImpl.modify(List.of(from), List.of(toNoId), null));
        assertEquals("modify, to can not without id!", ex3.getMessage());

        MdmChangeLog toOtherId = new MdmChangeLog();
        toOtherId.setId(2L);
        ValidationException ex4 = assertThrows(ValidationException.class,
                () -> auditImpl.modify(List.of(from), List.of(toOtherId), null));
        assertEquals("modify, [from] id is not equals to [to] id!", ex4.getMessage());
    }

    @Test
    @SuppressWarnings("unchecked")
    void modifySingleShouldGenerateBatchNoAndVersionData() {
        when(redisIdGenerator.generateIdWithPrefix("audit_")).thenReturn("audit_002");

        MdmChangeLog from = new MdmChangeLog();
        from.setId(1L);
        from.setVersion(2);
        from.setOperateType("UPDATE");
        MdmChangeLog to = new MdmChangeLog();
        to.setId(1L);

        auditImpl.modify(from, to);

        ArgumentCaptor<List<MdmChangeLog>> captor = ArgumentCaptor.forClass(List.class);
        verify(mdmChangeLogService).insertBatch(captor.capture());
        MdmChangeLog log = captor.getValue().get(0);
        assertEquals("audit_002", log.getBatchNo());
        assertEquals(1L, log.getDataId());
        assertEquals(3, log.getDataVersion());
        assertEquals("UPDATE", log.getOperateType());
        assertNotNull(log.getDataFrom());
        assertNotNull(log.getDataTo());
    }

    @Test
    @SuppressWarnings("unchecked")
    void modifyListShouldUseExplicitBatchNo() {
        MdmChangeLog from = new MdmChangeLog();
        from.setId(1L);
        from.setVersion(2);
        MdmChangeLog to = new MdmChangeLog();
        to.setId(1L);
        to.setVersion(7);

        auditImpl.modify(List.of(from), List.of(to), "B2");

        ArgumentCaptor<List<MdmChangeLog>> captor = ArgumentCaptor.forClass(List.class);
        verify(mdmChangeLogService).insertBatch(captor.capture());
        MdmChangeLog log = captor.getValue().get(0);
        assertEquals("B2", log.getBatchNo());
        // dataVersion 取 from.version + 1；to.version 仅在原对象上自增（7→8）
        assertEquals(3, log.getDataVersion());
        assertEquals(8, to.getVersion());
    }

    // ---------- delete ----------

    @Test
    void deleteShouldRejectInvalidInput() {
        ValidationException ex1 = assertThrows(ValidationException.class, () -> auditImpl.delete((MdmChangeLog) null));
        assertEquals("audit delete, from can not be null!", ex1.getMessage());

        ValidationException ex2 = assertThrows(ValidationException.class, () -> auditImpl.delete(Collections.emptyList()));
        assertEquals("audit delete, from can not be empty!", ex2.getMessage());

        ValidationException ex3 = assertThrows(ValidationException.class, () -> auditImpl.delete((MdmChangeLog) null, "B1"));
        assertEquals("audit delete, from can not be null!", ex3.getMessage());

        ValidationException ex4 = assertThrows(ValidationException.class, () -> auditImpl.delete(Collections.emptyList(), "B1"));
        assertEquals("audit delete, from can not be empty!", ex4.getMessage());
    }

    @Test
    @SuppressWarnings("unchecked")
    void deleteSingleShouldGenerateBatchNo() {
        when(redisIdGenerator.generateIdWithPrefix("audit_")).thenReturn("audit_003");

        MdmChangeLog from = new MdmChangeLog();
        from.setId(1L);
        from.setVersion(4);
        from.setTableName("t1");

        auditImpl.delete(from);

        ArgumentCaptor<List<MdmChangeLog>> captor = ArgumentCaptor.forClass(List.class);
        verify(mdmChangeLogService).insertBatch(captor.capture());
        MdmChangeLog log = captor.getValue().get(0);
        assertEquals("audit_003", log.getBatchNo());
        assertEquals(1L, log.getDataId());
        assertEquals(5, log.getDataVersion());
        assertEquals("DELETE", log.getOperateType());
        assertNotNull(log.getDataFrom());
        assertNull(log.getDataTo());
    }

    @Test
    @SuppressWarnings("unchecked")
    void deleteListShouldUseExplicitBatchNo() {
        MdmChangeLog from = new MdmChangeLog();
        from.setId(1L);
        from.setVersion(4);

        auditImpl.delete(List.of(from), "B3");

        ArgumentCaptor<List<MdmChangeLog>> captor = ArgumentCaptor.forClass(List.class);
        verify(mdmChangeLogService).insertBatch(captor.capture());
        MdmChangeLog log = captor.getValue().get(0);
        assertEquals("B3", log.getBatchNo());
        assertEquals(5, log.getDataVersion());
    }

    // ---------- getLogPage ----------

    @Test
    @SuppressWarnings("unchecked")
    void overloadDelegationShouldCoverAllPaths() {
        when(redisIdGenerator.generateIdWithPrefix("audit_")).thenReturn("audit_x");

        MdmChangeLog to = new MdmChangeLog();
        to.setId(1L);
        MdmChangeLog from = new MdmChangeLog();
        from.setId(1L);
        from.setVersion(2);

        // 集合/单对象 + 批次号 各重载的委托路径（batchNo 为空时走 Redis 生成）
        auditImpl.create(List.of(to));
        auditImpl.create(to, "B1");
        auditImpl.modify(List.of(from), List.of(to));
        auditImpl.modify(from, to, "B2");
        auditImpl.delete(List.of(from));
        auditImpl.delete(from, "B3");

        verify(mdmChangeLogService, org.mockito.Mockito.times(6)).insertBatch(any());
    }

    @Test
    void getLogPageShouldReturnEmptyWhenNoRecords() {
        when(mdmChangeLogService.getChangeLogPage(any(MdmChangeLog.class)))
                .thenReturn(PageData.of(Collections.emptyList(), 0L, 1L, 10L));

        ChangeLog<AuditTestEntity> dto = new ChangeLog<>();
        dto.setClazz(AuditTestEntity.class);
        dto.setBatchNo("B1");
        dto.setDataId(1L);
        dto.setOperateType("UPDATE");
        dto.setCreateBy("admin");
        dto.setTimeFrom(java.time.LocalDateTime.of(2026, 1, 1, 0, 0));
        dto.setTimeTo(java.time.LocalDateTime.of(2026, 12, 31, 0, 0));
        dto.setKeyword("keyword");

        PageData<ChangeLog> page = auditImpl.getLogPage(dto);

        assertNotNull(page);
        assertEquals(0, page.getRecords().size());
        assertEquals(0L, page.getTotal());
    }

    @Test
    void getLogPageShouldBuildDiffItems() {
        // 记录 1：from/to 均存在；记录 2：仅 to 存在（from=null 分支）
        MdmChangeLog record1 = new MdmChangeLog();
        record1.setId(11L);
        record1.setBatchNo("B1");
        record1.setOperateType("UPDATE");
        record1.setDataFrom("{\"id\":1,\"name\":\"n1\",\"legacy\":\"L\",\"changed\":\"C1\",\"removed\":\"R1\"}");
        record1.setDataTo("{\"id\":1,\"name\":\"n1\",\"legacy\":\"L\",\"changed\":\"C2\",\"added\":\"A2\"}");

        MdmChangeLog record2 = new MdmChangeLog();
        record2.setId(12L);
        record2.setOperateType("INSERT");
        record2.setDataTo("{\"id\":1,\"changed\":\"C2\"}");

        // 记录 3：仅 from 存在（to=null 分支），旧值全部生成差异项
        MdmChangeLog record3 = new MdmChangeLog();
        record3.setId(13L);
        record3.setOperateType("DELETE");
        record3.setDataFrom("{\"id\":1,\"name\":\"n3\",\"legacy\":\"L3\"}");

        when(mdmChangeLogService.getChangeLogPage(any(MdmChangeLog.class)))
                .thenReturn(PageData.of(List.of(record1, record2, record3), 3L, 1L, 10L));
        when(tableInfoService.getColumnInfos4Options(any(ColumnQuery.class))).thenReturn(columns());

        ChangeLog<AuditTestEntity> dto = new ChangeLog<>();
        dto.setClazz(AuditTestEntity.class);
        dto.setBatchNo("B1");

        PageData<ChangeLog> page = auditImpl.getLogPage(dto);

        assertEquals(3, page.getRecords().size());

        // 记录 1：changed(C1→C2)/removed(R1→null)/added(null→A2) 生成差异项，
        // name/legacy 相等跳过，blank 双 null 跳过，JSON 解析后 from/to 置空
        ChangeLog<AuditTestEntity> first = page.getRecords().get(0);
        assertNull(first.getDataFrom());
        assertNull(first.getDataTo());
        List<ChangeLogItem> items = first.getItems();
        assertEquals(3, items.size());

        ChangeLogItem changed = item(items, "changed");
        assertEquals("C1", changed.getOldValue());
        assertEquals("C2", changed.getNewValue());
        assertEquals("变更字段", changed.getColumnDesc());

        ChangeLogItem removed = item(items, "removed");
        assertEquals("R1", removed.getOldValue());
        assertNull(removed.getNewValue());

        ChangeLogItem added = item(items, "added");
        assertNull(added.getOldValue());
        assertEquals("A2", added.getNewValue());

        // 记录 2：from=null，仅有值的 changed 生成差异项（oldValue=null）
        ChangeLog<AuditTestEntity> second = page.getRecords().get(1);
        assertEquals(1, second.getItems().size());
        ChangeLogItem secondChanged = second.getItems().get(0);
        assertEquals("changed", secondChanged.getColumnName());
        assertNull(secondChanged.getOldValue());
        assertEquals("C2", secondChanged.getNewValue());

        // 记录 3：to=null，全部旧值生成差异项（newValue=null）
        ChangeLog<AuditTestEntity> third = page.getRecords().get(2);
        assertEquals(2, third.getItems().size());
        ChangeLogItem thirdName = item(third.getItems(), "name");
        assertEquals("n3", thirdName.getOldValue());
        assertNull(thirdName.getNewValue());
        ChangeLogItem thirdLegacy = item(third.getItems(), "legacy");
        assertEquals("L3", thirdLegacy.getOldValue());
        assertNull(thirdLegacy.getNewValue());
    }

    /**
     * 列信息 mock：含下划线列名（验证 underlineToCamel 转换）、无对应字段列（ghost）、
     * 异常 getter 列（boom/getWeird），统一走 AuditImpl 的容错分支
     */
    private List<ColumnQuery> columns() {
        return List.of(column("ghost", "幽灵列"),
                column("name", "名称"),
                column("legacy", "旧值"),
                column("changed", "变更字段"),
                column("added", "新增字段"),
                column("removed", "删除字段"),
                column("blank", "空字段"),
                column("no_getter", "无getter"),
                column("boom", "抛异常"),
                column("weird", "带参getter"));
    }

    private ColumnQuery column(String columnName, String comment) {
        ColumnQuery query = new ColumnQuery();
        query.setColumnName(columnName);
        query.setColumnComment(comment);
        return query;
    }

    private ChangeLogItem item(List<ChangeLogItem> items, String columnName) {
        return items.stream()
                .filter(i -> columnName.equals(i.getColumnName()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("missing item for " + columnName));
    }

}
