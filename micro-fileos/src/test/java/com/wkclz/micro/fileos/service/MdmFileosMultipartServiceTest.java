package com.wkclz.micro.fileos.service;

import com.wkclz.micro.fileos.bean.entity.MdmFileosMultipart;
import com.wkclz.micro.fileos.mapper.MdmFileosMultipartMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 分片上传记录服务测试
 */
@ExtendWith(MockitoExtension.class)
class MdmFileosMultipartServiceTest {

    @Mock
    private MdmFileosMultipartMapper mapper;

    @InjectMocks
    private MdmFileosMultipartService service;

    @Test
    void getExpiredMultipartListShouldDelegateToMapper() {
        MdmFileosMultipart multipart = new MdmFileosMultipart();
        when(mapper.getExpiredMultipartList(org.mockito.ArgumentMatchers.any(java.util.Date.class)))
            .thenReturn(List.of(multipart));

        assertEquals(1, service.getExpiredMultipartList().size());
        verify(mapper).getExpiredMultipartList(org.mockito.ArgumentMatchers.any(java.util.Date.class));
    }

    @Test
    void updateMultipartFileStatusShouldDelegateToMapper() {
        MdmFileosMultipart multipart = new MdmFileosMultipart();
        when(mapper.updateMultipartFileStatus(multipart)).thenReturn(1);

        assertEquals(1, service.updateMultipartFileStatus(multipart));
    }

}
