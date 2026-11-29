package com.wkclz.micro.fileos.helper;

import com.wkclz.micro.fileos.bean.entity.MdmFileosDirectory;
import com.wkclz.micro.fileos.service.MdmFileosDirectoryService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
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
 * 目录自动维护测试（新增目录与删除后统计更新）
 */
@ExtendWith(MockitoExtension.class)
class DirectoryHelperTest {

    @Mock
    private MdmFileosDirectoryService mdmFileosDirectoryService;

    @Mock
    private PathHelper pathHelper;

    @InjectMocks
    private DirectoryHelper directoryHelper;

    private MdmFileosDirectory level(String dirPath, String dirName, String parentPath, int level) {
        MdmFileosDirectory dir = new MdmFileosDirectory();
        dir.setDirPath(dirPath);
        dir.setDirName(dirName);
        dir.setParentPath(parentPath);
        dir.setDirLevel(level);
        dir.setBucketName("bkt");
        return dir;
    }

    @Test
    void ensureDirectoryAsyncShouldSkipBlankFileIdOrNoDir() {
        directoryHelper.ensureDirectoryAsync("", "bkt", "T1", 100L);
        directoryHelper.ensureDirectoryAsync("file.jpg", "bkt", "T1", 100L);
        // file.jpg 无目录路径：extractDirPath 返回 null（mock 默认），不产生目录操作
        verify(mdmFileosDirectoryService, never()).insert(any(MdmFileosDirectory.class));
        verify(mdmFileosDirectoryService, never()).updateByIdSelective(any(MdmFileosDirectory.class));
    }

    @Test
    void ensureDirectoryAsyncShouldCreateMissingLevelsAndIncrementStats() {
        when(pathHelper.extractDirPath("app/dev/file.jpg")).thenReturn("app/dev");
        when(pathHelper.extractDirectoryLevels("app/dev/file.jpg", "bkt"))
            .thenReturn(List.of(level("app", "app", "", 1), level("app/dev", "dev", "app", 2)));
        // 第一级已存在，第二级不存在
        when(mdmFileosDirectoryService.getDirectoryByPath("app", "bkt", "T1"))
            .thenReturn(level("app", "app", "", 1));
        when(mdmFileosDirectoryService.getDirectoryByPath("app/dev", "bkt", "T1"))
            .thenReturn(null)
            .thenReturn(level("app/dev", "dev", "app", 2));

        directoryHelper.ensureDirectoryAsync("app/dev/file.jpg", "bkt", "T1", 500L);

        ArgumentCaptor<MdmFileosDirectory> insertCaptor = ArgumentCaptor.forClass(MdmFileosDirectory.class);
        verify(mdmFileosDirectoryService).insert(insertCaptor.capture());
        assertEquals("app/dev", insertCaptor.getValue().getDirPath());
        assertEquals("T1", insertCaptor.getValue().getTenantCode());

        ArgumentCaptor<MdmFileosDirectory> updateCaptor = ArgumentCaptor.forClass(MdmFileosDirectory.class);
        verify(mdmFileosDirectoryService).updateByIdSelective(updateCaptor.capture());
        assertEquals(1L, updateCaptor.getValue().getFileCount());
        assertEquals(500L, updateCaptor.getValue().getTotalSize());
    }

    @Test
    void ensureDirectoryAsyncShouldInitNullStatsOnTargetDir() {
        when(pathHelper.extractDirPath("app/file.jpg")).thenReturn("app");
        when(pathHelper.extractDirectoryLevels("app/file.jpg", "bkt"))
            .thenReturn(List.of(level("app", "app", "", 1)));
        MdmFileosDirectory target = level("app", "app", "", 1);
        target.setFileCount(null);
        target.setTotalSize(null);
        when(mdmFileosDirectoryService.getDirectoryByPath("app", "bkt", "T1")).thenReturn(null).thenReturn(target);

        directoryHelper.ensureDirectoryAsync("app/file.jpg", "bkt", "T1", 300L);

        ArgumentCaptor<MdmFileosDirectory> captor = ArgumentCaptor.forClass(MdmFileosDirectory.class);
        verify(mdmFileosDirectoryService).updateByIdSelective(captor.capture());
        assertEquals(1L, captor.getValue().getFileCount());
        assertEquals(300L, captor.getValue().getTotalSize());
    }

    @Test
    void ensureDirectoryAsyncShouldSkipStatsWhenTargetDirMissing() {
        when(pathHelper.extractDirPath("app/file.jpg")).thenReturn("app");
        when(pathHelper.extractDirectoryLevels("app/file.jpg", "bkt")).thenReturn(List.of());
        when(mdmFileosDirectoryService.getDirectoryByPath("app", "bkt", "T1")).thenReturn(null);

        directoryHelper.ensureDirectoryAsync("app/file.jpg", "bkt", "T1", 300L);

        verify(mdmFileosDirectoryService, never()).insert(any(MdmFileosDirectory.class));
        verify(mdmFileosDirectoryService, never()).updateByIdSelective(any(MdmFileosDirectory.class));
    }

    @Test
    void updateDirectoryStatsOnDeleteShouldSkipBlankDirPathOrMissingDir() {
        directoryHelper.updateDirectoryStatsOnDelete("", "bkt", "T1", 100L);
        directoryHelper.updateDirectoryStatsOnDelete("app", "bkt", "T1", 100L);
        verify(mdmFileosDirectoryService, never()).updateByIdSelective(any(MdmFileosDirectory.class));
    }

    @Test
    void updateDirectoryStatsOnDeleteShouldDecrementPositiveStats() {
        MdmFileosDirectory dir = level("app", "app", "", 1);
        dir.setFileCount(3L);
        dir.setTotalSize(1000L);
        when(mdmFileosDirectoryService.getDirectoryByPath("app", "bkt", "T1")).thenReturn(dir);

        directoryHelper.updateDirectoryStatsOnDelete("app", "bkt", "T1", 400L);

        ArgumentCaptor<MdmFileosDirectory> captor = ArgumentCaptor.forClass(MdmFileosDirectory.class);
        verify(mdmFileosDirectoryService).updateByIdSelective(captor.capture());
        assertEquals(2L, captor.getValue().getFileCount());
        assertEquals(600L, captor.getValue().getTotalSize());
    }

    @Test
    void updateDirectoryStatsOnDeleteShouldClampToZero() {
        MdmFileosDirectory dir = level("app", "app", "", 1);
        dir.setFileCount(0L);
        dir.setTotalSize(100L);
        when(mdmFileosDirectoryService.getDirectoryByPath("app", "bkt", "T1")).thenReturn(dir);

        directoryHelper.updateDirectoryStatsOnDelete("app", "bkt", "T1", 400L);

        ArgumentCaptor<MdmFileosDirectory> captor = ArgumentCaptor.forClass(MdmFileosDirectory.class);
        verify(mdmFileosDirectoryService).updateByIdSelective(captor.capture());
        assertEquals(0L, captor.getValue().getFileCount());
        assertEquals(0L, captor.getValue().getTotalSize());
    }

}
