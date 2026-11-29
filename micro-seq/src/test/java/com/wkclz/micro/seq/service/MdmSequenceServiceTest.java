package com.wkclz.micro.seq.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.seq.bean.entity.MdmSequence;
import com.wkclz.micro.seq.mapper.MdmSequenceMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 序列生成服务单元测试（纯 Mockito，不依赖 Spring 上下文）
 * BaseService 泛型 mapper 字段无法由 @InjectMocks 注入，通过 ReflectionTestUtils 手动注入
 */
@ExtendWith(MockitoExtension.class)
class MdmSequenceServiceTest {

    @Mock
    private MdmSequenceMapper mapper;

    private MdmSequenceService service;

    @BeforeEach
    void setUp() {
        service = new MdmSequenceService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
    }

    /**
     * 构造已存在序列记录
     */
    private MdmSequence existingSeq(Integer sequence, Integer codeLength) {
        MdmSequence seq = new MdmSequence();
        seq.setSeqName("P");
        seq.setPrefix("P");
        seq.setSequence(sequence);
        seq.setCodeLength(codeLength);
        return seq;
    }

    @Test
    void getSequencePageShouldReturnPageData() {
        Page<MdmSequence> page = new Page<>(1, 10);
        page.setTotal(1);
        page.add(existingSeq(5, 4));
        when(mapper.getSequenceList(any(MdmSequence.class))).thenReturn(page);

        PageData<MdmSequence> result = service.getSequencePage(new MdmSequence());

        assertEquals(1, result.getRecords().size());
        assertEquals("P", result.getRecords().get(0).getPrefix());
    }

    @Test
    void createShouldInsertWhenNoDuplicate() {
        MdmSequence entity = new MdmSequence();
        entity.setPrefix("P");
        entity.setSeqName("名称");
        when(mapper.selectOneByEntity(any(MdmSequence.class))).thenReturn(null);
        when(mapper.insert(any(MdmSequence.class))).thenReturn(1);

        MdmSequence result = service.create(entity);

        assertEquals("P", result.getPrefix());
        verify(mapper).insert(entity);
    }

    @Test
    void createShouldPassWhenSameId() {
        // 查到的重复记录 id 与入参一致：自身场景，放行
        MdmSequence entity = new MdmSequence();
        entity.setId(1L);
        entity.setPrefix("P");
        MdmSequence existing = new MdmSequence();
        existing.setId(1L);
        existing.setPrefix("P");
        when(mapper.selectOneByEntity(any(MdmSequence.class))).thenReturn(existing);
        when(mapper.insert(any(MdmSequence.class))).thenReturn(1);

        MdmSequence result = service.create(entity);

        assertEquals("P", result.getPrefix());
        verify(mapper).insert(entity);
    }

    @Test
    void createShouldRejectDuplicatePrefix() {
        MdmSequence entity = new MdmSequence();
        entity.setPrefix("P");
        MdmSequence existing = new MdmSequence();
        existing.setId(1L);
        existing.setPrefix("P");
        when(mapper.selectOneByEntity(any(MdmSequence.class))).thenReturn(existing);

        assertThrows(ValidationException.class, () -> service.create(entity));
        verify(mapper, never()).insert(any(MdmSequence.class));
    }

    @Test
    void updateShouldMergeIntoOldEntity() {
        MdmSequence entity = new MdmSequence();
        entity.setId(1L);
        entity.setSeqName("新名称");
        entity.setPrefix("P");
        MdmSequence old = new MdmSequence();
        old.setId(1L);
        old.setPrefix("P");
        old.setSeqName("旧名称");
        when(mapper.selectOneByEntity(any(MdmSequence.class))).thenReturn(null);
        when(mapper.selectById(1L)).thenReturn(old);
        when(mapper.updateByIdSelective(any(MdmSequence.class))).thenReturn(1);

        MdmSequence result = service.update(entity);

        assertEquals("新名称", result.getSeqName());
        assertEquals("P", result.getPrefix());
        verify(mapper).updateByIdSelective(old);
    }

    @Test
    void updateShouldRejectWhenRecordNotExist() {
        MdmSequence entity = new MdmSequence();
        entity.setId(1L);
        entity.setPrefix("P");
        when(mapper.selectOneByEntity(any(MdmSequence.class))).thenReturn(null);
        when(mapper.selectById(1L)).thenReturn(null);

        assertThrows(ValidationException.class, () -> service.update(entity));
        verify(mapper, never()).updateByIdSelective(any(MdmSequence.class));
    }

    @Test
    void genSequencesShouldRejectBlankPrefix() {
        // 三参重载委托四参方法，空白 prefix 抛校验异常
        ValidationException ex = assertThrows(ValidationException.class,
            () -> service.genSequences(" ", 1, 4));
        assertEquals("prefix 不能为空", ex.getMessage());
        verify(mapper, never()).getSequenceInfo(any());
    }

    @Test
    void genSequencesShouldDefaultSizeWhenNullOrNegative() {
        // size 为 null 或负数时按 1 处理，基于已有序列推进计数；三参重载走成功路径验证委托
        when(mapper.getSequenceInfo("P")).thenReturn(existingSeq(5, 4));
        when(mapper.updateSequenceInfo(any(MdmSequence.class))).thenReturn(1);

        List<String> nullSize = service.genSequences("P", null, 4, null);
        List<String> negativeSize = service.genSequences("P", -1, 4, null);
        List<String> viaOverload = service.genSequences("P", 1, 4);

        assertEquals(List.of("0006"), nullSize);
        assertEquals(List.of("0007"), negativeSize);
        assertEquals(List.of("0008"), viaOverload);
    }

    @Test
    void genSequencesShouldInsertNewSeqWhenInfoMissing() {
        // 首次生成：无记录时按默认长度与 seqName 建档，再回查推进计数
        when(mapper.getSequenceInfo("P")).thenReturn(null, existingSeq(0, 4));
        when(mapper.insertSequenceInfo(any(MdmSequence.class))).thenReturn(1);
        when(mapper.updateSequenceInfo(any(MdmSequence.class))).thenReturn(1);

        List<String> result = service.genSequences("P", 1, null, null);

        assertEquals(List.of("0001"), result);
        org.mockito.ArgumentCaptor<MdmSequence> captor =
            org.mockito.ArgumentCaptor.forClass(MdmSequence.class);
        verify(mapper).insertSequenceInfo(captor.capture());
        assertEquals("P", captor.getValue().getSeqName());
        assertEquals("P", captor.getValue().getPrefix());
        assertEquals(0, captor.getValue().getSequence());
        assertEquals(4, captor.getValue().getCodeLength());
    }

    @Test
    void genSequencesShouldDefaultShortLength() {
        // 新建档时 length 小于 4 按默认 4 处理
        when(mapper.getSequenceInfo("P")).thenReturn(null, existingSeq(0, 4));
        when(mapper.insertSequenceInfo(any(MdmSequence.class))).thenReturn(1);
        when(mapper.updateSequenceInfo(any(MdmSequence.class))).thenReturn(1);

        List<String> result = service.genSequences("P", 1, 2, null);

        assertEquals(List.of("0001"), result);
    }

    @Test
    void genSequencesShouldUseProvidedSeqName() {
        // seqName 非空时使用入参名称建档
        when(mapper.getSequenceInfo("P")).thenReturn(null, existingSeq(0, 4));
        when(mapper.insertSequenceInfo(any(MdmSequence.class))).thenReturn(1);
        when(mapper.updateSequenceInfo(any(MdmSequence.class))).thenReturn(1);

        service.genSequences("P", 1, 6, "会员流水");

        org.mockito.ArgumentCaptor<MdmSequence> captor =
            org.mockito.ArgumentCaptor.forClass(MdmSequence.class);
        verify(mapper).insertSequenceInfo(captor.capture());
        assertEquals("会员流水", captor.getValue().getSeqName());
        assertEquals(6, captor.getValue().getCodeLength());
    }

    @Test
    void genSequencesShouldThrowWhenUpdateLostRace() {
        // 计数推进更新失败（并发竞争）时放弃生成，防止重复
        when(mapper.getSequenceInfo("P")).thenReturn(existingSeq(5, 4));
        when(mapper.updateSequenceInfo(any(MdmSequence.class))).thenReturn(0);

        ValidationException ex = assertThrows(ValidationException.class,
            () -> service.genSequences("P", 1, 4, null));
        assertEquals("编码生成竞争失败，为防止重复，已放弃生成，请重新提交！", ex.getMessage());
    }

    @Test
    void genSequencesShouldNotPadWhenSequenceOverflow() {
        // 序列位数超过 codeLength 时不再补零，直接返回原值
        when(mapper.getSequenceInfo("P")).thenReturn(existingSeq(9999, 4));
        when(mapper.updateSequenceInfo(any(MdmSequence.class))).thenReturn(1);

        List<String> result = service.genSequences("P", 1, 4, null);

        assertEquals(List.of("10000"), result);
    }

    @Test
    void genSequencesShouldReturnEmptyWhenSizeZero() {
        // size=0 时不进入循环，返回空列表但仍推进计数
        when(mapper.getSequenceInfo("P")).thenReturn(existingSeq(5, 4));
        when(mapper.updateSequenceInfo(any(MdmSequence.class))).thenReturn(1);

        List<String> result = service.genSequences("P", 0, 4, null);

        assertTrue(result.isEmpty());
        verify(mapper).updateSequenceInfo(any(MdmSequence.class));
    }

}
