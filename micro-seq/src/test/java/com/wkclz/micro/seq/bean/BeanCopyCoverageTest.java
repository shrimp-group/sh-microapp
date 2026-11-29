package com.wkclz.micro.seq.bean;

import com.wkclz.micro.seq.bean.dto.MdmSequenceDto;
import com.wkclz.micro.seq.bean.entity.MdmSequence;
import com.wkclz.micro.seq.bean.req.SequenceInfoReq;
import com.wkclz.micro.seq.bean.req.SequencePageReq;
import com.wkclz.micro.seq.bean.req.SequenceUpdateReq;
import com.wkclz.micro.seq.bean.resp.SequencePageResp;
import com.wkclz.micro.seq.bean.resp.SequenceResp;
import com.wkclz.micro.testsupport.CopyCoverageTestSupport;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * bean 包全量覆盖测试：
 * Req/Resp 通过 CopyCoverageTestSupport.coverAll 安全遍历（无匹配手写拷贝方法时为空遍历）；
 * MdmSequence 的手写 copy/copyIfNotNull 由工具逐字段断言，null 分支与父类字段在此专项补充；
 * MdmSequenceDto.copy(source) 为单参 Entity 转 Dto 拷贝，工具按类型不匹配自动跳过，在此直接覆盖。
 */
class BeanCopyCoverageTest {

    /**
     * bean 包下全部类（entity/dto/req/resp）
     */
    private static List<Class<?>> allBeanClasses() {
        return List.of(
                MdmSequence.class,
                MdmSequenceDto.class,
                SequenceInfoReq.class,
                SequencePageReq.class,
                SequenceUpdateReq.class,
                SequencePageResp.class,
                SequenceResp.class
        );
    }

    @Test
    void shouldEnumerateAllBeanClasses() {
        CopyCoverageTestSupport.coverAll(allBeanClasses());
    }

    @Test
    void mdmSequenceCopyShouldCoverNullBranches() {
        // source 与 target 均为 null：方法内自动创建并直接返回
        assertNotNull(MdmSequence.copy(null, null));
        assertNotNull(MdmSequence.copyIfNotNull(null, null));

        // source 为 null：直接返回原 target
        MdmSequence target = new MdmSequence();
        assertSame(target, MdmSequence.copy(null, target));

        // target 为 null、source 有值：返回新建对象并完成全量拷贝（含父类字段）
        MdmSequence source = filledSequence();
        MdmSequence copied = MdmSequence.copy(source, null);
        assertEquals(source.getId(), copied.getId());
        assertEquals(source.getSeqName(), copied.getSeqName());
        assertEquals(source.getPrefix(), copied.getPrefix());
        assertEquals(source.getSequence(), copied.getSequence());
        assertEquals(source.getCodeLength(), copied.getCodeLength());
        assertEquals(source.getSort(), copied.getSort());
        assertEquals(source.getCreateTime(), copied.getCreateTime());
        assertEquals(source.getCreateBy(), copied.getCreateBy());
        assertEquals(source.getUpdateTime(), copied.getUpdateTime());
        assertEquals(source.getUpdateBy(), copied.getUpdateBy());
        assertEquals(source.getRemark(), copied.getRemark());
        assertEquals(source.getVersion(), copied.getVersion());
    }

    @Test
    void mdmSequenceDtoCopyShouldConvertEntity() {
        MdmSequence source = filledSequence();
        MdmSequenceDto dto = MdmSequenceDto.copy(source);
        assertEquals(source.getId(), dto.getId());
        assertEquals(source.getSeqName(), dto.getSeqName());
        assertEquals(source.getPrefix(), dto.getPrefix());
        assertEquals(source.getSequence(), dto.getSequence());
        assertEquals(source.getCodeLength(), dto.getCodeLength());
        assertEquals(source.getVersion(), dto.getVersion());
    }

    @Test
    void mdmSequenceCopyIfNotNullShouldKeepNullFields() {
        // source 仅 seqName 有值：其余字段保持 target 原值不被覆盖
        MdmSequence source = new MdmSequence();
        source.setSeqName("新名称");
        MdmSequence target = filledSequence();
        target.setSeqName("旧名称");

        MdmSequence result = MdmSequence.copyIfNotNull(source, target);

        assertEquals("新名称", result.getSeqName());
        assertEquals("P", result.getPrefix());
        assertEquals(5, result.getSequence());
        assertEquals(4, result.getCodeLength());
        assertEquals(Long.valueOf(1L), result.getId());
    }

    @Test
    void mdmSequenceDtoCopyShouldHandleNullSource() {
        // source 为 null 时仅返回空 Dto
        MdmSequenceDto dto = MdmSequenceDto.copy(null);
        assertNull(dto.getSeqName());
        assertNull(dto.getPrefix());
    }

    /**
     * 全字段测试数据（含 BaseEntity 父类字段）
     */
    private MdmSequence filledSequence() {
        MdmSequence seq = new MdmSequence();
        seq.setId(1L);
        seq.setSeqName("名称");
        seq.setPrefix("P");
        seq.setSequence(5);
        seq.setCodeLength(4);
        seq.setSort(1);
        seq.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        seq.setCreateBy("admin");
        seq.setUpdateTime(LocalDateTime.of(2026, 1, 2, 0, 0));
        seq.setUpdateBy("ops");
        seq.setRemark("remark");
        seq.setVersion(3);
        return seq;
    }

}
