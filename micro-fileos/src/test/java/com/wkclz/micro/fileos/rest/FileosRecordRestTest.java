package com.wkclz.micro.fileos.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.fileos.bean.entity.MdmFileosRecord;
import com.wkclz.micro.fileos.bean.req.RecordInfoReq;
import com.wkclz.micro.fileos.bean.req.RecordPageReq;
import com.wkclz.micro.fileos.bean.req.RecordRemoveReq;
import com.wkclz.micro.fileos.bean.resp.RecordResp;
import com.wkclz.micro.fileos.service.MdmFileosRecordService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 文件记录 REST 测试（分页签名/详情/删除）
 */
@ExtendWith(MockitoExtension.class)
class FileosRecordRestTest {

    @Mock
    private com.wkclz.micro.fileos.api.FileosSignApi fileosSignApi;

    @Mock
    private com.wkclz.micro.fileos.api.FileosDeleteApi fileosDeleteApi;

    @Mock
    private MdmFileosRecordService mdmFileosRecordService;

    @InjectMocks
    private FileosRecordRest rest;

    private MdmFileosRecord record(Long id, String fileId) {
        MdmFileosRecord record = new MdmFileosRecord();
        record.setId(id);
        record.setFileId(fileId);
        record.setFileName("f.jpg");
        return record;
    }

    @Test
    void pageShouldReturnEmptyWhenNoRecords() {
        PageData<MdmFileosRecord> page = PageData.of(List.of(), 0L, 1L, 10L);
        when(mdmFileosRecordService.getRecordPage(any(MdmFileosRecord.class))).thenReturn(page);

        R<PageData<RecordResp>> result = rest.page(new RecordPageReq());

        assertEquals(0, result.getData().getRecords().size());
    }

    @Test
    void pageShouldSignPreviewUrl() {
        PageData<MdmFileosRecord> page = PageData.of(List.of(record(1L, "a/b/f.jpg")), 1L, 1L, 10L);
        when(mdmFileosRecordService.getRecordPage(any(MdmFileosRecord.class))).thenReturn(page);
        org.mockito.Mockito.doAnswer(inv -> {
            List<RecordResp> records = inv.getArgument(0);
            for (RecordResp resp : records) {
                resp.setPreviewUrl("https://signed/" + resp.getFileId());
            }
            return null;
        }).when(fileosSignApi).sign(
            org.mockito.ArgumentMatchers.anyList(),
            org.mockito.ArgumentMatchers.<java.util.function.Function<RecordResp, String>>any(),
            org.mockito.ArgumentMatchers.<java.util.function.BiConsumer<RecordResp, String>>any());

        R<PageData<RecordResp>> result = rest.page(new RecordPageReq());

        assertEquals("https://signed/a/b/f.jpg", result.getData().getRecords().get(0).getPreviewUrl());
    }

    @Test
    void infoShouldReturnErrorWhenMissing() {
        when(mdmFileosRecordService.selectById(1L)).thenReturn(null);
        RecordInfoReq req = new RecordInfoReq();
        req.setId(1L);

        assertEquals("记录不存在", rest.info(req).getMsg());
    }

    @Test
    void infoShouldSignPreviewUrl() {
        when(mdmFileosRecordService.selectById(1L)).thenReturn(record(1L, "a/b/f.jpg"));
        when(fileosSignApi.sign("a/b/f.jpg")).thenReturn("https://signed/f.jpg");
        RecordInfoReq req = new RecordInfoReq();
        req.setId(1L);

        assertEquals("https://signed/f.jpg", rest.info(req).getData().getPreviewUrl());
    }

    @Test
    void removeShouldRejectNullId() {
        RecordRemoveReq req = new RecordRemoveReq();
        assertEquals("文件不存在！", rest.remove(req).getMsg());
        verify(mdmFileosRecordService, never()).deleteById(any(Long.class));
    }

    @Test
    void removeShouldDeleteRecordAndFile() {
        when(mdmFileosRecordService.selectById(1L)).thenReturn(record(1L, "a/b/f.jpg"));
        RecordRemoveReq req = new RecordRemoveReq();
        req.setId(1L);

        rest.remove(req);

        verify(mdmFileosRecordService).deleteById(Long.valueOf(1L));
        verify(fileosDeleteApi).delete("a/b/f.jpg");
    }

}
