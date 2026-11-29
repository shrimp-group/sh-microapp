package com.wkclz.micro.fileos.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.micro.fileos.bean.entity.MdmFileosRecord;
import com.wkclz.micro.fileos.mapper.MdmFileosRecordMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * 文件记录服务测试（分页与按 fileId/fileIds/fileHash 查询）
 */
@ExtendWith(MockitoExtension.class)
class MdmFileosRecordServiceTest {

    @Mock
    private MdmFileosRecordMapper mapper;

    @InjectMocks
    private MdmFileosRecordService service;

    @Test
    void getRecordPageShouldReturnPageData() {
        MdmFileosRecord record = new MdmFileosRecord();
        record.setFileId("a/b/c.jpg");
        Page<MdmFileosRecord> page = new Page<>(1, 10);
        page.add(record);
        page.setTotal(1);
        when(mapper.getRecordList4Page(any(MdmFileosRecord.class))).thenReturn(page);

        MdmFileosRecord query = new MdmFileosRecord();
        query.setCurrent(1L);
        query.setSize(10L);
        PageData<MdmFileosRecord> result = service.getRecordPage(query);

        assertEquals(1, result.getRecords().size());
    }

    @Test
    void getRecordByFileIdShouldReturnNullOnBlank() {
        assertNull(service.getRecordByFileId(null, "T1"));
        assertNull(service.getRecordByFileId("", "T1"));
    }

    @Test
    void getRecordByFileIdShouldDelegateToMapper() {
        MdmFileosRecord record = new MdmFileosRecord();
        when(mapper.getRecordByFileId("a.jpg", "T1")).thenReturn(record);
        assertSame(record, service.getRecordByFileId("a.jpg", "T1"));
    }

    @Test
    void getRecordByFileIdsShouldReturnEmptyOnBlankList() {
        assertTrue(service.getRecordByFileIds(null, "T1").isEmpty());
        assertTrue(service.getRecordByFileIds(List.of(), "T1").isEmpty());
    }

    @Test
    void getRecordByFileIdsShouldDelegateToMapper() {
        MdmFileosRecord record = new MdmFileosRecord();
        when(mapper.getRecordByFileIds(List.of("a.jpg"), "T1")).thenReturn(List.of(record));
        assertEquals(1, service.getRecordByFileIds(List.of("a.jpg"), "T1").size());
    }

    @Test
    void getRecordByFileHashShouldReturnNullOnBlank() {
        assertNull(service.getRecordByFileHash(null, "T1"));
        assertNull(service.getRecordByFileHash("", "T1"));
    }

    @Test
    void getRecordByFileHashShouldDelegateToMapper() {
        MdmFileosRecord record = new MdmFileosRecord();
        when(mapper.getRecordByFileHash(anyString(), anyString())).thenReturn(record);
        assertSame(record, service.getRecordByFileHash("hash", "T1"));
    }

}
