package com.wkclz.micro.points.rest;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.micro.points.bean.entity.PointsConsumeRecord;
import com.wkclz.micro.points.bean.entity.PointsEarnRecord;
import com.wkclz.micro.points.bean.entity.PointsWallet;
import com.wkclz.micro.points.bean.req.PointsConsumePageReq;
import com.wkclz.micro.points.bean.req.PointsEarnPageReq;
import com.wkclz.micro.points.bean.req.PointsTrialReq;
import com.wkclz.micro.points.bean.resp.PointsConsumeRecordResp;
import com.wkclz.micro.points.bean.resp.PointsEarnRecordResp;
import com.wkclz.micro.points.bean.resp.PointsTrialResp;
import com.wkclz.micro.points.bean.resp.PointsWalletResp;
import com.wkclz.micro.points.mapper.PointsConsumeRecordMapper;
import com.wkclz.micro.points.mapper.PointsEarnRecordMapper;
import com.wkclz.micro.points.service.PointsTrialService;
import com.wkclz.micro.points.service.PointsWalletService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.MockedStatic;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 积分 C 端 REST 单元测试（mockStatic 登录态 + mock Service/Mapper）
 * 覆盖：钱包查询（null 归零）、获取/消费流水分页、积分试算的登录态强制填充
 */
@ExtendWith(MockitoExtension.class)
class PointsRestTest {

    @Mock
    private PointsWalletService walletService;
    @Mock
    private PointsTrialService trialService;
    @Mock
    private PointsEarnRecordMapper earnMapper;
    @Mock
    private PointsConsumeRecordMapper consumeMapper;

    @InjectMocks
    private PointsRest pointsRest;

    private void mockIdentity(MockedStatic<IdentityContext> identity) {
        identity.when(IdentityContext::getTenantCode).thenReturn("T001");
        identity.when(IdentityContext::getUserCode).thenReturn("U001");
    }

    private Page<PointsEarnRecord> earnRecordPage() {
        PointsEarnRecord record = new PointsEarnRecord();
        record.setFlowNo("E1");
        record.setPoints(new BigDecimal("10.00"));
        Page<PointsEarnRecord> page = new Page<>(1, 10);
        page.addAll(List.of(record));
        page.setTotal(1);
        return page;
    }

    private Page<PointsConsumeRecord> consumeRecordPage() {
        PointsConsumeRecord record = new PointsConsumeRecord();
        record.setFlowNo("PC1");
        record.setOrderNo("O1");
        record.setPoints(new BigDecimal("10.00"));
        record.setStatus("FROZEN");
        Page<PointsConsumeRecord> page = new Page<>(1, 10);
        page.addAll(List.of(record));
        page.setTotal(1);
        return page;
    }

    @Test
    void walletShouldReturnBalances() {
        try (MockedStatic<IdentityContext> identity = org.mockito.Mockito.mockStatic(IdentityContext.class)) {
            mockIdentity(identity);
            PointsWallet wallet = new PointsWallet();
            wallet.setUserCode("U001");
            wallet.setAvailablePoints(new BigDecimal("10.50"));
            wallet.setFrozenPoints(new BigDecimal("2.00"));
            wallet.setTotalEarnedPoints(new BigDecimal("100.00"));
            when(walletService.getOrCreateWallet("T001", "U001")).thenReturn(wallet);

            R<PointsWalletResp> result = pointsRest.wallet();

            assertEquals("U001", result.getData().getUserCode());
            assertEquals(0, result.getData().getAvailablePoints().compareTo(new BigDecimal("10.50")));
            assertEquals(0, result.getData().getFrozenPoints().compareTo(new BigDecimal("2.00")));
            assertEquals(0, result.getData().getTotalEarnedPoints().compareTo(new BigDecimal("100.00")));
        }
    }

    @Test
    void walletShouldNormalizeNullBalancesToZero() {
        try (MockedStatic<IdentityContext> identity = org.mockito.Mockito.mockStatic(IdentityContext.class)) {
            mockIdentity(identity);
            when(walletService.getOrCreateWallet("T001", "U001")).thenReturn(new PointsWallet());

            R<PointsWalletResp> result = pointsRest.wallet();

            assertEquals(0, result.getData().getAvailablePoints().compareTo(BigDecimal.ZERO));
            assertEquals(0, result.getData().getFrozenPoints().compareTo(BigDecimal.ZERO));
            assertEquals(0, result.getData().getTotalEarnedPoints().compareTo(BigDecimal.ZERO));
        }
    }

    @Test
    void earnPageShouldForceLoginIdentity() {
        try (MockedStatic<IdentityContext> identity = org.mockito.Mockito.mockStatic(IdentityContext.class)) {
            mockIdentity(identity);
            PointsEarnPageReq req = new PointsEarnPageReq();
            req.setCurrent(1L);
            req.setSize(10L);
            req.setUserCode("FAKE");
            req.setTenantCode("FAKE");
            when(earnMapper.selectByEntity(any(PointsEarnRecord.class))).thenReturn(earnRecordPage());

            R<PageData<PointsEarnRecordResp>> result = pointsRest.earnPage(req);

            assertEquals(1, result.getData().getRecords().size());
            assertEquals("E1", result.getData().getRecords().get(0).getFlowNo());

            org.mockito.ArgumentCaptor<PointsEarnRecord> captor =
                    org.mockito.ArgumentCaptor.forClass(PointsEarnRecord.class);
            verify(earnMapper).selectByEntity(captor.capture());
            assertEquals("T001", captor.getValue().getTenantCode());
            assertEquals("U001", captor.getValue().getUserCode());
        }
    }

    @Test
    void consumePageShouldForceLoginIdentity() {
        try (MockedStatic<IdentityContext> identity = org.mockito.Mockito.mockStatic(IdentityContext.class)) {
            mockIdentity(identity);
            PointsConsumePageReq req = new PointsConsumePageReq();
            req.setCurrent(1L);
            req.setSize(10L);
            when(consumeMapper.selectByEntity(any(PointsConsumeRecord.class))).thenReturn(consumeRecordPage());

            R<PageData<PointsConsumeRecordResp>> result = pointsRest.consumePage(req);

            assertEquals(1, result.getData().getRecords().size());
            assertEquals("PC1", result.getData().getRecords().get(0).getFlowNo());

            org.mockito.ArgumentCaptor<PointsConsumeRecord> captor =
                    org.mockito.ArgumentCaptor.forClass(PointsConsumeRecord.class);
            verify(consumeMapper).selectByEntity(captor.capture());
            assertEquals("T001", captor.getValue().getTenantCode());
            assertEquals("U001", captor.getValue().getUserCode());
        }
    }

    @Test
    void trialShouldForceLoginIdentity() {
        try (MockedStatic<IdentityContext> identity = org.mockito.Mockito.mockStatic(IdentityContext.class)) {
            mockIdentity(identity);
            PointsTrialReq req = new PointsTrialReq();
            req.setPaymentAmount(new BigDecimal("10.00"));
            PointsTrialResp trialResp = new PointsTrialResp();
            trialResp.setDeductAmount(new BigDecimal("10.00"));
            when(trialService.trial(any(PointsTrialReq.class))).thenReturn(trialResp);

            R<PointsTrialResp> result = pointsRest.trial(req);

            assertNotNull(result.getData());
            verify(trialService).trial(any(PointsTrialReq.class));

            org.mockito.ArgumentCaptor<PointsTrialReq> captor =
                    org.mockito.ArgumentCaptor.forClass(PointsTrialReq.class);
            verify(trialService).trial(captor.capture());
            assertEquals("T001", captor.getValue().getTenantCode());
            assertEquals("U001", captor.getValue().getUserCode());
        }
    }

}
