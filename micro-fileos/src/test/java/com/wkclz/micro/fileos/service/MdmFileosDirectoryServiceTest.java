package com.wkclz.micro.fileos.service;

import com.wkclz.micro.fileos.bean.entity.MdmFileosDirectory;
import com.wkclz.micro.fileos.mapper.MdmFileosDirectoryMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 目录服务测试（列表/树/按路径查询/递归建目录/统计更新）
 */
@ExtendWith(MockitoExtension.class)
class MdmFileosDirectoryServiceTest {

    @Mock
    private MdmFileosDirectoryMapper mapper;

    @InjectMocks
    private MdmFileosDirectoryService service;

    @BeforeEach
    void injectBaseMapper() throws Exception {
        // 子类 mapper 字段由 @InjectMocks 注入；BaseService 的受保护 mapper 字段需手动反射注入
        java.lang.reflect.Field field = com.wkclz.mybatis.service.BaseService.class.getDeclaredField("mapper");
        field.setAccessible(true);
        field.set(service, mapper);
    }

    @Test
    void getDirectoryListAndTreeShouldDelegate() {
        MdmFileosDirectory dir = new MdmFileosDirectory();
        when(mapper.getDirectoryList("parent", "bkt", "T1")).thenReturn(List.of(dir));
        when(mapper.getDirectoryTree("bkt", "T1")).thenReturn(List.of(dir));

        assertEquals(1, service.getDirectoryList("parent", "bkt", "T1").size());
        assertEquals(1, service.getDirectoryTree("bkt", "T1").size());
    }

    @Test
    void getDirectoryByPathShouldReturnNullOnBlank() {
        assertNull(service.getDirectoryByPath(null, "bkt", "T1"));
        assertNull(service.getDirectoryByPath("", "bkt", "T1"));
    }

    @Test
    void getDirectoryByPathShouldDelegate() {
        MdmFileosDirectory dir = new MdmFileosDirectory();
        when(mapper.getDirectoryByPath("a/b", "bkt", "T1")).thenReturn(dir);
        assertSame(dir, service.getDirectoryByPath("a/b", "bkt", "T1"));
    }

    @Test
    void ensureDirectoryAsyncShouldSkipBlankPath() {
        service.ensureDirectoryAsync("", "bkt", "T1");
        service.ensureDirectoryAsync(null, "bkt", "T1");
        verify(mapper, never()).getDirectoryByPath(any(), any(), any());
    }

    @Test
    void ensureDirectoryAsyncShouldSkipWhenExisting() {
        MdmFileosDirectory existing = new MdmFileosDirectory();
        when(mapper.getDirectoryByPath("a/b", "bkt", "T1")).thenReturn(existing);

        service.ensureDirectoryAsync("a/b", "bkt", "T1");

        verify(mapper, never()).insert(any(MdmFileosDirectory.class));
    }

    @Test
    void ensureDirectoryAsyncShouldCreateParentsThenSelf() {
        // 顶级目录不存在 → 先建父级再建自身，各 1 条
        when(mapper.getDirectoryByPath("a", "bkt", "T1")).thenReturn(null);
        when(mapper.getDirectoryByPath("a/b", "bkt", "T1")).thenReturn(null);

        service.ensureDirectoryAsync("a/b", "bkt", "T1");

        ArgumentCaptor<MdmFileosDirectory> captor = ArgumentCaptor.forClass(MdmFileosDirectory.class);
        verify(mapper, org.mockito.Mockito.times(2)).insert(captor.capture());
        List<MdmFileosDirectory> inserted = captor.getAllValues();

        assertEquals("a", inserted.get(0).getDirPath());
        assertEquals("a", inserted.get(0).getDirName());
        assertNull(inserted.get(0).getParentPath());
        assertEquals(1, inserted.get(0).getDirLevel());

        assertEquals("a/b", inserted.get(1).getDirPath());
        assertEquals("b", inserted.get(1).getDirName());
        assertEquals("a", inserted.get(1).getParentPath());
        assertEquals(2, inserted.get(1).getDirLevel());
    }

    @Test
    void updateDirectoryStatsShouldSkipWhenDirMissing() {
        when(mapper.getDirectoryByPath("a/b", "bkt", "T1")).thenReturn(null);
        service.updateDirectoryStats("a/b", "bkt", "T1", 100L, true);
        verify(mapper, never()).updateByIdSelective(any(MdmFileosDirectory.class));
    }

    @Test
    void updateDirectoryStatsShouldAddWhenFlagTrue() {
        MdmFileosDirectory dir = new MdmFileosDirectory();
        dir.setFileCount(2L);
        dir.setTotalSize(500L);
        when(mapper.getDirectoryByPath("a/b", "bkt", "T1")).thenReturn(dir);

        service.updateDirectoryStats("a/b", "bkt", "T1", 100L, true);

        assertEquals(3L, dir.getFileCount());
        assertEquals(600L, dir.getTotalSize());
        verify(mapper).updateByIdSelective(dir);
    }

    @Test
    void updateDirectoryStatsShouldSubtractWhenFlagFalse() {
        MdmFileosDirectory dir = new MdmFileosDirectory();
        dir.setFileCount(2L);
        dir.setTotalSize(500L);
        when(mapper.getDirectoryByPath("a/b", "bkt", "T1")).thenReturn(dir);

        service.updateDirectoryStats("a/b", "bkt", "T1", 100L, false);

        assertEquals(1L, dir.getFileCount());
        assertEquals(400L, dir.getTotalSize());
        verify(mapper).updateByIdSelective(dir);
    }

    @Test
    void updateDirectoryStatsShouldClampNegativeToZero() {
        MdmFileosDirectory dir = new MdmFileosDirectory();
        dir.setFileCount(null);
        dir.setTotalSize(null);
        when(mapper.getDirectoryByPath("a/b", "bkt", "T1")).thenReturn(dir);

        service.updateDirectoryStats("a/b", "bkt", "T1", 100L, false);

        assertEquals(0L, dir.getFileCount());
        assertEquals(0L, dir.getTotalSize());
        verify(mapper).updateByIdSelective(dir);
    }

    @Test
    void privatePathHelpersShouldHandleBlankInput() {
        // 防御分支：主流程入参已保证非空，直接调用私有方法覆盖边界
        String emptyDirName = org.springframework.test.util.ReflectionTestUtils
            .invokeMethod(service, "extractDirName", (Object) null);
        assertEquals("", emptyDirName);
        String emptyDirName2 = org.springframework.test.util.ReflectionTestUtils
            .invokeMethod(service, "extractDirName", "");
        assertEquals("", emptyDirName2);
        String nullParent = org.springframework.test.util.ReflectionTestUtils
            .invokeMethod(service, "extractParentPath", (Object) null);
        assertNull(nullParent);
        String emptyParent = org.springframework.test.util.ReflectionTestUtils
            .invokeMethod(service, "extractParentPath", "");
        assertNull(emptyParent);
        Integer blankLevel = org.springframework.test.util.ReflectionTestUtils
            .invokeMethod(service, "calculateDirLevel", "");
        assertEquals(0, blankLevel);
        Integer nullLevel = org.springframework.test.util.ReflectionTestUtils
            .invokeMethod(service, "calculateDirLevel", (Object) null);
        assertEquals(0, nullLevel);
        // 正常路径边界
        String trailingSlashName = org.springframework.test.util.ReflectionTestUtils
            .invokeMethod(service, "extractDirName", "a/b/c/");
        assertEquals("c", trailingSlashName);
        String trailingSlashParent = org.springframework.test.util.ReflectionTestUtils
            .invokeMethod(service, "extractParentPath", "a/b/c/");
        assertEquals("a/b", trailingSlashParent);
        Integer slashLevel = org.springframework.test.util.ReflectionTestUtils
            .invokeMethod(service, "calculateDirLevel", "a/b/c/");
        assertEquals(3, slashLevel);
    }

}
