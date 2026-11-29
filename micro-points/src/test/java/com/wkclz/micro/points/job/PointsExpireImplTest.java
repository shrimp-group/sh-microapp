package com.wkclz.micro.points.job;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.points.bean.entity.PointsEarnRecord;
import com.wkclz.micro.points.bean.req.PointsConsumeReq;
import com.wkclz.micro.points.bean.resp.PointsConsumeResp;
import com.wkclz.micro.points.job.impl.PointsExpireImpl;
import com.wkclz.micro.points.mapper.PointsEarnRecordMapper;
import com.wkclz.micro.points.service.PointsConsumeService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 积分过期处理单元测试（mock Mapper 与消费服务）
 * 覆盖：空页/末页/翻页结束、单条成功/失败跳过、过期消费请求构造（orderNo=EXPIRY+flowNo）
 */
@ExtendWith(MockitoExtension.class)
class PointsExpireImplTest {

    @Mock
    private PointsEarnRecordMapper earnMapper;

    @Mock
    private PointsConsumeService consumeService;

    @InjectMocks
    private PointsExpireImpl expireImpl;

    private PointsEarnRecord expiredEarn(String flowNo, String available) {
        PointsEarnRecord record = new PointsEarnRecord();
        record.setTenantCode("T001");
        record.setUserCode("U001");
        record.setFlowNo(flowNo);
        record.setAvailablePoints(available == null ? null : new BigDecimal(available));
        return record;
    }

    @Test
    void doExecuteShouldStopWhenPageNull() {
        when(earnMapper.selectExpiredAvailable(any(), anyInt(), anyInt())).thenReturn(null);

        expireImpl.doExecute();

        verify(earnMapper, times(1)).selectExpiredAvailable(any(), anyInt(), anyInt());
    }

    @Test
    void doExecuteShouldStopWhenPageEmpty() {
        when(earnMapper.selectExpiredAvailable(any(), anyInt(), anyInt())).thenReturn(new ArrayList<>());

        expireImpl.doExecute();

        verify(earnMapper, times(1)).selectExpiredAvailable(any(), anyInt(), anyInt());
    }

    @Test
    void doExecuteShouldConsumeExpiredWithExpiryOrderNo() {
        when(earnMapper.selectExpiredAvailable(any(), anyInt(), anyInt()))
                .thenReturn(new ArrayList<>(List.of(expiredEarn("E1", "10.00"))), new ArrayList<>());
        PointsConsumeResp resp = new PointsConsumeResp();
        resp.setFlowNo("PC1");
        when(consumeService.consume(any())).thenReturn(resp);

        expireImpl.doExecute();

        ArgumentCaptor<PointsConsumeReq> captor = ArgumentCaptor.forClass(PointsConsumeReq.class);
        verify(consumeService).consume(captor.capture());
        assertEquals("EXPIRYE1", captor.getValue().getOrderNo());
        assertEquals("积分过期：E1", captor.getValue().getReason());
        assertEquals("T001", captor.getValue().getTenantCode());
        assertEquals("U001", captor.getValue().getUserCode());
        assertEquals(0, captor.getValue().getPoints().compareTo(new BigDecimal("10.00")));
    }

    @Test
    void doExecuteShouldSkipFailedConsumeAndContinue() {
        // 单页两条：第一条消费失败（余额不足），第二条成功；不满一页结束
        when(earnMapper.selectExpiredAvailable(any(), anyInt(), anyInt()))
                .thenReturn(new ArrayList<>(List.of(
                        expiredEarn("E1", "10.00"), expiredEarn("E2", "5.00"))), new ArrayList<>());
        when(consumeService.consume(any()))
                .thenThrow(new ValidationException("可用积分不足"))
                .thenReturn(new PointsConsumeResp());

        assertDoesNotThrow(() -> expireImpl.doExecute());

        verify(consumeService, times(2)).consume(any());
    }

    /** 分页大小（与 PointsExpireImpl.PAGE_LIMIT 一致） */
    private static final int PAGE_LIMIT = 100;

    @Test
    void doExecuteShouldPageThroughFullPage() {
        // 首页满 100 条触发翻页（offset += PAGE_LIMIT），次页为空结束
        List<PointsEarnRecord> fullPage = new ArrayList<>(PAGE_LIMIT);
        for (int i = 0; i < PAGE_LIMIT; i++) {
            fullPage.add(expiredEarn("E" + i, "1.00"));
        }
        when(earnMapper.selectExpiredAvailable(any(), anyInt(), anyInt()))
                .thenReturn(fullPage, new ArrayList<>());
        when(consumeService.consume(any())).thenReturn(new PointsConsumeResp());

        expireImpl.doExecute();

        verify(earnMapper, times(2)).selectExpiredAvailable(any(), anyInt(), anyInt());
        verify(consumeService, times(PAGE_LIMIT)).consume(any());
    }

}
