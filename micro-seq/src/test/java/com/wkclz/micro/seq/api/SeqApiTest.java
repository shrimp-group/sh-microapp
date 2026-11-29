package com.wkclz.micro.seq.api;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.seq.service.MdmSequenceService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 序列号对外 API 单元测试：mock 服务层，验证重载委托与前缀拼接
 */
@ExtendWith(MockitoExtension.class)
class SeqApiTest {

    @Mock
    private MdmSequenceService mdmSequenceService;

    @InjectMocks
    private SeqApi seqApi;

    @Test
    void genSequenceShouldReturnPrefixedSequence() {
        // 单参重载：默认长度 4，返回前缀 + 序列
        when(mdmSequenceService.genSequences("P", 1, 4, null)).thenReturn(List.of("0001"));

        String result = seqApi.genSequence("P");

        assertEquals("P0001", result);
    }

    @Test
    void genSequenceShouldUseSeqName() {
        // 双参重载：携带 seqName 委托服务层
        when(mdmSequenceService.genSequences("P", 1, 4, "会员流水")).thenReturn(List.of("0002"));

        String result = seqApi.genSequence("P", "会员流水");

        assertEquals("P0002", result);
    }

    @Test
    void genSequenceShouldRejectWhenEmpty() {
        // 服务层返回空列表时抛校验异常
        when(mdmSequenceService.genSequences("P", 1, 4, null)).thenReturn(List.of());

        assertThrows(ValidationException.class, () -> seqApi.genSequence("P", 4, null));
    }

    @Test
    void genSequencesShouldPrefixAll() {
        // 批量重载：三参委托四参（默认长度 4），逐个拼接前缀
        when(mdmSequenceService.genSequences("P", 2, 4, "会员流水"))
            .thenReturn(List.of("0001", "0002"));

        List<String> result = seqApi.genSequences("P", 2, "会员流水");

        assertEquals(List.of("P0001", "P0002"), result);
        verify(mdmSequenceService).genSequences("P", 2, 4, "会员流水");
    }

}
