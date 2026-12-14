package com.wkclz.micro.points.service;

import com.alibaba.fastjson2.JSON;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.micro.points.bean.entity.PointsEarnRecord;
import com.wkclz.micro.points.bean.entity.PointsWallet;
import com.wkclz.micro.points.bean.req.PointsIssueReq;
import com.wkclz.micro.points.bean.resp.PointsIssueResp;
import com.wkclz.micro.points.helper.PointsIdempotentHelper;
import com.wkclz.micro.points.helper.PointsLockHelper;
import com.wkclz.micro.points.mapper.PointsEarnRecordMapper;
import com.wkclz.redis.helper.RedisIdGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.lang.reflect.Constructor;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 积分发放服务单元测试（mock 依赖）
 * 覆盖：参数校验、精度归一、来源类型解析、幂等命中/处理中、发放成功、异常回传、租户回退
 */
@ExtendWith(MockitoExtension.class)
class PointsIssueServiceTest {

    @Mock
    private PointsWalletService walletService;
    @Mock
    private PointsEarnRecordMapper earnRecordMapper;
    @Mock
    private PointsIdempotentHelper idempotentHelper;
    @Mock
    private PointsLockHelper lockHelper;
    @Mock
    private RedisIdGenerator redisIdGenerator;
    @Mock
    private TransactionTemplate transactionTemplate;

    @InjectMocks
    private PointsIssueService issueService;

    @Captor
    private ArgumentCaptor<List<PointsEarnRecord>> batchRecordsCaptor;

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

    private PointsIssueReq req(String points, String sourceNo, String pointSourceType) {
        PointsIssueReq req = new PointsIssueReq();
        req.setTenantCode("T001");
        req.setUserCode("U001");
        req.setPoints(points == null ? null : new BigDecimal(points));
        req.setReason("测试发放");
        req.setSourceNo(sourceNo);
        req.setPointSourceType(pointSourceType);
        return req;
    }

    private PointsWallet wallet() {
        PointsWallet wallet = new PointsWallet();
        wallet.setId(1L);
        wallet.setTenantCode("T001");
        wallet.setUserCode("U001");
        wallet.setAvailablePoints(new BigDecimal("100.00"));
        wallet.setFrozenPoints(BigDecimal.ZERO);
        wallet.setTotalEarnedPoints(new BigDecimal("100.00"));
        wallet.setVersion(1);
        return wallet;
    }

    @Test
    void shouldRejectBlankUserCode() {
        PointsIssueReq bad = req("10.00", "SN1", null);
        bad.setUserCode(" ");
        ValidationException ex = assertThrows(ValidationException.class, () -> issueService.issuePoints(bad));
        assertEquals("userCode 不能为空", ex.getMessage());
    }

    @Test
    void shouldRejectNonPositivePoints() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> issueService.issuePoints(req(null, "SN1", null)));
        assertEquals("points 必须大于 0", ex.getMessage());

        ValidationException ex2 = assertThrows(ValidationException.class,
                () -> issueService.issuePoints(req("0", "SN1", null)));
        assertEquals("points 必须大于 0", ex2.getMessage());
    }

    @Test
    void shouldRejectBlankSourceNo() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> issueService.issuePoints(req("10.00", null, null)));
        assertEquals("sourceNo 不能为空", ex.getMessage());
    }

    @Test
    void shouldRejectInvalidSourceType() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> issueService.issuePoints(req("10.00", "SN1", "BAD_TYPE")));
        assertEquals("无效的积分来源类型: BAD_TYPE", ex.getMessage());
    }

    @Test
    void shouldReturnCachedResultOnIdempotentHit() throws Exception {
        PointsIssueReq req = req("10.00", "SN1", null);
        PointsIssueResp cached = new PointsIssueResp();
        cached.setFlowNo("PI0");
        cached.setPoints(new BigDecimal("10.00"));
        when(idempotentHelper.tryIdempotent(PointsIdempotentHelper.IdempotentBizType.ISSUE, "SN1"))
                .thenReturn(idem(true, JSON.toJSONString(cached)));

        PointsIssueResp resp = issueService.issuePoints(req);

        assertEquals("PI0", resp.getFlowNo());
    }

    @Test
    void shouldRejectWhenProcessingMarkOccupied() throws Exception {
        when(idempotentHelper.tryIdempotent(eq(PointsIdempotentHelper.IdempotentBizType.ISSUE), anyString()))
                .thenReturn(idem(false, null));
        when(idempotentHelper.markProcessing(PointsIdempotentHelper.IdempotentBizType.ISSUE, "SN1"))
                .thenReturn(false);

        ValidationException ex = assertThrows(ValidationException.class,
                () -> issueService.issuePoints(req("10.00", "SN1", null)));

        assertEquals("积分发放处理中，请稍后重试", ex.getMessage());
    }

    @Test
    void shouldIssueWithDefaultIssuanceType() throws Exception {
        PointsIssueReq req = req("10.00", "SN1", null);
        when(idempotentHelper.tryIdempotent(eq(PointsIdempotentHelper.IdempotentBizType.ISSUE), anyString()))
                .thenReturn(idem(false, null));
        when(idempotentHelper.markProcessing(PointsIdempotentHelper.IdempotentBizType.ISSUE, "SN1"))
                .thenReturn(true);
        mockLockPassThrough();
        mockTransactionPassThrough();
        when(walletService.getOrCreateWallet("T001", "U001")).thenReturn(wallet());
        when(redisIdGenerator.generateIdWithPrefix("PI")).thenReturn("PI1");
        when(earnRecordMapper.insert(any(PointsEarnRecord.class))).thenReturn(1);

        PointsIssueResp resp = issueService.issuePoints(req);

        assertEquals("PI1", resp.getFlowNo());
        assertEquals(0, resp.getPoints().compareTo(new BigDecimal("10.00")));
        assertEquals(0, resp.getAvailablePoints().compareTo(new BigDecimal("110.00")));
        assertEquals(0, resp.getTotalEarnedPoints().compareTo(new BigDecimal("110.00")));

        ArgumentCaptor<PointsEarnRecord> captor = ArgumentCaptor.forClass(PointsEarnRecord.class);
        verify(earnRecordMapper).insert(captor.capture());
        assertEquals("PI1", captor.getValue().getFlowNo());
        assertEquals(0, captor.getValue().getPoints().compareTo(new BigDecimal("10.00")));
        assertEquals(0, captor.getValue().getAvailablePoints().compareTo(new BigDecimal("10.00")));
        assertEquals(0, captor.getValue().getUsedPoints().compareTo(BigDecimal.ZERO));
        assertEquals(0, captor.getValue().getIsUsedUp());
        assertEquals("ISSUANCE", captor.getValue().getPointSourceType());
        assertEquals("SN1", captor.getValue().getSourceNo());
        verify(idempotentHelper).cacheResult(eq(PointsIdempotentHelper.IdempotentBizType.ISSUE),
                eq("SN1"), anyString());
    }

    @Test
    void shouldNormalizePointsToTwoDecimals() throws Exception {
        PointsIssueReq req = req("10.555", "SN1", null);
        when(idempotentHelper.tryIdempotent(eq(PointsIdempotentHelper.IdempotentBizType.ISSUE), anyString()))
                .thenReturn(idem(false, null));
        when(idempotentHelper.markProcessing(PointsIdempotentHelper.IdempotentBizType.ISSUE, "SN1"))
                .thenReturn(true);
        mockLockPassThrough();
        mockTransactionPassThrough();
        when(walletService.getOrCreateWallet("T001", "U001")).thenReturn(wallet());
        when(redisIdGenerator.generateIdWithPrefix("PI")).thenReturn("PI1");
        when(earnRecordMapper.insert(any(PointsEarnRecord.class))).thenReturn(1);

        issueService.issuePoints(req);

        assertEquals(0, req.getPoints().compareTo(new BigDecimal("10.56")));
        assertEquals(2, req.getPoints().scale());
    }

    @Test
    void shouldUseAdminIssueIdempotentTypeWhenSourceTypeIsAdmin() throws Exception {
        PointsIssueReq req = req("10.00", "SN1", "ADMIN_ISSUE");
        when(idempotentHelper.tryIdempotent(PointsIdempotentHelper.IdempotentBizType.ADMIN_ISSUE, "SN1"))
                .thenReturn(idem(false, null));
        when(idempotentHelper.markProcessing(PointsIdempotentHelper.IdempotentBizType.ADMIN_ISSUE, "SN1"))
                .thenReturn(true);
        mockLockPassThrough();
        mockTransactionPassThrough();
        when(walletService.getOrCreateWallet("T001", "U001")).thenReturn(wallet());
        when(redisIdGenerator.generateIdWithPrefix("PI")).thenReturn("PI1");
        when(earnRecordMapper.insert(any(PointsEarnRecord.class))).thenReturn(1);

        issueService.issuePoints(req);

        ArgumentCaptor<PointsEarnRecord> captor = ArgumentCaptor.forClass(PointsEarnRecord.class);
        verify(earnRecordMapper).insert(captor.capture());
        assertEquals("ADMIN_ISSUE", captor.getValue().getPointSourceType());
    }

    @Test
    void shouldFallbackTenantCodeFromIdentityContext() throws Exception {
        IdentityContext.setTenantCode("T009");
        PointsIssueReq req = req("10.00", "SN1", null);
        req.setTenantCode(null);
        when(idempotentHelper.tryIdempotent(eq(PointsIdempotentHelper.IdempotentBizType.ISSUE), anyString()))
                .thenReturn(idem(false, null));
        when(idempotentHelper.markProcessing(PointsIdempotentHelper.IdempotentBizType.ISSUE, "SN1"))
                .thenReturn(true);
        mockLockPassThrough();
        mockTransactionPassThrough();
        when(walletService.getOrCreateWallet("T009", "U001")).thenReturn(wallet());
        when(redisIdGenerator.generateIdWithPrefix("PI")).thenReturn("PI1");
        when(earnRecordMapper.insert(any(PointsEarnRecord.class))).thenReturn(1);

        issueService.issuePoints(req);

        verify(walletService).getOrCreateWallet("T009", "U001");
    }

    @Test
    void shouldRethrowWhenTransactionFails() throws Exception {
        when(idempotentHelper.tryIdempotent(eq(PointsIdempotentHelper.IdempotentBizType.ISSUE), anyString()))
                .thenReturn(idem(false, null));
        when(idempotentHelper.markProcessing(PointsIdempotentHelper.IdempotentBizType.ISSUE, "SN1"))
                .thenReturn(true);
        mockLockPassThrough();
        mockTransactionPassThrough();
        when(walletService.getOrCreateWallet("T001", "U001")).thenReturn(wallet());
        when(redisIdGenerator.generateIdWithPrefix("PI")).thenReturn("PI1");
        doThrow(new ValidationException("流水写入失败")).when(earnRecordMapper).insert(any(PointsEarnRecord.class));

        ValidationException ex = assertThrows(ValidationException.class,
                () -> issueService.issuePoints(req("10.00", "SN1", null)));

        assertEquals("流水写入失败", ex.getMessage());
        verify(idempotentHelper, org.mockito.Mockito.never())
                .cacheResult(any(), anyString(), anyString());
    }

    @Test
    void shouldIssueBatchWithBatchInsertAndOneWalletUpdate() throws Exception {
        PointsIssueReq first = req("10.00", "SN1", null);
        PointsIssueReq second = req("10.00", "SN2", null);
        when(idempotentHelper.tryIdempotent(eq(PointsIdempotentHelper.IdempotentBizType.ISSUE), anyString()))
                .thenReturn(idem(false, null));
        when(idempotentHelper.markProcessing(eq(PointsIdempotentHelper.IdempotentBizType.ISSUE), anyString()))
                .thenReturn(true);
        mockLockPassThrough();
        mockTransactionPassThrough();
        when(walletService.getOrCreateWallet("T001", "U001")).thenReturn(wallet());
        when(redisIdGenerator.generateIdWithPrefix("PI")).thenReturn("PI1", "PI2");

        List<PointsIssueResp> resps = issueService.issuePointsBatch(List.of(first, second));

        assertEquals(2, resps.size());
        assertEquals("PI1", resps.get(0).getFlowNo());
        assertEquals("PI2", resps.get(1).getFlowNo());
        assertEquals(0, resps.get(0).getAvailablePoints().compareTo(new BigDecimal("110.00")));
        assertEquals(0, resps.get(1).getAvailablePoints().compareTo(new BigDecimal("120.00")));
        assertEquals(0, resps.get(1).getTotalEarnedPoints().compareTo(new BigDecimal("120.00")));

        verify(earnRecordMapper, times(1)).insertBatch(batchRecordsCaptor.capture());
        List<PointsEarnRecord> records = batchRecordsCaptor.getValue();
        assertEquals(2, records.size());
        assertEquals("SN1", records.get(0).getSourceNo());
        assertEquals("SN2", records.get(1).getSourceNo());
        assertEquals(0, records.get(0).getPoints().compareTo(new BigDecimal("10.00")));
        // expireTime 为空时批插显式取默认到期时间（与单条 DB 默认值口径一致）
        assertEquals(0, records.get(0).getExpireTime().compareTo(LocalDateTime.of(2099, 12, 31, 23, 59, 59)));
        verify(walletService, times(1)).addAvailable("T001", "U001", new BigDecimal("20.00"));
        verify(idempotentHelper).cacheResult(eq(PointsIdempotentHelper.IdempotentBizType.ISSUE), eq("SN1"), anyString());
        verify(idempotentHelper).cacheResult(eq(PointsIdempotentHelper.IdempotentBizType.ISSUE), eq("SN2"), anyString());
    }

    @Test
    void shouldReturnCachedResultForHitItemInBatch() throws Exception {
        PointsIssueReq hit = req("10.00", "SN_HIT", null);
        PointsIssueReq miss = req("10.00", "SN_MISS", null);
        PointsIssueResp cached = new PointsIssueResp();
        cached.setFlowNo("PI0");
        cached.setPoints(new BigDecimal("10.00"));
        when(idempotentHelper.tryIdempotent(PointsIdempotentHelper.IdempotentBizType.ISSUE, "SN_HIT"))
                .thenReturn(idem(true, JSON.toJSONString(cached)));
        when(idempotentHelper.tryIdempotent(PointsIdempotentHelper.IdempotentBizType.ISSUE, "SN_MISS"))
                .thenReturn(idem(false, null));
        when(idempotentHelper.markProcessing(PointsIdempotentHelper.IdempotentBizType.ISSUE, "SN_MISS"))
                .thenReturn(true);
        mockLockPassThrough();
        mockTransactionPassThrough();
        when(walletService.getOrCreateWallet("T001", "U001")).thenReturn(wallet());
        when(redisIdGenerator.generateIdWithPrefix("PI")).thenReturn("PI1");

        List<PointsIssueResp> resps = issueService.issuePointsBatch(List.of(hit, miss));

        assertEquals("PI0", resps.get(0).getFlowNo());
        assertEquals("PI1", resps.get(1).getFlowNo());
        verify(earnRecordMapper, times(1)).insertBatch(batchRecordsCaptor.capture());
        assertEquals(1, batchRecordsCaptor.getValue().size());
        verify(walletService, times(1)).addAvailable("T001", "U001", new BigDecimal("10.00"));
    }

    @Test
    void shouldSkipProcessingConflictItemInBatch() throws Exception {
        PointsIssueReq first = req("10.00", "SN1", null);
        PointsIssueReq second = req("10.00", "SN2", null);
        when(idempotentHelper.tryIdempotent(eq(PointsIdempotentHelper.IdempotentBizType.ISSUE), anyString()))
                .thenReturn(idem(false, null));
        when(idempotentHelper.markProcessing(PointsIdempotentHelper.IdempotentBizType.ISSUE, "SN1"))
                .thenReturn(true);
        when(idempotentHelper.markProcessing(PointsIdempotentHelper.IdempotentBizType.ISSUE, "SN2"))
                .thenReturn(false);
        mockLockPassThrough();
        mockTransactionPassThrough();
        when(walletService.getOrCreateWallet("T001", "U001")).thenReturn(wallet());
        when(redisIdGenerator.generateIdWithPrefix("PI")).thenReturn("PI1");

        List<PointsIssueResp> resps = issueService.issuePointsBatch(List.of(first, second));

        assertEquals("PI1", resps.get(0).getFlowNo());
        assertNull(resps.get(1));
        verify(earnRecordMapper, times(1)).insertBatch(batchRecordsCaptor.capture());
        assertEquals(1, batchRecordsCaptor.getValue().size());
        verify(walletService, times(1)).addAvailable("T001", "U001", new BigDecimal("10.00"));
        verify(idempotentHelper, never()).cacheResult(eq(PointsIdempotentHelper.IdempotentBizType.ISSUE), eq("SN2"), anyString());
    }

    @Test
    void shouldRejectMixedUserCodeInBatch() {
        PointsIssueReq first = req("10.00", "SN1", null);
        PointsIssueReq second = req("10.00", "SN2", null);
        second.setUserCode("U002");

        ValidationException ex = assertThrows(ValidationException.class,
                () -> issueService.issuePointsBatch(List.of(first, second)));

        assertEquals("批量发放仅支持同一用户", ex.getMessage());
        verify(earnRecordMapper, never()).insertBatch(any());
    }

    @Test
    void shouldRejectInvalidItemInBatch() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> issueService.issuePointsBatch(List.of(req("0", "SN1", null))));

        assertEquals("points 必须大于 0", ex.getMessage());
        verify(earnRecordMapper, never()).insertBatch(any());
    }

}
