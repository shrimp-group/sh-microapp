package com.wkclz.micro.fileos.rest;

import com.wkclz.core.base.R;
import com.wkclz.micro.fileos.bean.entity.MdmFileosDirectory;
import com.wkclz.micro.fileos.bean.req.DirectoryInfoReq;
import com.wkclz.micro.fileos.bean.req.DirectoryListReq;
import com.wkclz.micro.fileos.bean.req.DirectoryTreeReq;
import com.wkclz.micro.fileos.service.MdmFileosDirectoryService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 目录管理 REST 测试（列表/树构建/详情）
 */
@ExtendWith(MockitoExtension.class)
class FileosDirectoryRestTest {

    @Mock
    private MdmFileosDirectoryService mdmFileosDirectoryService;

    @InjectMocks
    private FileosDirectoryRest rest;

    private MdmFileosDirectory dir(String dirPath, String parentPath) {
        MdmFileosDirectory directory = new MdmFileosDirectory();
        directory.setDirPath(dirPath);
        directory.setParentPath(parentPath);
        return directory;
    }

    @Test
    void listShouldReturnConvertedList() {
        when(mdmFileosDirectoryService.getDirectoryList(any(), any(), any()))
            .thenReturn(List.of(dir("a", null)));

        R<List<com.wkclz.micro.fileos.bean.resp.DirectoryResp>> result =
            rest.list(new DirectoryListReq());

        assertEquals(1, result.getData().size());
    }

    @Test
    void treeShouldBuildHierarchy() {
        when(mdmFileosDirectoryService.getDirectoryTree(any(), any()))
            .thenReturn(List.of(dir("a", null), dir("a/b", "a"), dir("c", null)));

        R<List<com.wkclz.micro.fileos.bean.resp.DirectoryTreeResp>> result =
            rest.tree(new DirectoryTreeReq());

        assertEquals(2, result.getData().size());
        assertEquals(1, result.getData().get(0).getChildren().size());
        assertEquals(0, result.getData().get(1).getChildren().size());
    }

    @Test
    void treeShouldReturnEmptyWhenNoDirectories() {
        when(mdmFileosDirectoryService.getDirectoryTree(any(), any())).thenReturn(List.of());
        assertEquals(0, rest.tree(new DirectoryTreeReq()).getData().size());
    }

    @Test
    void infoShouldReturnConvertedDirectory() {
        when(mdmFileosDirectoryService.getDirectoryByPath(any(), any(), any())).thenReturn(dir("a", null));
        DirectoryInfoReq req = new DirectoryInfoReq();
        req.setDirPath("a");

        assertEquals("a", rest.info(req).getData().getDirPath());
    }

    @Test
    void infoShouldReturnNullWhenMissing() {
        when(mdmFileosDirectoryService.getDirectoryByPath(any(), any(), any())).thenReturn(null);
        DirectoryInfoReq req = new DirectoryInfoReq();
        req.setDirPath("missing");

        assertEquals(null, rest.info(req).getData());
    }

}
