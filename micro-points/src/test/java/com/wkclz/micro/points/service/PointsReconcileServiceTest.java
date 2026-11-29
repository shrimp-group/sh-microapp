package com.wkclz.micro.points.service;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.points.bean.entity.PointsConsumeRecord;
import com.wkclz.micro.points.bean.entity.PointsDeductionRecord;
import com.wkclz.micro.points.bean.req.PointsReconcileReq;
import com.wkclz.micro.points.bean.resp.PointsReconcileResp;
import com.wkclz.micro.points.mapper.PointsConsumeRecordMapper;
import com.wkclz.micro.points.mapper.PointsDeductionRecordMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * 积分对账服务单元测试（mock Mapper）
 * 覆盖：参数校验、差异计算（null 归零）、对账状态判定（异常待处理/冻结中/异常/一致/不一致/未知状态）
 */
@ExtendWith(MockitoExtension.class)
class PointsReconcileServiceTest {

    @Mock
    private PointsConsumeRecordMapper consumeMapper;

    @Mock
    private PointsDeductionRecordMapper deductionMapper;

    @InjectMocks
    private PointsReconcileService reconcileService;

    private PointsReconcileReq req() {
        PointsReconcileReq req = new PointsReconcileReq();
        req.setTenantCode("T001");
        req.setUserCode("U001");
        return req;
    }

    private PointsConsumeRecord consume(String status, String points, String orderNo) {
        PointsConsumeRecord record = new PointsConsumeRecord();
        record.setTenantCode("T001");
        record.setUserCode("U001");
        record.setFlowNo("PC-" + orderNo);
        record.setOrderNo(orderNo);
        record.setPoints(points == null ? null : new BigDecimal(points));
        record.setStatus(status);
        return record;
    }

    private PointsDeductionRecord task(String status) {
        PointsDeductionRecord record = new PointsDeductionRecord();
        record.setFlowNo("PD1");
        record.setStatus(status);
        return record;
    }

    @Test
    void reconcileShouldRejectBlankTenantCode() {
        PointsReconcileReq bad = req();
        bad.setTenantCode(" ");
        ValidationException ex = assertThrows(ValidationException.class, () -> reconcileService.reconcile(bad));
        assertEquals("租户编码不能为空", ex.getMessage());
    }

    @Test
    void reconcileShouldRejectBlankUserCode() {
        PointsReconcileReq bad = req();
        bad.setUserCode(null);
        ValidationException ex = assertThrows(ValidationException.class, () -> reconcileService.reconcile(bad));
        assertEquals("用户编码不能为空", ex.getMessage());
    }

    @Test
    void reconcileShouldReturnEmptyWhenNoConsumeRecords() {
        when(consumeMapper.selectByUserCodeAndTimeRange(eq("T001"), eq("U001"), any(), any()))
                .thenReturn(List.of());

        List<PointsReconcileResp> result = reconcileService.reconcile(req());

        assertEquals(0, result.size());
    }

    @Test
    void reconcileShouldMarkPendingFrozenAsConsistent() {
        when(consumeMapper.selectByUserCodeAndTimeRange(eq("T001"), eq("U001"), any(), any()))
                .thenReturn(List.of(consume("FROZEN", "10.00", "O1")));
        when(deductionMapper.sumCompletedDeductionPointsByOrderNo("T001", "O1")).thenReturn(null);
        when(deductionMapper.selectTaskRecordByOrderNo("T001", "O1")).thenReturn(task("PENDING"));

        List<PointsReconcileResp> result = reconcileService.reconcile(req());

        assertEquals(1, result.size());
        assertEquals("冻结中", result.get(0).getStatus());
        assertEquals(0, result.get(0).getDiff().compareTo(new BigDecimal("10.00")));
    }

    @Test
    void reconcileShouldMarkFrozenWithoutPendingTaskAsAbnormal() {
        when(consumeMapper.selectByUserCodeAndTimeRange(eq("T001"), eq("U001"), any(), any()))
                .thenReturn(List.of(consume("FROZEN", "10.00", "O1")));
        when(deductionMapper.sumCompletedDeductionPointsByOrderNo("T001", "O1"))
                .thenReturn(BigDecimal.ZERO);
        when(deductionMapper.selectTaskRecordByOrderNo("T001", "O1")).thenReturn(null);

        List<PointsReconcileResp> result = reconcileService.reconcile(req());

        assertEquals("异常", result.get(0).getStatus());
    }

    @Test
    void reconcileShouldMarkDeductedWithZeroDiffAsConsistent() {
        when(consumeMapper.selectByUserCodeAndTimeRange(eq("T001"), eq("U001"), any(), any()))
                .thenReturn(List.of(consume("DEDUCTED", "10.00", "O1")));
        when(deductionMapper.sumCompletedDeductionPointsByOrderNo("T001", "O1"))
                .thenReturn(new BigDecimal("10.00"));
        when(deductionMapper.selectTaskRecordByOrderNo("T001", "O1")).thenReturn(task("PROCESSED"));

        List<PointsReconcileResp> result = reconcileService.reconcile(req());

        assertEquals("一致", result.get(0).getStatus());
        assertEquals(0, result.get(0).getDiff().compareTo(BigDecimal.ZERO));
    }

    @Test
    void reconcileShouldMarkDeductedWithDiffAsInconsistent() {
        when(consumeMapper.selectByUserCodeAndTimeRange(eq("T001"), eq("U001"), any(), any()))
                .thenReturn(List.of(consume("DEDUCTED", "10.00", "O1")));
        when(deductionMapper.sumCompletedDeductionPointsByOrderNo("T001", "O1"))
                .thenReturn(new BigDecimal("6.00"));
        when(deductionMapper.selectTaskRecordByOrderNo("T001", "O1")).thenReturn(task("PROCESSED"));

        List<PointsReconcileResp> result = reconcileService.reconcile(req());

        assertEquals("不一致", result.get(0).getStatus());
    }

    @Test
    void reconcileShouldMarkPartialTaskAsPendingAbnormal() {
        when(consumeMapper.selectByUserCodeAndTimeRange(eq("T001"), eq("U001"), any(), any()))
                .thenReturn(List.of(consume("DEDUCTED", "10.00", "O1")));
        when(deductionMapper.sumCompletedDeductionPointsByOrderNo("T001", "O1"))
                .thenReturn(new BigDecimal("6.00"));
        when(deductionMapper.selectTaskRecordByOrderNo("T001", "O1")).thenReturn(task("PARTIAL"));

        List<PointsReconcileResp> result = reconcileService.reconcile(req());

        assertEquals("异常待处理", result.get(0).getStatus());
    }

    @Test
    void reconcileShouldMarkUnknownStatusAsAbnormal() {
        when(consumeMapper.selectByUserCodeAndTimeRange(eq("T001"), eq("U001"), any(), any()))
                .thenReturn(List.of(consume("WEIRD", null, "O1")));
        when(deductionMapper.sumCompletedDeductionPointsByOrderNo("T001", "O1")).thenReturn(null);
        when(deductionMapper.selectTaskRecordByOrderNo("T001", "O1")).thenReturn(null);

        List<PointsReconcileResp> result = reconcileService.reconcile(req());

        assertEquals("异常", result.get(0).getStatus());
        // 消费积分为 null 按 0 计算
        assertEquals(0, result.get(0).getPoints().compareTo(BigDecimal.ZERO));
    }

    @Test
    void reconcileShouldHandleMultipleRecords() {
        when(consumeMapper.selectByUserCodeAndTimeRange(eq("T001"), eq("U001"), any(), any()))
                .thenReturn(List.of(
                        consume("FROZEN", "10.00", "O1"),
                        consume("DEDUCTED", "8.00", "O2")));
        when(deductionMapper.sumCompletedDeductionPointsByOrderNo("T001", "O1"))
                .thenReturn(BigDecimal.ZERO);
        when(deductionMapper.sumCompletedDeductionPointsByOrderNo("T001", "O2"))
                .thenReturn(new BigDecimal("8.00"));
        when(deductionMapper.selectTaskRecordByOrderNo("T001", "O1")).thenReturn(task("PENDING"));
        when(deductionMapper.selectTaskRecordByOrderNo("T001", "O2")).thenReturn(task("PROCESSED"));

        List<PointsReconcileResp> result = reconcileService.reconcile(req());

        assertEquals(2, result.size());
        assertEquals("冻结中", result.get(0).getStatus());
        assertEquals("一致", result.get(1).getStatus());
    }

}
