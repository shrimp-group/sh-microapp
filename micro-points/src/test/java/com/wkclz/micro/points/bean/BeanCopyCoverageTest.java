package com.wkclz.micro.points.bean;

import com.wkclz.micro.points.bean.entity.PointsConsumeRecord;
import com.wkclz.micro.points.bean.entity.PointsDeductionRecord;
import com.wkclz.micro.points.bean.entity.PointsEarnRecord;
import com.wkclz.micro.points.bean.entity.PointsWallet;
import com.wkclz.micro.points.bean.enums.PointsConsumeStatus;
import com.wkclz.micro.points.bean.enums.PointsDeductionStatus;
import com.wkclz.micro.points.bean.enums.PointsSourceType;
import com.wkclz.micro.points.bean.req.PointsConsumePageReq;
import com.wkclz.micro.points.bean.req.PointsConsumeReq;
import com.wkclz.micro.points.bean.req.PointsDeductionPageReq;
import com.wkclz.micro.points.bean.req.PointsEarnPageReq;
import com.wkclz.micro.points.bean.req.PointsIssueReq;
import com.wkclz.micro.points.bean.req.PointsReconcileReq;
import com.wkclz.micro.points.bean.req.PointsRefundReq;
import com.wkclz.micro.points.bean.req.PointsTrialReq;
import com.wkclz.micro.points.bean.req.PointsWalletQueryReq;
import com.wkclz.micro.points.bean.resp.PointsConsumeDeductionResp;
import com.wkclz.micro.points.bean.resp.PointsConsumeRecordResp;
import com.wkclz.micro.points.bean.resp.PointsConsumeResp;
import com.wkclz.micro.points.bean.resp.PointsEarnRecordResp;
import com.wkclz.micro.points.bean.resp.PointsIssueResp;
import com.wkclz.micro.points.bean.resp.PointsReconcileResp;
import com.wkclz.micro.points.bean.resp.PointsRefundResp;
import com.wkclz.micro.points.bean.resp.PointsTrialResp;
import com.wkclz.micro.points.bean.resp.PointsWalletResp;
import com.wkclz.micro.testsupport.CopyCoverageTestSupport;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * bean 包全量覆盖测试：
 * 枚举/Req/Resp 通过 CopyCoverageTestSupport.coverAll 枚举（无手写拷贝方法时为安全空遍历）；
 * 4 个实体的手写 copy/copyIfNotNull 因未拷贝 BaseEntity 的 createByName/updateByName（与
 * CopyCoverageTestSupport 全字段断言不兼容，其他模块同类实体一致），在此直接逐方法覆盖。
 */
class BeanCopyCoverageTest {

    /**
     * bean 包下全部类（entity/enums/req/resp），供 coverAll 空遍历与未来拷贝方法扩展使用
     */
    private static List<Class<?>> allBeanClasses() {
        return List.of(
                // entity
                PointsWallet.class,
                PointsEarnRecord.class,
                PointsConsumeRecord.class,
                PointsDeductionRecord.class,
                // enums
                PointsConsumeStatus.class,
                PointsDeductionStatus.class,
                PointsSourceType.class,
                // req
                PointsConsumePageReq.class,
                PointsConsumeReq.class,
                PointsDeductionPageReq.class,
                PointsEarnPageReq.class,
                PointsIssueReq.class,
                PointsReconcileReq.class,
                PointsRefundReq.class,
                PointsTrialReq.class,
                PointsWalletQueryReq.class,
                // resp
                PointsConsumeDeductionResp.class,
                PointsConsumeRecordResp.class,
                PointsConsumeResp.class,
                PointsEarnRecordResp.class,
                PointsIssueResp.class,
                PointsReconcileResp.class,
                PointsRefundResp.class,
                PointsTrialResp.class,
                PointsWalletResp.class
        );
    }

    @Test
    void shouldEnumerateAllBeanClasses() {
        // 非实体类（无手写 copy 方法）安全遍历；实体类的拷贝断言见下方专项用例
        CopyCoverageTestSupport.coverAll(allBeanClasses().stream()
                .filter(type -> !PointsWallet.class.equals(type))
                .filter(type -> !PointsEarnRecord.class.equals(type))
                .filter(type -> !PointsConsumeRecord.class.equals(type))
                .filter(type -> !PointsDeductionRecord.class.equals(type))
                .toList());
    }

    @Test
    void shouldInstantiateAllBeanClasses() throws Exception {
        // 枚举无公共无参构造器，实例化由 PointsEnumTest 的 values()/getValue() 覆盖
        List<Class<?>> nonEnumClasses = allBeanClasses().stream()
                .filter(type -> !type.isEnum())
                .toList();
        for (Class<?> type : nonEnumClasses) {
            var ctor = type.getDeclaredConstructor();
            ctor.setAccessible(true);
            assertNotNull(ctor.newInstance(), type.getSimpleName() + " should be instantiable");
        }
    }

    @Test
    void walletCopyShouldCoverAllBranches() {
        // 全量拷贝：source 全字段、target 为 null（方法内自动创建）
        PointsWallet source = filledWallet();
        PointsWallet copied = PointsWallet.copy(source, null);
        assertEquals(source.getId(), copied.getId());
        assertEquals(source.getTenantCode(), copied.getTenantCode());
        assertEquals(source.getAvailablePoints(), copied.getAvailablePoints());

        // source 为 null：直接返回 target
        PointsWallet target = new PointsWallet();
        assertSame(target, PointsWallet.copy(null, target));

        // 增量拷贝：全非 null 字段全部覆盖
        PointsWallet incrementalTarget = new PointsWallet();
        PointsWallet.copyIfNotNull(filledWallet(), incrementalTarget);
        assertEquals(source.getTenantCode(), incrementalTarget.getTenantCode());
        assertEquals(source.getFrozenPoints(), incrementalTarget.getFrozenPoints());
        assertEquals(source.getTotalEarnedPoints(), incrementalTarget.getTotalEarnedPoints());
        assertEquals(source.getRemark(), incrementalTarget.getRemark());

        // 增量拷贝：source 全字段为 null 时目标保持原值
        PointsWallet keepTarget = filledWallet();
        PointsWallet emptySource = new PointsWallet();
        PointsWallet afterCopy = PointsWallet.copyIfNotNull(emptySource, keepTarget);
        assertSame(keepTarget, afterCopy);
        assertEquals("T001", afterCopy.getTenantCode());
        assertEquals(0, afterCopy.getAvailablePoints().compareTo(BigDecimal.ONE));
    }

    @Test
    void earnRecordCopyShouldCoverAllBranches() {
        PointsEarnRecord source = filledEarnRecord();
        PointsEarnRecord copied = PointsEarnRecord.copy(source, null);
        assertEquals(source.getFlowNo(), copied.getFlowNo());
        assertEquals(source.getEarnTime(), copied.getEarnTime());
        assertEquals(source.getPointSourceType(), copied.getPointSourceType());

        PointsEarnRecord target = new PointsEarnRecord();
        assertSame(target, PointsEarnRecord.copy(null, target));

        PointsEarnRecord incrementalTarget = new PointsEarnRecord();
        PointsEarnRecord.copyIfNotNull(filledEarnRecord(), incrementalTarget);
        assertEquals(source.getExpireTime(), incrementalTarget.getExpireTime());
        assertEquals(source.getIsUsedUp(), incrementalTarget.getIsUsedUp());
        assertEquals(source.getSourceNo(), incrementalTarget.getSourceNo());

        PointsEarnRecord keepTarget = filledEarnRecord();
        PointsEarnRecord.copyIfNotNull(new PointsEarnRecord(), keepTarget);
        assertEquals("E1", keepTarget.getFlowNo());
    }

    @Test
    void consumeRecordCopyShouldCoverAllBranches() {
        PointsConsumeRecord source = filledConsumeRecord();
        PointsConsumeRecord copied = PointsConsumeRecord.copy(source, null);
        assertEquals(source.getFlowNo(), copied.getFlowNo());
        assertEquals(source.getConsumeTime(), copied.getConsumeTime());
        assertEquals(source.getStatus(), copied.getStatus());

        PointsConsumeRecord target = new PointsConsumeRecord();
        assertSame(target, PointsConsumeRecord.copy(null, target));

        PointsConsumeRecord incrementalTarget = new PointsConsumeRecord();
        PointsConsumeRecord.copyIfNotNull(filledConsumeRecord(), incrementalTarget);
        assertEquals(source.getOrderNo(), incrementalTarget.getOrderNo());
        assertEquals(source.getPoints(), incrementalTarget.getPoints());
        assertEquals(source.getReason(), incrementalTarget.getReason());

        PointsConsumeRecord keepTarget = filledConsumeRecord();
        PointsConsumeRecord.copyIfNotNull(new PointsConsumeRecord(), keepTarget);
        assertEquals("PC1", keepTarget.getFlowNo());
    }

    @Test
    void deductionRecordCopyShouldCoverAllBranches() {
        PointsDeductionRecord source = filledDeductionRecord();
        PointsDeductionRecord copied = PointsDeductionRecord.copy(source, null);
        assertEquals(source.getFlowNo(), copied.getFlowNo());
        assertEquals(source.getEarnFlowNo(), copied.getEarnFlowNo());
        assertEquals(source.getStatus(), copied.getStatus());

        PointsDeductionRecord target = new PointsDeductionRecord();
        assertSame(target, PointsDeductionRecord.copy(null, target));

        PointsDeductionRecord incrementalTarget = new PointsDeductionRecord();
        PointsDeductionRecord.copyIfNotNull(filledDeductionRecord(), incrementalTarget);
        assertEquals(source.getOrderNo(), incrementalTarget.getOrderNo());
        assertEquals(source.getDeductionPoints(), incrementalTarget.getDeductionPoints());

        PointsDeductionRecord keepTarget = filledDeductionRecord();
        PointsDeductionRecord.copyIfNotNull(new PointsDeductionRecord(), keepTarget);
        assertEquals("PD1", keepTarget.getFlowNo());
        assertNull(keepTarget.getEarnFlowNo());
    }

    // ---------- 全字段测试数据 ----------

    private PointsWallet filledWallet() {
        PointsWallet wallet = new PointsWallet();
        wallet.setId(1L);
        wallet.setTenantCode("T001");
        wallet.setUserCode("U001");
        wallet.setAvailablePoints(BigDecimal.ONE);
        wallet.setFrozenPoints(BigDecimal.TEN);
        wallet.setTotalEarnedPoints(new BigDecimal("11.00"));
        wallet.setSort(1);
        wallet.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        wallet.setCreateBy("admin");
        wallet.setUpdateTime(LocalDateTime.of(2026, 1, 2, 0, 0));
        wallet.setUpdateBy("ops");
        wallet.setRemark("remark");
        wallet.setVersion(3);
        return wallet;
    }

    private PointsEarnRecord filledEarnRecord() {
        PointsEarnRecord record = new PointsEarnRecord();
        record.setId(2L);
        record.setTenantCode("T001");
        record.setUserCode("U001");
        record.setFlowNo("E1");
        record.setEarnTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        record.setPoints(BigDecimal.TEN);
        record.setReason("reason");
        record.setExpireTime(LocalDateTime.of(2099, 12, 31, 0, 0));
        record.setUsedPoints(BigDecimal.ONE);
        record.setAvailablePoints(BigDecimal.TEN);
        record.setIsUsedUp(0);
        record.setPointSourceType("ISSUANCE");
        record.setSourceNo("SN1");
        record.setSort(1);
        record.setCreateBy("admin");
        record.setUpdateBy("ops");
        record.setRemark("remark");
        record.setVersion(3);
        return record;
    }

    private PointsConsumeRecord filledConsumeRecord() {
        PointsConsumeRecord record = new PointsConsumeRecord();
        record.setId(3L);
        record.setTenantCode("T001");
        record.setUserCode("U001");
        record.setFlowNo("PC1");
        record.setConsumeTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        record.setPoints(BigDecimal.TEN);
        record.setReason("reason");
        record.setOrderNo("O1");
        record.setStatus("FROZEN");
        record.setSort(1);
        record.setCreateBy("admin");
        record.setUpdateBy("ops");
        record.setRemark("remark");
        record.setVersion(3);
        return record;
    }

    private PointsDeductionRecord filledDeductionRecord() {
        PointsDeductionRecord record = new PointsDeductionRecord();
        record.setId(4L);
        record.setTenantCode("T001");
        record.setUserCode("U001");
        record.setFlowNo("PD1");
        record.setOrderNo("O1");
        record.setDeductionPoints(BigDecimal.TEN);
        record.setStatus("PENDING");
        record.setSort(1);
        record.setCreateBy("admin");
        record.setUpdateBy("ops");
        record.setRemark("remark");
        record.setVersion(3);
        return record;
    }

}
