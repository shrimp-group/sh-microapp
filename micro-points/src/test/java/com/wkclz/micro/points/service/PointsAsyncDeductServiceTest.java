package com.wkclz.micro.points.service;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.points.bean.entity.PointsConsumeRecord;
import com.wkclz.micro.points.bean.entity.PointsDeductionRecord;
import com.wkclz.micro.points.bean.entity.PointsEarnRecord;
import com.wkclz.micro.points.helper.PointsLockHelper;
import com.wkclz.micro.points.mapper.PointsConsumeRecordMapper;
import com.wkclz.micro.points.mapper.PointsDeductionRecordMapper;
import com.wkclz.micro.points.mapper.PointsEarnRecordMapper;
import com.wkclz.redis.helper.RedisIdGenerator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 积分异步扣减服务单元测试（mock 依赖）
 * 覆盖：异步触发、批量扫描（分页/分组/锁失败/失败隔离）、单条扣减
 * （DONE/PARTIAL/批量指数退避/零可用跳过/中途满足/各乐观锁冲突）
 */
@ExtendWith(MockitoExtension.class)
class PointsAsyncDeductServiceTest {

    @Mock
    private PointsDeductionRecordMapper deductionMapper;
    @Mock
    private PointsEarnRecordMapper earnMapper;
    @Mock
    private PointsConsumeRecordMapper consumeMapper;
    @Mock
    private PointsWalletService walletService;
    @Mock
    private PointsLockHelper lockHelper;
    @Mock
    private TransactionTemplate transactionTemplate;
    @Mock
    private RedisIdGenerator redisIdGenerator;

    @InjectMocks
    private PointsAsyncDeductService deductService;

    @SuppressWarnings("unchecked")
    private void mockTransactionPassThrough() {
        when(transactionTemplate.execute(any())).thenAnswer(
                inv -> ((TransactionCallback<Object>) inv.getArgument(0)).doInTransaction(null));
    }

    private void mockLockRunnablePassThrough() {
        doAnswer(inv -> {
            ((Runnable) inv.getArgument(1)).run();
            return null;
        }).when(lockHelper).executeWithUserLock(anyString(), any(Runnable.class));
    }

    private PointsDeductionRecord task(long id, String userCode, String orderNo, String points, String status) {
        PointsDeductionRecord record = new PointsDeductionRecord();
        record.setId(id);
        record.setTenantCode("T001");
        record.setUserCode(userCode);
        record.setFlowNo("PD" + id);
        record.setOrderNo(orderNo);
        record.setDeductionPoints(points == null ? null : new BigDecimal(points));
        record.setStatus(status);
        record.setVersion(1);
        return record;
    }

    private PointsEarnRecord earn(String flowNo, String available) {
        PointsEarnRecord record = new PointsEarnRecord();
        record.setId(100L);
        record.setTenantCode("T001");
        record.setUserCode("U001");
        record.setFlowNo(flowNo);
        record.setPoints(new BigDecimal(available));
        record.setUsedPoints(BigDecimal.ZERO);
        record.setAvailablePoints(new BigDecimal(available));
        record.setIsUsedUp(0);
        record.setVersion(1);
        return record;
    }

    // ==================== triggerAsyncDeduct ====================

    @Test
    void triggerAsyncDeductShouldIgnoreBlankFlowNo() {
        deductService.triggerAsyncDeduct(null);
        deductService.triggerAsyncDeduct(" ");

        verifyNoInteractions(deductionMapper);
    }

    @Test
    void triggerAsyncDeductShouldProcessPending() {
        PointsDeductionRecord pending = task(1L, "U001", "O1", "10.00", "PENDING");
        when(deductionMapper.selectOneByEntity(any(PointsDeductionRecord.class))).thenReturn(pending);
        mockLockRunnablePassThrough();
        mockTransactionPassThrough();
        when(earnMapper.selectAvailableBatchByExpireTime(anyString(), anyString(), anyInt(), anyInt()))
                .thenReturn(new ArrayList<>());
        when(deductionMapper.updateStatusByVersion(eq(1L), eq("PARTIAL"), eq(1))).thenReturn(1);

        assertDoesNotThrow(() -> deductService.triggerAsyncDeduct("PD1"));

        verify(deductionMapper).updateStatusByVersion(1L, "PARTIAL", 1);
        verify(walletService, never()).releaseFrozen(anyString(), anyString(), any());
    }

    @Test
    void triggerAsyncDeductShouldSwallowException() {
        PointsDeductionRecord pending = task(1L, "U001", "O1", "10.00", "PENDING");
        when(deductionMapper.selectOneByEntity(any(PointsDeductionRecord.class))).thenReturn(pending);
        mockLockRunnablePassThrough();
        when(transactionTemplate.execute(any())).thenThrow(new ValidationException("事务失败"));

        assertDoesNotThrow(() -> deductService.triggerAsyncDeduct("PD1"));
    }

    // ==================== processOnePending ====================

    @Test
    void processOnePendingShouldIgnoreBlankFlowNo() {
        deductService.processOnePending(null);
        deductService.processOnePending(" ");

        verifyNoInteractions(deductionMapper);
    }

    @Test
    void processOnePendingShouldSkipWhenTaskMissing() {
        when(deductionMapper.selectOneByEntity(any(PointsDeductionRecord.class))).thenReturn(null);

        deductService.processOnePending("PD1");

        verify(lockHelper, never()).executeWithUserLock(anyString(), any(Runnable.class));
    }

    @Test
    void processOnePendingShouldSkipWhenNotPending() {
        when(deductionMapper.selectOneByEntity(any(PointsDeductionRecord.class)))
                .thenReturn(task(1L, "U001", "O1", "10.00", "PROCESSED"));

        deductService.processOnePending("PD1");

        verify(transactionTemplate, never()).execute(any());
    }

    @Test
    void processOnePendingShouldDeductDonePath() {
        PointsDeductionRecord pending = task(1L, "U001", "O1", "10.00", "PENDING");
        when(deductionMapper.selectOneByEntity(any(PointsDeductionRecord.class))).thenReturn(pending);
        mockLockRunnablePassThrough();
        mockTransactionPassThrough();
        PointsEarnRecord earn = earn("E1", "10.00");
        when(earnMapper.selectAvailableBatchByExpireTime(anyString(), anyString(), anyInt(), anyInt()))
                .thenReturn(new ArrayList<>(List.of(earn)));
        when(redisIdGenerator.generateIdWithPrefix("PD")).thenReturn("PDA1");
        when(deductionMapper.insert(any(PointsDeductionRecord.class))).thenReturn(1);
        when(earnMapper.updateByIdSelective(any(PointsEarnRecord.class))).thenReturn(1);
        when(deductionMapper.updateStatusByVersion(eq(1L), eq("PROCESSED"), eq(1))).thenReturn(1);
        when(consumeMapper.selectByOrderNo("T001", "O1")).thenReturn(new PointsConsumeRecord());
        when(consumeMapper.updateByIdSelective(any(PointsConsumeRecord.class))).thenReturn(1);

        deductService.processOnePending("PD1");

        assertEquals(0, earn.getAvailablePoints().compareTo(BigDecimal.ZERO));
        assertEquals(1, earn.getIsUsedUp());
        verify(deductionMapper).updateStatusByVersion(1L, "PROCESSED", 1);
        verify(walletService).releaseFrozen("T001", "U001", new BigDecimal("10.00"));
        verify(consumeMapper).updateByIdSelective(any(PointsConsumeRecord.class));
    }

    @Test
    void processOnePendingDoneShouldWarnWhenConsumeMissing() {
        PointsDeductionRecord pending = task(1L, "U001", "O1", "10.00", "PENDING");
        when(deductionMapper.selectOneByEntity(any(PointsDeductionRecord.class))).thenReturn(pending);
        mockLockRunnablePassThrough();
        mockTransactionPassThrough();
        when(earnMapper.selectAvailableBatchByExpireTime(anyString(), anyString(), anyInt(), anyInt()))
                .thenReturn(new ArrayList<>(List.of(earn("E1", "10.00"))));
        when(redisIdGenerator.generateIdWithPrefix("PD")).thenReturn("PDA1");
        when(deductionMapper.insert(any(PointsDeductionRecord.class))).thenReturn(1);
        when(earnMapper.updateByIdSelective(any(PointsEarnRecord.class))).thenReturn(1);
        when(deductionMapper.updateStatusByVersion(eq(1L), eq("PROCESSED"), eq(1))).thenReturn(1);
        when(consumeMapper.selectByOrderNo("T001", "O1")).thenReturn(null);

        deductService.processOnePending("PD1");

        verify(deductionMapper).updateStatusByVersion(1L, "PROCESSED", 1);
        verify(consumeMapper, never()).updateByIdSelective(any());
    }

    @Test
    void processOnePendingDoneShouldFailOnConsumeUpdateConflict() {
        PointsDeductionRecord pending = task(1L, "U001", "O1", "10.00", "PENDING");
        when(deductionMapper.selectOneByEntity(any(PointsDeductionRecord.class))).thenReturn(pending);
        mockLockRunnablePassThrough();
        mockTransactionPassThrough();
        when(earnMapper.selectAvailableBatchByExpireTime(anyString(), anyString(), anyInt(), anyInt()))
                .thenReturn(new ArrayList<>(List.of(earn("E1", "10.00"))));
        when(redisIdGenerator.generateIdWithPrefix("PD")).thenReturn("PDA1");
        when(deductionMapper.insert(any(PointsDeductionRecord.class))).thenReturn(1);
        when(earnMapper.updateByIdSelective(any(PointsEarnRecord.class))).thenReturn(1);
        when(deductionMapper.updateStatusByVersion(eq(1L), eq("PROCESSED"), eq(1))).thenReturn(1);
        when(consumeMapper.selectByOrderNo("T001", "O1")).thenReturn(new PointsConsumeRecord());
        when(consumeMapper.updateByIdSelective(any(PointsConsumeRecord.class))).thenReturn(0);

        ValidationException ex = assertThrows(ValidationException.class,
                () -> deductService.processOnePending("PD1"));

        assertEquals("消费流水状态更新冲突，请重试", ex.getMessage());
    }

    @Test
    void processOnePendingShouldFailOnEarnUpdateConflict() {
        PointsDeductionRecord pending = task(1L, "U001", "O1", "10.00", "PENDING");
        when(deductionMapper.selectOneByEntity(any(PointsDeductionRecord.class))).thenReturn(pending);
        mockLockRunnablePassThrough();
        mockTransactionPassThrough();
        when(earnMapper.selectAvailableBatchByExpireTime(anyString(), anyString(), anyInt(), anyInt()))
                .thenReturn(new ArrayList<>(List.of(earn("E1", "10.00"))));
        when(redisIdGenerator.generateIdWithPrefix("PD")).thenReturn("PDA1");
        when(deductionMapper.insert(any(PointsDeductionRecord.class))).thenReturn(1);
        when(earnMapper.updateByIdSelective(any(PointsEarnRecord.class))).thenReturn(0);

        ValidationException ex = assertThrows(ValidationException.class,
                () -> deductService.processOnePending("PD1"));

        assertEquals("获取流水更新冲突，请重试", ex.getMessage());
    }

    @Test
    void processOnePendingShouldFailOnTaskUpdateConflict() {
        PointsDeductionRecord pending = task(1L, "U001", "O1", "10.00", "PENDING");
        when(deductionMapper.selectOneByEntity(any(PointsDeductionRecord.class))).thenReturn(pending);
        mockLockRunnablePassThrough();
        mockTransactionPassThrough();
        when(earnMapper.selectAvailableBatchByExpireTime(anyString(), anyString(), anyInt(), anyInt()))
                .thenReturn(new ArrayList<>(List.of(earn("E1", "10.00"))));
        when(redisIdGenerator.generateIdWithPrefix("PD")).thenReturn("PDA1");
        when(deductionMapper.insert(any(PointsDeductionRecord.class))).thenReturn(1);
        when(earnMapper.updateByIdSelective(any(PointsEarnRecord.class))).thenReturn(1);
        when(deductionMapper.updateStatusByVersion(eq(1L), eq("PROCESSED"), eq(1))).thenReturn(0);

        ValidationException ex = assertThrows(ValidationException.class,
                () -> deductService.processOnePending("PD1"));

        assertEquals("任务记录状态更新冲突，请重试", ex.getMessage());
    }

    @Test
    void processOnePendingShouldReleaseActualDeductedOnPartial() {
        PointsDeductionRecord pending = task(1L, "U001", "O1", "10.00", "PENDING");
        when(deductionMapper.selectOneByEntity(any(PointsDeductionRecord.class))).thenReturn(pending);
        mockLockRunnablePassThrough();
        mockTransactionPassThrough();
        // 第一批 1 条可用 5，第二批为空 → 累计 5 < 10 → PARTIAL
        when(earnMapper.selectAvailableBatchByExpireTime(anyString(), anyString(), anyInt(), anyInt()))
                .thenReturn(new ArrayList<>(List.of(earn("E1", "5.00"))), new ArrayList<>());
        when(redisIdGenerator.generateIdWithPrefix("PD")).thenReturn("PDA1");
        when(deductionMapper.insert(any(PointsDeductionRecord.class))).thenReturn(1);
        when(earnMapper.updateByIdSelective(any(PointsEarnRecord.class))).thenReturn(1);
        when(deductionMapper.updateStatusByVersion(eq(1L), eq("PARTIAL"), eq(1))).thenReturn(1);

        deductService.processOnePending("PD1");

        verify(deductionMapper).updateStatusByVersion(1L, "PARTIAL", 1);
        verify(walletService).releaseFrozen("T001", "U001", new BigDecimal("5.00"));
    }

    @Test
    void processOnePendingShouldFailOnTaskUpdateConflictPartial() {
        PointsDeductionRecord pending = task(1L, "U001", "O1", "10.00", "PENDING");
        when(deductionMapper.selectOneByEntity(any(PointsDeductionRecord.class))).thenReturn(pending);
        mockLockRunnablePassThrough();
        mockTransactionPassThrough();
        when(earnMapper.selectAvailableBatchByExpireTime(anyString(), anyString(), anyInt(), anyInt()))
                .thenReturn(new ArrayList<>());
        when(deductionMapper.updateStatusByVersion(eq(1L), eq("PARTIAL"), eq(1))).thenReturn(0);

        ValidationException ex = assertThrows(ValidationException.class,
                () -> deductService.processOnePending("PD1"));

        assertEquals("任务记录状态更新冲突，请重试", ex.getMessage());
        verify(walletService, never()).releaseFrozen(anyString(), anyString(), any());
    }

    @Test
    void processOnePendingShouldSkipZeroAvailableEarn() {
        PointsDeductionRecord pending = task(1L, "U001", "O1", "10.00", "PENDING");
        when(deductionMapper.selectOneByEntity(any(PointsDeductionRecord.class))).thenReturn(pending);
        mockLockRunnablePassThrough();
        mockTransactionPassThrough();
        PointsEarnRecord emptyEarn = earn("E0", "0.00");
        PointsEarnRecord goodEarn = earn("E1", "10.00");
        when(earnMapper.selectAvailableBatchByExpireTime(anyString(), anyString(), anyInt(), anyInt()))
                .thenReturn(new ArrayList<>(List.of(emptyEarn, goodEarn)));
        when(redisIdGenerator.generateIdWithPrefix("PD")).thenReturn("PDA1");
        when(deductionMapper.insert(any(PointsDeductionRecord.class))).thenReturn(1);
        when(earnMapper.updateByIdSelective(any(PointsEarnRecord.class))).thenReturn(1);
        when(deductionMapper.updateStatusByVersion(eq(1L), eq("PROCESSED"), eq(1))).thenReturn(1);
        when(consumeMapper.selectByOrderNo("T001", "O1")).thenReturn(new PointsConsumeRecord());
        when(consumeMapper.updateByIdSelective(any(PointsConsumeRecord.class))).thenReturn(1);

        deductService.processOnePending("PD1");

        // 零可用流水被跳过，仅有一条动作记录
        verify(deductionMapper, times(1)).insert(any(PointsDeductionRecord.class));
        verify(deductionMapper).updateStatusByVersion(1L, "PROCESSED", 1);
    }

    @Test
    void processOnePendingShouldBreakMidBatchWhenNeedSatisfied() {
        PointsDeductionRecord pending = task(1L, "U001", "O1", "6.00", "PENDING");
        when(deductionMapper.selectOneByEntity(any(PointsDeductionRecord.class))).thenReturn(pending);
        mockLockRunnablePassThrough();
        mockTransactionPassThrough();
        // 单批 3 条各 2 分，需求 6 → 处理 3 条后中途满足跳出
        when(earnMapper.selectAvailableBatchByExpireTime(anyString(), anyString(), anyInt(), anyInt()))
                .thenReturn(new ArrayList<>(List.of(
                        earn("E1", "2.00"), earn("E2", "2.00"), earn("E3", "2.00"))));
        when(redisIdGenerator.generateIdWithPrefix("PD")).thenReturn("PDA1", "PDA2", "PDA3");
        when(deductionMapper.insert(any(PointsDeductionRecord.class))).thenReturn(1);
        when(earnMapper.updateByIdSelective(any(PointsEarnRecord.class))).thenReturn(1);
        when(deductionMapper.updateStatusByVersion(eq(1L), eq("PROCESSED"), eq(1))).thenReturn(1);
        when(consumeMapper.selectByOrderNo("T001", "O1")).thenReturn(new PointsConsumeRecord());
        when(consumeMapper.updateByIdSelective(any(PointsConsumeRecord.class))).thenReturn(1);

        deductService.processOnePending("PD1");

        verify(deductionMapper, times(3)).insert(any(PointsDeductionRecord.class));
        verify(earnMapper, times(3)).updateByIdSelective(any(PointsEarnRecord.class));
        verify(deductionMapper).updateStatusByVersion(1L, "PROCESSED", 1);
    }

    @Test
    void processOnePendingShouldLoopBatchesWithExponentialBackoff() {
        PointsDeductionRecord pending = task(1L, "U001", "O1", "2000", "PENDING");
        when(deductionMapper.selectOneByEntity(any(PointsDeductionRecord.class))).thenReturn(pending);
        mockLockRunnablePassThrough();
        mockTransactionPassThrough();
        // 每批返回 limit 条可用 1 分的流水（不含已处理偏移语义），累计 2^n-1 ≥ 2000 时结束
        when(earnMapper.selectAvailableBatchByExpireTime(anyString(), anyString(), anyInt(), anyInt()))
                .thenAnswer(inv -> {
                    int limit = inv.getArgument(2);
                    List<PointsEarnRecord> batch = new ArrayList<>(limit);
                    for (int i = 0; i < limit; i++) {
                        batch.add(earn("E" + i, "1"));
                    }
                    return batch;
                });
        when(redisIdGenerator.generateIdWithPrefix("PD")).thenReturn("PDA");
        when(deductionMapper.insert(any(PointsDeductionRecord.class))).thenReturn(1);
        when(earnMapper.updateByIdSelective(any(PointsEarnRecord.class))).thenReturn(1);
        when(deductionMapper.updateStatusByVersion(eq(1L), eq("PROCESSED"), eq(1))).thenReturn(1);
        when(consumeMapper.selectByOrderNo("T001", "O1")).thenReturn(null);

        deductService.processOnePending("PD1");

        // 覆盖 computeBatchSize 全部分支：1 → 2^(n-1) 增长 → 封顶 1024（batchN 达 11 后封顶）
        verify(deductionMapper).updateStatusByVersion(1L, "PROCESSED", 1);
    }

    // ==================== processAllPending ====================

    @Test
    void processAllPendingShouldStopWhenPageEmpty() {
        when(deductionMapper.selectPendingTaskRecords(anyInt(), anyInt())).thenReturn(new ArrayList<>());

        deductService.processAllPending();

        verify(lockHelper, never()).executeWithUserLock(anyString(), any(Runnable.class));
    }

    @Test
    void processAllPendingShouldStopWhenPageNull() {
        when(deductionMapper.selectPendingTaskRecords(anyInt(), anyInt())).thenReturn(null);

        deductService.processAllPending();

        verify(lockHelper, never()).executeWithUserLock(anyString(), any(Runnable.class));
    }

    @Test
    void processAllPendingShouldProcessAndCountFailures() {
        PointsDeductionRecord okTask = task(1L, "U001", "O1", "10.00", "PENDING");
        PointsDeductionRecord badTask = task(2L, "U002", "O2", "10.00", "PENDING");
        when(deductionMapper.selectPendingTaskRecords(anyInt(), anyInt()))
                .thenReturn(new ArrayList<>(List.of(okTask, badTask)), new ArrayList<>());
        mockLockRunnablePassThrough();
        mockTransactionPassThrough();
        when(earnMapper.selectAvailableBatchByExpireTime(anyString(), anyString(), anyInt(), anyInt()))
                .thenReturn(new ArrayList<>());
        when(deductionMapper.updateStatusByVersion(eq(1L), anyString(), eq(1))).thenReturn(1);
        when(deductionMapper.updateStatusByVersion(eq(2L), anyString(), eq(1))).thenReturn(0);

        deductService.processAllPending();

        verify(deductionMapper).updateStatusByVersion(1L, "PARTIAL", 1);
        verify(deductionMapper).updateStatusByVersion(2L, "PARTIAL", 1);
    }

    @Test
    void processAllPendingShouldSkipUserWhenLockFailed() {
        PointsDeductionRecord lockedTask = task(1L, "ULOCK", "O1", "10.00", "PENDING");
        when(deductionMapper.selectPendingTaskRecords(anyInt(), anyInt()))
                .thenReturn(new ArrayList<>(List.of(lockedTask)), new ArrayList<>());
        doThrow(new ValidationException("用户积分操作处理中，请稍后重试"))
                .when(lockHelper).executeWithUserLock(eq("ULOCK"), any(Runnable.class));

        assertDoesNotThrow(() -> deductService.processAllPending());

        verify(transactionTemplate, never()).execute(any());
    }

    @Test
    void processAllPendingShouldPageThroughFullPage() {
        // 首页 200 条非 PENDING（locked 路径二次校验快速跳过），触发翻页；次页为空结束
        List<PointsDeductionRecord> fullPage = new ArrayList<>(200);
        for (int i = 0; i < 200; i++) {
            fullPage.add(task(i + 1L, "U" + (i % 10), "O" + i, "10.00", "PROCESSED"));
        }
        when(deductionMapper.selectPendingTaskRecords(anyInt(), anyInt()))
                .thenReturn(fullPage, new ArrayList<>());
        mockLockRunnablePassThrough();

        deductService.processAllPending();

        verify(deductionMapper).selectPendingTaskRecords(0, 200);
        verify(deductionMapper).selectPendingTaskRecords(200, 200);
        verify(transactionTemplate, never()).execute(any());
    }

}
