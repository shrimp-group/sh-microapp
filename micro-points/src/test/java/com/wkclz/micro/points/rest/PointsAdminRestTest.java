package com.wkclz.micro.points.rest;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.micro.points.bean.entity.PointsConsumeRecord;
import com.wkclz.micro.points.bean.entity.PointsDeductionRecord;
import com.wkclz.micro.points.bean.entity.PointsEarnRecord;
import com.wkclz.micro.points.bean.entity.PointsWallet;
import com.wkclz.micro.points.bean.req.PointsConsumePageReq;
import com.wkclz.micro.points.bean.req.PointsEarnPageReq;
import com.wkclz.micro.points.bean.req.PointsIssueReq;
import com.wkclz.micro.points.bean.req.PointsReconcileReq;
import com.wkclz.micro.points.bean.req.PointsWalletQueryReq;
import com.wkclz.micro.points.bean.resp.PointsConsumeDeductionResp;
import com.wkclz.micro.points.bean.resp.PointsConsumeRecordResp;
import com.wkclz.micro.points.bean.resp.PointsEarnRecordResp;
import com.wkclz.micro.points.bean.resp.PointsIssueResp;
import com.wkclz.micro.points.bean.resp.PointsReconcileResp;
import com.wkclz.micro.points.bean.resp.PointsWalletResp;
import com.wkclz.micro.points.mapper.PointsConsumeRecordMapper;
import com.wkclz.micro.points.mapper.PointsDeductionRecordMapper;
import com.wkclz.micro.points.mapper.PointsEarnRecordMapper;
import com.wkclz.micro.points.service.PointsIssueService;
import com.wkclz.micro.points.service.PointsReconcileService;
import com.wkclz.micro.points.service.PointsWalletService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 积分运营端 REST 单元测试（mockStatic 登录态 + mock Service/Mapper）
 * 覆盖：管理员发放（强制 ADMIN_ISSUE）、钱包/流水分页、扣减明细（空页/含 null 积分）、对账查询
 */
@ExtendWith(MockitoExtension.class)
class PointsAdminRestTest {

    @Mock
    private PointsIssueService issueService;
    @Mock
    private PointsWalletService walletService;
    @Mock
    private PointsEarnRecordMapper earnMapper;
    @Mock
    private PointsConsumeRecordMapper consumeMapper;
    @Mock
    private PointsDeductionRecordMapper deductionMapper;
    @Mock
    private PointsReconcileService reconcileService;

    @InjectMocks
    private PointsAdminRest adminRest;

    private void mockIdentity(MockedStatic<IdentityContext> identity) {
        identity.when(IdentityContext::getTenantCode).thenReturn("T001");
        identity.when(IdentityContext::getUserCode).thenReturn("ADMIN");
    }

    private Page<PointsEarnRecord> earnRecordPage() {
        PointsEarnRecord record = new PointsEarnRecord();
        record.setFlowNo("E1");
        Page<PointsEarnRecord> page = new Page<>(1, 10);
        page.addAll(List.of(record));
        page.setTotal(1);
        return page;
    }

    private Page<PointsConsumeRecord> consumeRecordPage(PointsConsumeRecord... records) {
        Page<PointsConsumeRecord> page = new Page<>(1, 10);
        page.addAll(List.of(records));
        page.setTotal(records.length);
        return page;
    }

    private PointsConsumeRecord consumeRecord(String orderNo) {
        PointsConsumeRecord record = new PointsConsumeRecord();
        record.setFlowNo("PC-" + orderNo);
        record.setOrderNo(orderNo);
        record.setPoints(new BigDecimal("10.00"));
        record.setStatus("DEDUCTED");
        record.setConsumeTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        return record;
    }

    private PointsDeductionRecord action(String flowNo, String points) {
        PointsDeductionRecord record = new PointsDeductionRecord();
        record.setFlowNo(flowNo);
        record.setDeductionPoints(points == null ? null : new BigDecimal(points));
        record.setStatus("COMPLETED");
        return record;
    }

    @Test
    void adminIssueShouldForceAdminIssueTypeAndLoginTenant() {
        try (MockedStatic<IdentityContext> identity = mockStatic(IdentityContext.class)) {
            mockIdentity(identity);
            PointsIssueReq req = new PointsIssueReq();
            req.setUserCode("U001");
            req.setPoints(new BigDecimal("10.00"));
            req.setSourceNo("SN1");
            req.setPointSourceType("ISSUANCE");
            req.setTenantCode("FAKE");
            PointsIssueResp resp = new PointsIssueResp();
            resp.setFlowNo("PI1");
            when(issueService.issuePoints(any(PointsIssueReq.class))).thenReturn(resp);

            R<PointsIssueResp> result = adminRest.adminIssue(req);

            assertEquals("PI1", result.getData().getFlowNo());
            ArgumentCaptor<PointsIssueReq> captor = ArgumentCaptor.forClass(PointsIssueReq.class);
            verify(issueService).issuePoints(captor.capture());
            assertEquals("ADMIN_ISSUE", captor.getValue().getPointSourceType());
            assertEquals("T001", captor.getValue().getTenantCode());
        }
    }

    @Test
    void adminWalletShouldReturnBalances() {
        try (MockedStatic<IdentityContext> identity = mockStatic(IdentityContext.class)) {
            mockIdentity(identity);
            PointsWalletQueryReq req = new PointsWalletQueryReq();
            req.setUserCode("U001");
            PointsWallet wallet = new PointsWallet();
            wallet.setUserCode("U001");
            wallet.setAvailablePoints(new BigDecimal("10.50"));
            wallet.setFrozenPoints(BigDecimal.ZERO);
            wallet.setTotalEarnedPoints(new BigDecimal("100.00"));
            when(walletService.getOrCreateWallet("T001", "U001")).thenReturn(wallet);

            R<PointsWalletResp> result = adminRest.adminWallet(req);

            assertEquals(0, result.getData().getAvailablePoints().compareTo(new BigDecimal("10.50")));
        }
    }

    @Test
    void adminWalletShouldNormalizeNullBalancesToZero() {
        try (MockedStatic<IdentityContext> identity = mockStatic(IdentityContext.class)) {
            mockIdentity(identity);
            PointsWalletQueryReq req = new PointsWalletQueryReq();
            req.setUserCode("U001");
            when(walletService.getOrCreateWallet("T001", "U001")).thenReturn(new PointsWallet());

            R<PointsWalletResp> result = adminRest.adminWallet(req);

            assertEquals(0, result.getData().getAvailablePoints().compareTo(BigDecimal.ZERO));
            assertEquals(0, result.getData().getFrozenPoints().compareTo(BigDecimal.ZERO));
            assertEquals(0, result.getData().getTotalEarnedPoints().compareTo(BigDecimal.ZERO));
        }
    }

    @Test
    void adminEarnPageShouldUseLoginTenantAndParamUserCode() {
        try (MockedStatic<IdentityContext> identity = mockStatic(IdentityContext.class)) {
            mockIdentity(identity);
            PointsEarnPageReq req = new PointsEarnPageReq();
            req.setCurrent(1L);
            req.setSize(10L);
            req.setUserCode("U001");
            when(earnMapper.selectByEntity(any(PointsEarnRecord.class))).thenReturn(earnRecordPage());

            R<PageData<PointsEarnRecordResp>> result = adminRest.adminEarnPage(req);

            assertEquals(1, result.getData().getRecords().size());
            ArgumentCaptor<PointsEarnRecord> captor = ArgumentCaptor.forClass(PointsEarnRecord.class);
            verify(earnMapper).selectByEntity(captor.capture());
            assertEquals("T001", captor.getValue().getTenantCode());
            assertEquals("U001", captor.getValue().getUserCode());
        }
    }

    @Test
    void adminConsumePageShouldUseLoginTenantAndParamUserCode() {
        try (MockedStatic<IdentityContext> identity = mockStatic(IdentityContext.class)) {
            mockIdentity(identity);
            PointsConsumePageReq req = new PointsConsumePageReq();
            req.setCurrent(1L);
            req.setSize(10L);
            req.setUserCode("U001");
            when(consumeMapper.selectByEntity(any(PointsConsumeRecord.class)))
                    .thenReturn(consumeRecordPage(consumeRecord("O1")));

            R<PageData<PointsConsumeRecordResp>> result = adminRest.adminConsumePage(req);

            assertEquals(1, result.getData().getRecords().size());
            ArgumentCaptor<PointsConsumeRecord> captor = ArgumentCaptor.forClass(PointsConsumeRecord.class);
            verify(consumeMapper).selectByEntity(captor.capture());
            assertEquals("T001", captor.getValue().getTenantCode());
            assertEquals("U001", captor.getValue().getUserCode());
        }
    }

    @Test
    void adminConsumeDeductionPageShouldReturnEmptyWhenNoConsumeRecords() {
        try (MockedStatic<IdentityContext> identity = mockStatic(IdentityContext.class)) {
            mockIdentity(identity);
            PointsConsumePageReq req = new PointsConsumePageReq();
            req.setUserCode("U001");
            when(consumeMapper.selectByEntity(any(PointsConsumeRecord.class)))
                    .thenReturn(consumeRecordPage());

            R<List<PointsConsumeDeductionResp>> result = adminRest.adminConsumeDeductionPage(req);

            assertTrue(result.getData().isEmpty());
        }
    }

    @Test
    void adminConsumeDeductionPageShouldAggregateDeductions() {
        try (MockedStatic<IdentityContext> identity = mockStatic(IdentityContext.class)) {
            mockIdentity(identity);
            PointsConsumePageReq req = new PointsConsumePageReq();
            req.setUserCode("U001");
            when(consumeMapper.selectByEntity(any(PointsConsumeRecord.class)))
                    .thenReturn(consumeRecordPage(consumeRecord("O1"), consumeRecord("O2")));
            when(deductionMapper.selectCompletedActionsByOrderNo("T001", "O1"))
                    .thenReturn(List.of(action("PDA1", "3.00"), action("PDA2", null)));
            when(deductionMapper.selectCompletedActionsByOrderNo("T001", "O2")).thenReturn(null);

            R<List<PointsConsumeDeductionResp>> result = adminRest.adminConsumeDeductionPage(req);

            assertEquals(2, result.getData().size());
            PointsConsumeDeductionResp first = result.getData().get(0);
            assertEquals("PC-O1", first.getConsumeFlowNo());
            assertEquals("O1", first.getOrderNo());
            assertEquals(0, first.getDeductedSum().compareTo(new BigDecimal("3.00")));
            PointsConsumeDeductionResp second = result.getData().get(1);
            assertTrue(second.getDeductions().isEmpty());
            assertEquals(0, second.getDeductedSum().compareTo(BigDecimal.ZERO));
        }
    }

    @Test
    void adminReconcileShouldForceLoginTenant() {
        try (MockedStatic<IdentityContext> identity = mockStatic(IdentityContext.class)) {
            mockIdentity(identity);
            PointsReconcileReq req = new PointsReconcileReq();
            req.setUserCode("U001");
            PointsReconcileResp reconcileResp = new PointsReconcileResp();
            reconcileResp.setStatus("一致");
            when(reconcileService.reconcile(any(PointsReconcileReq.class)))
                    .thenReturn(List.of(reconcileResp));

            R<List<PointsReconcileResp>> result = adminRest.adminReconcile(req);

            assertEquals("一致", result.getData().get(0).getStatus());
            ArgumentCaptor<PointsReconcileReq> captor = ArgumentCaptor.forClass(PointsReconcileReq.class);
            verify(reconcileService).reconcile(captor.capture());
            assertEquals("T001", captor.getValue().getTenantCode());
        }
    }

}
