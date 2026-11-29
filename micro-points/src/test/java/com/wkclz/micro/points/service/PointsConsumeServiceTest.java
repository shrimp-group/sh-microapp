package com.wkclz.micro.points.service;

import com.alibaba.fastjson2.JSON;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.micro.points.bean.entity.PointsConsumeRecord;
import com.wkclz.micro.points.bean.entity.PointsDeductionRecord;
import com.wkclz.micro.points.bean.entity.PointsWallet;
import com.wkclz.micro.points.bean.req.PointsConsumeReq;
import com.wkclz.micro.points.bean.req.PointsRefundReq;
import com.wkclz.micro.points.bean.resp.PointsConsumeResp;
import com.wkclz.micro.points.bean.resp.PointsRefundResp;
import com.wkclz.micro.points.helper.PointsIdempotentHelper;
import com.wkclz.micro.points.helper.PointsLockHelper;
import com.wkclz.micro.points.mapper.PointsConsumeRecordMapper;
import com.wkclz.micro.points.mapper.PointsDeductionRecordMapper;
import com.wkclz.micro.points.mapper.PointsEarnRecordMapper;
import com.wkclz.redis.helper.RedisIdGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.lang.reflect.Constructor;
import java.math.BigDecimal;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 积分消费服务单元测试（mock 依赖）
 * 覆盖：消费冻结（幂等/校验/余额不足/成功/精度归一）与取消补偿（FROZEN/DEDUCTED/CANCELLED/未知状态分支）
 */
@ExtendWith(MockitoExtension.class)
class PointsConsumeServiceTest {

    @Mock
    private PointsLockHelper lockHelper;
    @Mock
    private RedisIdGenerator redisIdGenerator;
    @Mock
    private PointsEarnRecordMapper earnMapper;
    @Mock
    private PointsWalletService walletService;
    @Mock
    private PointsRefundService pointsRefundService;
    @Mock
    private TransactionTemplate transactionTemplate;
    @Mock
    private PointsConsumeRecordMapper consumeMapper;
    @Mock
    private PointsIdempotentHelper idempotentHelper;
    @Mock
    private PointsDeductionRecordMapper deductionMapper;
    @Mock
    private PointsAsyncDeductService asyncDeductService;

    @InjectMocks
    private PointsConsumeService consumeService;

    @AfterEach
    void clearIdentityContext() {
        IdentityContext.clear();
    }

    private PointsIdempotentHelper.IdempotentResult idem(boolean hit, String cachedResult) throws Exception {
        Constructor<PointsIdempotentHelper.IdempotentResult> ctor =
                PointsIdempotentHelper.IdempotentResult.class.getDeclaredConstructor(boolean.class, String.class);
        ctor.setAccessible(true);
        return ctor.newInstance(hit, cachedResult);
    }

    @SuppressWarnings("unchecked")
    private void mockLockPassThrough() {
        when(lockHelper.executeWithUserLock(anyString(), any(Supplier.class)))
                .thenAnswer(inv -> ((Supplier<?>) inv.getArgument(1)).get());
    }

    @SuppressWarnings("unchecked")
    private void mockTransactionPassThrough() {
        when(transactionTemplate.execute(any())).thenAnswer(
                inv -> ((TransactionCallback<Object>) inv.getArgument(0)).doInTransaction(null));
    }

    private PointsConsumeReq consumeReq(String points) {
        PointsConsumeReq req = new PointsConsumeReq();
        req.setTenantCode("T001");
        req.setUserCode("U001");
        req.setPoints(points == null ? null : new BigDecimal(points));
        req.setReason("测试消费");
        req.setOrderNo("O1");
        return req;
    }

    private PointsWallet wallet(String available) {
        PointsWallet wallet = new PointsWallet();
        wallet.setId(1L);
        wallet.setTenantCode("T001");
        wallet.setUserCode("U001");
        wallet.setAvailablePoints(new BigDecimal(available));
        wallet.setFrozenPoints(BigDecimal.ZERO);
        wallet.setTotalEarnedPoints(new BigDecimal("100.00"));
        wallet.setVersion(1);
        return wallet;
    }

    private PointsConsumeRecord consumeRecord(String status, String points) {
        PointsConsumeRecord record = new PointsConsumeRecord();
        record.setId(9L);
        record.setTenantCode("T001");
        record.setUserCode("U001");
        record.setFlowNo("PC1");
        record.setPoints(points == null ? null : new BigDecimal(points));
        record.setOrderNo("O1");
        record.setStatus(status);
        record.setVersion(2);
        return record;
    }

    // ==================== consume ====================

    @Test
    void consumeShouldRejectBlankUserCode() {
        PointsConsumeReq req = consumeReq("10.00");
        req.setUserCode(null);
        ValidationException ex = assertThrows(ValidationException.class, () -> consumeService.consume(req));
        assertEquals("userCode 不能为空", ex.getMessage());
    }

    @Test
    void consumeShouldRejectNonPositivePoints() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> consumeService.consume(consumeReq(null)));
        assertEquals("points 必须大于 0", ex.getMessage());

        ValidationException ex2 = assertThrows(ValidationException.class,
                () -> consumeService.consume(consumeReq("0")));
        assertEquals("points 必须大于 0", ex2.getMessage());
    }

    @Test
    void consumeShouldRejectBlankOrderNo() {
        PointsConsumeReq req = consumeReq("10.00");
        req.setOrderNo(" ");
        ValidationException ex = assertThrows(ValidationException.class, () -> consumeService.consume(req));
        assertEquals("orderNo 不能为空", ex.getMessage());
    }

    @Test
    void consumeShouldReturnCachedResultOnIdempotentHit() throws Exception {
        PointsConsumeResp cached = new PointsConsumeResp();
        cached.setFlowNo("PC0");
        cached.setStatus("FROZEN");
        cached.setPoints(new BigDecimal("10.00"));
        when(idempotentHelper.tryIdempotent(PointsIdempotentHelper.IdempotentBizType.CONSUME, "O1"))
                .thenReturn(idem(true, JSON.toJSONString(cached)));

        PointsConsumeResp resp = consumeService.consume(consumeReq("10.00"));

        assertEquals("PC0", resp.getFlowNo());
        verify(lockHelper, never()).executeWithUserLock(anyString(), any(Supplier.class));
    }

    @Test
    void consumeShouldRejectWhenProcessingMarkOccupied() throws Exception {
        when(idempotentHelper.tryIdempotent(eq(PointsIdempotentHelper.IdempotentBizType.CONSUME), anyString()))
                .thenReturn(idem(false, null));
        when(idempotentHelper.markProcessing(PointsIdempotentHelper.IdempotentBizType.CONSUME, "O1"))
                .thenReturn(false);

        ValidationException ex = assertThrows(ValidationException.class,
                () -> consumeService.consume(consumeReq("10.00")));

        assertEquals("积分消费处理中，请稍后重试", ex.getMessage());
    }

    @Test
    void consumeShouldRejectInsufficientBalance() throws Exception {
        when(idempotentHelper.tryIdempotent(eq(PointsIdempotentHelper.IdempotentBizType.CONSUME), anyString()))
                .thenReturn(idem(false, null));
        when(idempotentHelper.markProcessing(PointsIdempotentHelper.IdempotentBizType.CONSUME, "O1"))
                .thenReturn(true);
        mockLockPassThrough();
        mockTransactionPassThrough();
        when(walletService.getOrCreateWallet("T001", "U001")).thenReturn(wallet("5.00"));

        ValidationException ex = assertThrows(ValidationException.class,
                () -> consumeService.consume(consumeReq("10.00")));

        assertEquals("可用积分不足", ex.getMessage());
        verify(idempotentHelper, never()).cacheResult(any(), anyString(), anyString());
    }

    @Test
    void consumeShouldFreezeAndTriggerAsyncDeduct() throws Exception {
        when(idempotentHelper.tryIdempotent(eq(PointsIdempotentHelper.IdempotentBizType.CONSUME), anyString()))
                .thenReturn(idem(false, null));
        when(idempotentHelper.markProcessing(PointsIdempotentHelper.IdempotentBizType.CONSUME, "O1"))
                .thenReturn(true);
        mockLockPassThrough();
        mockTransactionPassThrough();
        when(walletService.getOrCreateWallet("T001", "U001")).thenReturn(wallet("100.00"));
        when(redisIdGenerator.generateIdWithPrefix(anyString())).thenReturn("PC1", "PD1");
        when(consumeMapper.insert(any(PointsConsumeRecord.class))).thenReturn(1);
        when(deductionMapper.insert(any(PointsDeductionRecord.class))).thenReturn(1);

        PointsConsumeResp resp = consumeService.consume(consumeReq("10.00"));

        assertEquals("PC1", resp.getFlowNo());
        assertEquals("FROZEN", resp.getStatus());
        assertEquals(0, resp.getPoints().compareTo(new BigDecimal("10.00")));
        verify(walletService).freeze("T001", "U001", new BigDecimal("10.00"));
        verify(idempotentHelper).cacheResult(eq(PointsIdempotentHelper.IdempotentBizType.CONSUME),
                eq("O1"), anyString());
        verify(asyncDeductService).triggerAsyncDeduct("PD1");

        ArgumentCaptor<PointsDeductionRecord> taskCaptor = ArgumentCaptor.forClass(PointsDeductionRecord.class);
        verify(deductionMapper).insert(taskCaptor.capture());
        assertEquals("PD1", taskCaptor.getValue().getFlowNo());
        assertEquals("PENDING", taskCaptor.getValue().getStatus());
        assertNull(taskCaptor.getValue().getEarnFlowNo());
    }

    @Test
    void consumeShouldNormalizePointsToTwoDecimals() throws Exception {
        when(idempotentHelper.tryIdempotent(eq(PointsIdempotentHelper.IdempotentBizType.CONSUME), anyString()))
                .thenReturn(idem(false, null));
        when(idempotentHelper.markProcessing(PointsIdempotentHelper.IdempotentBizType.CONSUME, "O1"))
                .thenReturn(true);
        mockLockPassThrough();
        mockTransactionPassThrough();
        when(walletService.getOrCreateWallet("T001", "U001")).thenReturn(wallet("100.00"));
        when(redisIdGenerator.generateIdWithPrefix(anyString())).thenReturn("PC1", "PD1");
        when(consumeMapper.insert(any(PointsConsumeRecord.class))).thenReturn(1);
        when(deductionMapper.insert(any(PointsDeductionRecord.class))).thenReturn(1);

        consumeService.consume(consumeReq("10.555"));

        ArgumentCaptor<PointsConsumeRecord> captor = ArgumentCaptor.forClass(PointsConsumeRecord.class);
        verify(consumeMapper).insert(captor.capture());
        assertEquals(0, captor.getValue().getPoints().compareTo(new BigDecimal("10.56")));
        assertEquals(2, captor.getValue().getPoints().scale());
    }

    // ==================== releaseConsume ====================

    @Test
    void releaseConsumeShouldRejectBlankOrderNo() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> consumeService.releaseConsume(null, "支付失败"));
        assertEquals("orderNo 不能为空", ex.getMessage());
    }

    @Test
    void releaseConsumeShouldReturnCachedResultOnIdempotentHit() throws Exception {
        PointsConsumeResp cached = new PointsConsumeResp();
        cached.setFlowNo("PC0");
        cached.setStatus("CANCELLED");
        when(idempotentHelper.tryIdempotent(PointsIdempotentHelper.IdempotentBizType.CANCEL, "O1"))
                .thenReturn(idem(true, JSON.toJSONString(cached)));

        PointsConsumeResp resp = consumeService.releaseConsume("O1", "支付失败");

        assertEquals("PC0", resp.getFlowNo());
    }

    @Test
    void releaseConsumeShouldRejectWhenProcessingMarkOccupied() throws Exception {
        when(idempotentHelper.tryIdempotent(eq(PointsIdempotentHelper.IdempotentBizType.CANCEL), anyString()))
                .thenReturn(idem(false, null));
        when(idempotentHelper.markProcessing(PointsIdempotentHelper.IdempotentBizType.CANCEL, "O1"))
                .thenReturn(false);

        ValidationException ex = assertThrows(ValidationException.class,
                () -> consumeService.releaseConsume("O1", "支付失败"));

        assertEquals("积分取消处理中，请稍后重试", ex.getMessage());
    }

    @Test
    void releaseConsumeShouldRejectWhenRecordMissing() throws Exception {
        IdentityContext.setTenantCode("T001");
        when(idempotentHelper.tryIdempotent(eq(PointsIdempotentHelper.IdempotentBizType.CANCEL), anyString()))
                .thenReturn(idem(false, null));
        when(idempotentHelper.markProcessing(PointsIdempotentHelper.IdempotentBizType.CANCEL, "O1"))
                .thenReturn(true);
        when(consumeMapper.selectByOrderNo("T001", "O1")).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class,
                () -> consumeService.releaseConsume("O1", "支付失败"));

        assertEquals("原消费记录不存在", ex.getMessage());
    }

    @Test
    void releaseConsumeFrozenShouldCancelTaskAndReleaseFrozen() throws Exception {
        IdentityContext.setTenantCode("T001");
        when(idempotentHelper.tryIdempotent(eq(PointsIdempotentHelper.IdempotentBizType.CANCEL), anyString()))
                .thenReturn(idem(false, null));
        when(idempotentHelper.markProcessing(PointsIdempotentHelper.IdempotentBizType.CANCEL, "O1"))
                .thenReturn(true);
        PointsConsumeRecord record = consumeRecord("FROZEN", "10.00");
        when(consumeMapper.selectByOrderNo("T001", "O1")).thenReturn(record);
        mockLockPassThrough();
        mockTransactionPassThrough();
        when(consumeMapper.updateByIdSelective(any(PointsConsumeRecord.class))).thenReturn(1);
        PointsDeductionRecord task = new PointsDeductionRecord();
        task.setId(5L);
        task.setFlowNo("PD1");
        task.setStatus("PENDING");
        task.setVersion(1);
        when(deductionMapper.selectTaskRecordByOrderNo("T001", "O1")).thenReturn(task);
        when(deductionMapper.updateStatusByVersion(eq(5L), eq("CANCELLED"), eq(1))).thenReturn(1);

        PointsConsumeResp resp = consumeService.releaseConsume("O1", "支付失败");

        assertEquals("PC1", resp.getFlowNo());
        assertEquals("CANCELLED", resp.getStatus());
        assertEquals(0, resp.getPoints().compareTo(new BigDecimal("10.00")));
        verify(walletService).releaseFrozen("T001", "U001", new BigDecimal("10.00"));
        assertEquals("CANCELLED", record.getStatus());
        verify(idempotentHelper).cacheResult(eq(PointsIdempotentHelper.IdempotentBizType.CANCEL),
                eq("O1"), anyString());
    }

    @Test
    void releaseConsumeFrozenShouldSkipTaskUpdateWhenTaskAbsentOrNullPoints() throws Exception {
        IdentityContext.setTenantCode("T001");
        when(idempotentHelper.tryIdempotent(eq(PointsIdempotentHelper.IdempotentBizType.CANCEL), anyString()))
                .thenReturn(idem(false, null));
        when(idempotentHelper.markProcessing(PointsIdempotentHelper.IdempotentBizType.CANCEL, "O1"))
                .thenReturn(true);
        PointsConsumeRecord record = consumeRecord("FROZEN", null);
        when(consumeMapper.selectByOrderNo("T001", "O1")).thenReturn(record);
        mockLockPassThrough();
        mockTransactionPassThrough();
        when(consumeMapper.updateByIdSelective(any(PointsConsumeRecord.class))).thenReturn(1);
        when(deductionMapper.selectTaskRecordByOrderNo("T001", "O1")).thenReturn(null);

        PointsConsumeResp resp = consumeService.releaseConsume("O1", "支付失败");

        assertEquals("CANCELLED", resp.getStatus());
        assertEquals(0, resp.getPoints().compareTo(BigDecimal.ZERO));
        verify(walletService).releaseFrozen("T001", "U001", BigDecimal.ZERO);
        verify(deductionMapper, never()).updateStatusByVersion(any(), anyString(), any());
    }

    @Test
    void releaseConsumeFrozenShouldFailOnConsumeUpdateConflict() throws Exception {
        IdentityContext.setTenantCode("T001");
        when(idempotentHelper.tryIdempotent(eq(PointsIdempotentHelper.IdempotentBizType.CANCEL), anyString()))
                .thenReturn(idem(false, null));
        when(idempotentHelper.markProcessing(PointsIdempotentHelper.IdempotentBizType.CANCEL, "O1"))
                .thenReturn(true);
        when(consumeMapper.selectByOrderNo("T001", "O1")).thenReturn(consumeRecord("FROZEN", "10.00"));
        mockLockPassThrough();
        mockTransactionPassThrough();
        when(consumeMapper.updateByIdSelective(any(PointsConsumeRecord.class))).thenReturn(0);

        ValidationException ex = assertThrows(ValidationException.class,
                () -> consumeService.releaseConsume("O1", "支付失败"));

        assertEquals("消费流水状态更新冲突，请重试", ex.getMessage());
    }

    @Test
    void releaseConsumeFrozenShouldFailOnTaskUpdateConflict() throws Exception {
        IdentityContext.setTenantCode("T001");
        when(idempotentHelper.tryIdempotent(eq(PointsIdempotentHelper.IdempotentBizType.CANCEL), anyString()))
                .thenReturn(idem(false, null));
        when(idempotentHelper.markProcessing(PointsIdempotentHelper.IdempotentBizType.CANCEL, "O1"))
                .thenReturn(true);
        when(consumeMapper.selectByOrderNo("T001", "O1")).thenReturn(consumeRecord("FROZEN", "10.00"));
        mockLockPassThrough();
        mockTransactionPassThrough();
        when(consumeMapper.updateByIdSelective(any(PointsConsumeRecord.class))).thenReturn(1);
        PointsDeductionRecord task = new PointsDeductionRecord();
        task.setId(5L);
        task.setFlowNo("PD1");
        task.setStatus("PENDING");
        task.setVersion(1);
        when(deductionMapper.selectTaskRecordByOrderNo("T001", "O1")).thenReturn(task);
        when(deductionMapper.updateStatusByVersion(eq(5L), eq("CANCELLED"), eq(1))).thenReturn(0);

        ValidationException ex = assertThrows(ValidationException.class,
                () -> consumeService.releaseConsume("O1", "支付失败"));

        assertEquals("扣减任务记录更新失败，请重试", ex.getMessage());
    }

    @Test
    void releaseConsumeDeductedShouldRefundWhenRefundablePositive() throws Exception {
        IdentityContext.setTenantCode("T001");
        when(idempotentHelper.tryIdempotent(eq(PointsIdempotentHelper.IdempotentBizType.CANCEL), anyString()))
                .thenReturn(idem(false, null));
        when(idempotentHelper.markProcessing(PointsIdempotentHelper.IdempotentBizType.CANCEL, "O1"))
                .thenReturn(true);
        when(consumeMapper.selectByOrderNo("T001", "O1")).thenReturn(consumeRecord("DEDUCTED", "10.00"));
        mockLockPassThrough();
        mockTransactionPassThrough();
        when(earnMapper.sumRefundPointsBySourceNo("T001", "O1")).thenReturn(new BigDecimal("3.00"));
        PointsRefundResp refundResp = new PointsRefundResp();
        refundResp.setFlowNo("PI9");
        refundResp.setPoints(new BigDecimal("7.00"));
        when(pointsRefundService.refundWithoutLock(any(PointsRefundReq.class), eq("T001"))).thenReturn(refundResp);

        PointsConsumeResp resp = consumeService.releaseConsume("O1", "支付失败");

        assertEquals("PI9", resp.getFlowNo());
        assertEquals("DEDUCTED", resp.getStatus());
        assertEquals(0, resp.getPoints().compareTo(new BigDecimal("7.00")));

        ArgumentCaptor<PointsRefundReq> captor = ArgumentCaptor.forClass(PointsRefundReq.class);
        verify(pointsRefundService).refundWithoutLock(captor.capture(), eq("T001"));
        assertEquals(0, captor.getValue().getPoints().compareTo(new BigDecimal("7.00")));
        assertEquals("O1", captor.getValue().getOrderNo());
    }

    @Test
    void releaseConsumeDeductedShouldSkipRefundWhenNothingRefundable() throws Exception {
        IdentityContext.setTenantCode("T001");
        when(idempotentHelper.tryIdempotent(eq(PointsIdempotentHelper.IdempotentBizType.CANCEL), anyString()))
                .thenReturn(idem(false, null));
        when(idempotentHelper.markProcessing(PointsIdempotentHelper.IdempotentBizType.CANCEL, "O1"))
                .thenReturn(true);
        when(consumeMapper.selectByOrderNo("T001", "O1")).thenReturn(consumeRecord("DEDUCTED", "10.00"));
        mockLockPassThrough();
        mockTransactionPassThrough();
        when(earnMapper.sumRefundPointsBySourceNo("T001", "O1")).thenReturn(new BigDecimal("10.00"));

        PointsConsumeResp resp = consumeService.releaseConsume("O1", "支付失败");

        assertEquals("PC1", resp.getFlowNo());
        assertEquals("DEDUCTED", resp.getStatus());
        assertEquals(0, resp.getPoints().compareTo(BigDecimal.ZERO));
        verify(pointsRefundService, never()).refundWithoutLock(any(), anyString());
    }

    @Test
    void releaseConsumeDeductedShouldHandleNullRefundSum() throws Exception {
        IdentityContext.setTenantCode("T001");
        when(idempotentHelper.tryIdempotent(eq(PointsIdempotentHelper.IdempotentBizType.CANCEL), anyString()))
                .thenReturn(idem(false, null));
        when(idempotentHelper.markProcessing(PointsIdempotentHelper.IdempotentBizType.CANCEL, "O1"))
                .thenReturn(true);
        when(consumeMapper.selectByOrderNo("T001", "O1")).thenReturn(consumeRecord("DEDUCTED", "10.00"));
        mockLockPassThrough();
        mockTransactionPassThrough();
        // 已退积分聚合为 null 时按 0 处理，refundable = 10.00 > 0 → 全额退款
        when(earnMapper.sumRefundPointsBySourceNo("T001", "O1")).thenReturn(null);
        PointsRefundResp refundResp = new PointsRefundResp();
        refundResp.setFlowNo("PI8");
        refundResp.setPoints(new BigDecimal("10.00"));
        when(pointsRefundService.refundWithoutLock(any(PointsRefundReq.class), eq("T001"))).thenReturn(refundResp);

        PointsConsumeResp resp = consumeService.releaseConsume("O1", "支付失败");

        assertEquals("PI8", resp.getFlowNo());
        assertEquals("DEDUCTED", resp.getStatus());
        assertEquals(0, resp.getPoints().compareTo(new BigDecimal("10.00")));
    }

    @Test
    void releaseConsumeCancelledShouldReturnIdempotentResult() throws Exception {
        IdentityContext.setTenantCode("T001");
        when(idempotentHelper.tryIdempotent(eq(PointsIdempotentHelper.IdempotentBizType.CANCEL), anyString()))
                .thenReturn(idem(false, null));
        when(idempotentHelper.markProcessing(PointsIdempotentHelper.IdempotentBizType.CANCEL, "O1"))
                .thenReturn(true);
        when(consumeMapper.selectByOrderNo("T001", "O1")).thenReturn(consumeRecord("CANCELLED", "10.00"));
        mockLockPassThrough();
        mockTransactionPassThrough();

        PointsConsumeResp resp = consumeService.releaseConsume("O1", "支付失败");

        assertEquals("PC1", resp.getFlowNo());
        assertEquals("CANCELLED", resp.getStatus());
    }

    @Test
    void releaseConsumeShouldRejectUnknownStatus() throws Exception {
        IdentityContext.setTenantCode("T001");
        when(idempotentHelper.tryIdempotent(eq(PointsIdempotentHelper.IdempotentBizType.CANCEL), anyString()))
                .thenReturn(idem(false, null));
        when(idempotentHelper.markProcessing(PointsIdempotentHelper.IdempotentBizType.CANCEL, "O1"))
                .thenReturn(true);
        when(consumeMapper.selectByOrderNo("T001", "O1")).thenReturn(consumeRecord("WEIRD", "10.00"));
        mockLockPassThrough();
        mockTransactionPassThrough();

        ValidationException ex = assertThrows(ValidationException.class,
                () -> consumeService.releaseConsume("O1", "支付失败"));

        assertEquals("原消费状态不支持取消：WEIRD", ex.getMessage());
    }

}
