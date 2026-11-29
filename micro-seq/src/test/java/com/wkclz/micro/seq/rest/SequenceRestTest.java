package com.wkclz.micro.seq.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.seq.bean.entity.MdmSequence;
import com.wkclz.micro.seq.bean.req.SequenceInfoReq;
import com.wkclz.micro.seq.bean.req.SequencePageReq;
import com.wkclz.micro.seq.bean.req.SequenceUpdateReq;
import com.wkclz.micro.seq.bean.resp.SequencePageResp;
import com.wkclz.micro.seq.bean.resp.SequenceResp;
import com.wkclz.micro.seq.service.MdmSequenceService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 序列生成 REST 层单元测试：mock Service，验证参数转发与 Resp 组装
 */
@ExtendWith(MockitoExtension.class)
class SequenceRestTest {

    @Mock
    private MdmSequenceService mdmSequenceService;

    @InjectMocks
    private SequenceRest rest;

    @Test
    void mdmSequencePageShouldConvertRecords() {
        MdmSequence seq = new MdmSequence();
        seq.setPrefix("P");
        seq.setSeqName("名称");
        PageData<MdmSequence> page = PageData.of(List.of(seq), 1L, 1L, 10L);
        when(mdmSequenceService.getSequencePage(any(MdmSequence.class))).thenReturn(page);

        R<PageData<SequencePageResp>> result = rest.mdmSequencePage(new SequencePageReq());

        assertNotNull(result.getData());
        assertEquals(1, result.getData().getRecords().size());
        assertEquals("P", result.getData().getRecords().get(0).getPrefix());
    }

    @Test
    void mdmSequenceInfoShouldReturnRespWhenExist() {
        MdmSequence seq = new MdmSequence();
        seq.setId(1L);
        seq.setPrefix("P");
        seq.setSequence(5);
        when(mdmSequenceService.selectById(1L)).thenReturn(seq);

        SequenceInfoReq req = new SequenceInfoReq();
        req.setId(1L);
        R<SequenceResp> result = rest.mdmSequenceInfo(req);

        assertNotNull(result.getData());
        assertEquals("P", result.getData().getPrefix());
        assertEquals(5, result.getData().getSequence());
    }

    @Test
    void mdmSequenceInfoShouldReturnErrorWhenNotExist() {
        when(mdmSequenceService.selectById(1L)).thenReturn(null);

        SequenceInfoReq req = new SequenceInfoReq();
        req.setId(1L);
        R<SequenceResp> result = rest.mdmSequenceInfo(req);

        assertNull(result.getData());
    }

    @Test
    void mdmSequenceUpdateShouldForwardAndAssembleResp() {
        SequenceUpdateReq req = new SequenceUpdateReq();
        req.setId(1L);
        req.setSeqName("新名称");
        req.setPrefix("P");
        req.setSequence(5);
        req.setCodeLength(4);
        MdmSequence updated = new MdmSequence();
        updated.setId(1L);
        updated.setSeqName("新名称");
        updated.setPrefix("P");
        updated.setSequence(5);
        updated.setCodeLength(4);
        when(mdmSequenceService.update(any(MdmSequence.class))).thenReturn(updated);

        R<SequenceResp> result = rest.mdmSequenceUpdate(req);

        assertNotNull(result.getData());
        assertEquals("新名称", result.getData().getSeqName());
        assertEquals("P", result.getData().getPrefix());
        assertEquals(4, result.getData().getCodeLength());
        verify(mdmSequenceService).update(any(MdmSequence.class));
    }

}
