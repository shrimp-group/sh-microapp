package com.wkclz.micro.points.service;

import com.alibaba.fastjson2.JSON;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.micro.points.bean.entity.PointsConsumeRecord;
import com.wkclz.micro.points.bean.entity.PointsEarnRecord;
import com.wkclz.micro.points.bean.req.PointsRefundReq;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 积分回退服务单元测试（mock 依赖）
 * 覆盖：参数校验、幂等键选择（refundNo/orderNo）、原单据校验、超额防护、回退成功、无锁回退、异常回传
 */
@ExtendWith(MockitoExtension.class)
class PointsRefundServiceTest {

    @Mock
    private PointsWalletService walletService;
    @Mock
    private PointsConsumeRecordMapper consumeMapper;
    @Mock
    private PointsDeductionRecordMapper deductionMapper;
    @Mock
    private PointsEarnRecordMapper earnMapper;
    @Mock
    private PointsIdempotentHelper idempotentHelper;
    @Mock
    private PointsLockHelper lockHelper;
    @Mock
    private RedisIdGenerator redisIdGenerator;
    @Mock
    private TransactionTemplate transactionTemplate;

    @InjectMocks
    private PointsRefundService refundService;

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

    private PointsRefundReq req(String points, String orderNo, String refundNo) {
        PointsRefundReq req = new PointsRefundReq();
        req.setTenantCode("T001");
        req.setUserCode("U001");
        req.setPoints(points == null ? null : new BigDecimal(points));
        req.setReason("测试回退");
        req.setOrderNo(orderNo);
        req.setRefundNo(refundNo);
        return req;
    }

    private PointsConsumeRecord deductedRecord() {
        PointsConsumeRecord record = new PointsConsumeRecord();
        record.setId(9L);
        record.setTenantCode("T001");
        record.setUserCode("U001");
        record.setFlowNo("PC1");
        record.setPoints(new BigDecimal("10.00"));
        record.setOrderNo("O1");
        record.setStatus("DEDUCTED");
        record.setVersion(2);
        return record;
    }

    @Test
    void refundShouldRejectBlankUserCode() {
        PointsRefundReq bad = req("5.00", "O1", null);
        bad.setUserCode(null);
        ValidationException ex = assertThrows(ValidationException.class, () -> refundService.refund(bad));
        assertEquals("userCode 不能为空", ex.getMessage());
    }

    @Test
    void refundShouldRejectNonPositivePoints() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> refundService.refund(req(null, "O1", null)));
        assertEquals("points 必须大于 0", ex.getMessage());

        ValidationException ex2 = assertThrows(ValidationException.class,
                () -> refundService.refund(req("0", "O1", null)));
        assertEquals("points 必须大于 0", ex2.getMessage());
    }

    @Test
    void refundShouldRejectBlankOrderNo() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> refundService.refund(req("5.00", " ", null)));
        assertEquals("orderNo 不能为空", ex.getMessage());
    }

    @Test
    void refundShouldReturnCachedResultOnIdempotentHit() throws Exception {
        PointsRefundResp cached = new PointsRefundResp();
        cached.setFlowNo("PI0");
        cached.setPoints(new BigDecimal("5.00"));
        when(idempotentHelper.tryIdempotent(PointsIdempotentHelper.IdempotentBizType.REFUND, "O1"))
                .thenReturn(idem(true, JSON.toJSONString(cached)));

        PointsRefundResp resp = refundService.refund(req("5.00", "O1", null));

        assertEquals("PI0", resp.getFlowNo());
    }

    @Test
    void refundShouldRejectWhenProcessingMarkOccupied() throws Exception {
        when(idempotentHelper.tryIdempotent(eq(PointsIdempotentHelper.IdempotentBizType.REFUND), anyString()))
                .thenReturn(idem(false, null));
        when(idempotentHelper.markProcessing(PointsIdempotentHelper.IdempotentBizType.REFUND, "O1"))
                .thenReturn(false);

        ValidationException ex = assertThrows(ValidationException.class,
                () -> refundService.refund(req("5.00", "O1", null)));

        assertEquals("积分回退处理中，请稍后重试", ex.getMessage());
    }

    @Test
    void refundShouldUseRefundNoAsBizNoWhenPresent() throws Exception {
        when(idempotentHelper.tryIdempotent(PointsIdempotentHelper.IdempotentBizType.REFUND, "R1"))
                .thenReturn(idem(true, "{}"));

        refundService.refund(req("5.00", "O1", "R1"));

        verify(idempotentHelper).tryIdempotent(PointsIdempotentHelper.IdempotentBizType.REFUND, "R1");
    }

    @Test
    void refundShouldNormalizePointsToTwoDecimals() throws Exception {
        when(idempotentHelper.tryIdempotent(eq(PointsIdempotentHelper.IdempotentBizType.REFUND), anyString()))
                .thenReturn(idem(false, null));
        when(idempotentHelper.markProcessing(PointsIdempotentHelper.IdempotentBizType.REFUND, "O1"))
                .thenReturn(true);
        mockLockPassThrough();
        mockTransactionPassThrough();
        when(consumeMapper.selectByOrderNo("T001", "O1")).thenReturn(deductedRecord());
        when(deductionMapper.sumCompletedDeductionPointsByOrderNo("T001", "O1"))
                .thenReturn(new BigDecimal("10.00"));
        when(earnMapper.sumRefundPointsBySourceNo("T001", "O1")).thenReturn(BigDecimal.ZERO);
        when(redisIdGenerator.generateIdWithPrefix("PI")).thenReturn("PI1");
        when(earnMapper.insert(any(PointsEarnRecord.class))).thenReturn(1);

        PointsRefundReq request = req("5.555", "O1", null);
        refundService.refund(request);

        assertEquals(0, request.getPoints().compareTo(new BigDecimal("5.56")));
        ArgumentCaptor<PointsEarnRecord> captor = ArgumentCaptor.forClass(PointsEarnRecord.class);
        verify(earnMapper).insert(captor.capture());
        assertEquals("REFUND", captor.getValue().getPointSourceType());
        assertEquals("O1", captor.getValue().getSourceNo());
        assertEquals(0, captor.getValue().getPoints().compareTo(new BigDecimal("5.56")));
        verify(walletService).addAvailable("T001", "U001", new BigDecimal("5.56"));
    }

    @Test
    void refundShouldRejectWhenConsumeRecordMissing() throws Exception {
        when(idempotentHelper.tryIdempotent(eq(PointsIdempotentHelper.IdempotentBizType.REFUND), anyString()))
                .thenReturn(idem(false, null));
        when(idempotentHelper.markProcessing(PointsIdempotentHelper.IdempotentBizType.REFUND, "O1"))
                .thenReturn(true);
        mockLockPassThrough();
        mockTransactionPassThrough();
        when(consumeMapper.selectByOrderNo("T001", "O1")).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class,
                () -> refundService.refund(req("5.00", "O1", null)));

        assertEquals("原消费记录不存在", ex.getMessage());
    }

    @Test
    void refundShouldRejectWhenConsumeNotDeducted() throws Exception {
        when(idempotentHelper.tryIdempotent(eq(PointsIdempotentHelper.IdempotentBizType.REFUND), anyString()))
                .thenReturn(idem(false, null));
        when(idempotentHelper.markProcessing(PointsIdempotentHelper.IdempotentBizType.REFUND, "O1"))
                .thenReturn(true);
        mockLockPassThrough();
        mockTransactionPassThrough();
        PointsConsumeRecord record = deductedRecord();
        record.setStatus("FROZEN");
        when(consumeMapper.selectByOrderNo("T001", "O1")).thenReturn(record);

        ValidationException ex = assertThrows(ValidationException.class,
                () -> refundService.refund(req("5.00", "O1", null)));

        assertEquals("原消费未完成扣减，不可回退", ex.getMessage());
    }

    @Test
    void refundShouldTreatNullSumsAsZeroAndRejectOverRefund() throws Exception {
        when(idempotentHelper.tryIdempotent(eq(PointsIdempotentHelper.IdempotentBizType.REFUND), anyString()))
                .thenReturn(idem(false, null));
        when(idempotentHelper.markProcessing(PointsIdempotentHelper.IdempotentBizType.REFUND, "O1"))
                .thenReturn(true);
        mockLockPassThrough();
        mockTransactionPassThrough();
        when(consumeMapper.selectByOrderNo("T001", "O1")).thenReturn(deductedRecord());
        when(deductionMapper.sumCompletedDeductionPointsByOrderNo("T001", "O1")).thenReturn(null);
        when(earnMapper.sumRefundPointsBySourceNo("T001", "O1")).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class,
                () -> refundService.refund(req("5.00", "O1", null)));

        assertEquals("退回积分超过原单据扣减积分，可退回：0", ex.getMessage());
    }

    @Test
    void refundShouldRejectWhenPointsExceedRefundable() throws Exception {
        when(idempotentHelper.tryIdempotent(eq(PointsIdempotentHelper.IdempotentBizType.REFUND), anyString()))
                .thenReturn(idem(false, null));
        when(idempotentHelper.markProcessing(PointsIdempotentHelper.IdempotentBizType.REFUND, "O1"))
                .thenReturn(true);
        mockLockPassThrough();
        mockTransactionPassThrough();
        when(consumeMapper.selectByOrderNo("T001", "O1")).thenReturn(deductedRecord());
        when(deductionMapper.sumCompletedDeductionPointsByOrderNo("T001", "O1"))
                .thenReturn(new BigDecimal("10.00"));
        when(earnMapper.sumRefundPointsBySourceNo("T001", "O1")).thenReturn(new BigDecimal("8.00"));

        ValidationException ex = assertThrows(ValidationException.class,
                () -> refundService.refund(req("5.00", "O1", null)));

        assertEquals("退回积分超过原单据扣减积分，可退回：2.00", ex.getMessage());
    }

    @Test
    void refundShouldFallbackTenantCodeFromIdentityContext() throws Exception {
        IdentityContext.setTenantCode("T009");
        when(idempotentHelper.tryIdempotent(eq(PointsIdempotentHelper.IdempotentBizType.REFUND), anyString()))
                .thenReturn(idem(false, null));
        when(idempotentHelper.markProcessing(PointsIdempotentHelper.IdempotentBizType.REFUND, "O1"))
                .thenReturn(true);
        mockLockPassThrough();
        mockTransactionPassThrough();
        PointsRefundReq request = req("5.00", "O1", null);
        request.setTenantCode(null);
        when(consumeMapper.selectByOrderNo("T009", "O1")).thenReturn(deductedRecord());
        when(deductionMapper.sumCompletedDeductionPointsByOrderNo("T009", "O1"))
                .thenReturn(new BigDecimal("10.00"));
        when(earnMapper.sumRefundPointsBySourceNo("T009", "O1")).thenReturn(BigDecimal.ZERO);
        when(redisIdGenerator.generateIdWithPrefix("PI")).thenReturn("PI1");
        when(earnMapper.insert(any(PointsEarnRecord.class))).thenReturn(1);

        PointsRefundResp resp = refundService.refund(request);

        assertEquals("PI1", resp.getFlowNo());
        verify(walletService).addAvailable("T009", "U001", new BigDecimal("5.00"));
    }

    @Test
    void refundWithoutLockShouldSkipIdempotentAndLock() throws Exception {
        mockTransactionPassThrough();
        when(consumeMapper.selectByOrderNo("T001", "O1")).thenReturn(deductedRecord());
        when(deductionMapper.sumCompletedDeductionPointsByOrderNo("T001", "O1"))
                .thenReturn(new BigDecimal("10.00"));
        when(earnMapper.sumRefundPointsBySourceNo("T001", "O1")).thenReturn(new BigDecimal("5.00"));
        when(redisIdGenerator.generateIdWithPrefix("PI")).thenReturn("PI2");
        when(earnMapper.insert(any(PointsEarnRecord.class))).thenReturn(1);

        PointsRefundResp resp = refundService.refundWithoutLock(req("5.00", "O1", null), "T001");

        assertEquals("PI2", resp.getFlowNo());
        verify(idempotentHelper, never()).tryIdempotent(any(), anyString());
        verify(lockHelper, never()).executeWithUserLock(anyString(), any(Supplier.class));
    }

    @Test
    void refundShouldRethrowWhenTransactionFails() throws Exception {
        when(idempotentHelper.tryIdempotent(eq(PointsIdempotentHelper.IdempotentBizType.REFUND), anyString()))
                .thenReturn(idem(false, null));
        when(idempotentHelper.markProcessing(PointsIdempotentHelper.IdempotentBizType.REFUND, "O1"))
                .thenReturn(true);
        mockLockPassThrough();
        when(transactionTemplate.execute(any()))
                .thenThrow(new ValidationException("事务失败"));

        ValidationException ex = assertThrows(ValidationException.class,
                () -> refundService.refund(req("5.00", "O1", null)));

        assertEquals("事务失败", ex.getMessage());
        verify(idempotentHelper, never()).cacheResult(any(), anyString(), anyString());
    }

}
