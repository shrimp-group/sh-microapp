package com.wkclz.micro.fileos.helper;

import com.wkclz.micro.fileos.bean.entity.MdmFileosDirectory;
import com.wkclz.micro.fileos.config.FileosConfig;
import com.wkclz.redis.helper.RedisIdGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.lenient;

/**
 * 路径生成与目录层级解析测试（Sys.getCurrentEnv 默认 DEV，无需 mock）
 */
@ExtendWith(MockitoExtension.class)
class PathHelperTest {

    @Mock
    private BucketCache bucketCache;

    @Mock
    private FileosConfig fileosConfig;

    @Mock
    private RedisIdGenerator redisIdGenerator;

    @InjectMocks
    private PathHelper pathHelper;

    @BeforeEach
    void setUp() {
        lenient().when(fileosConfig.getSystem()).thenReturn("demo-app");
    }

    @Test
    void getFullNameShouldBuildPathWithDefaults() {
        // category 为空 → common；isPublic 为 null → 无 public 前缀
        String path = pathHelper.getFullName(null, "photo.jpg", null);
        assertTrue(path.startsWith("demo-app/dev/common/"), path);
        assertTrue(path.endsWith("_photo.jpg"), path);
        // 文件名段形如 timestamp_filename
        String[] segments = path.split("/");
        String fileName = segments[segments.length - 1];
        assertTrue(fileName.matches("\\d{17}_photo\\.jpg"), fileName);
    }

    @Test
    void getFullNameShouldSupportCategoryAndPublicAndSanitize() {
        String path = pathHelper.getFullName("Avatar", "a(b)/c.jpg", true);
        assertTrue(path.startsWith("demo-app/dev/avatar/"), path);
        assertTrue(path.contains("/public/"), path);
        // sanitize: "a(b)/c.jpg" → "a_b__c.jpg"
        assertTrue(path.endsWith("_a_b__c.jpg"), path);
    }

    @Test
    void getFullNameShouldHandleNullFilename() {
        String path = pathHelper.getFullName("cat", null, false);
        // 文件名为 null → 仅 timestamp 段
        String[] segments = path.split("/");
        String fileName = segments[segments.length - 1];
        assertTrue(fileName.matches("\\d{17}"), fileName);
    }

    @Test
    void extractDirPathShouldReturnNullOnBlankOrNoSlash() {
        assertNull(pathHelper.extractDirPath(null));
        assertNull(pathHelper.extractDirPath(""));
        assertNull(pathHelper.extractDirPath("file.jpg"));
        assertEquals("a/b", pathHelper.extractDirPath("a/b/c.jpg"));
    }

    @Test
    void extractDirectoryLevelsShouldBuildLevelHierarchy() {
        List<MdmFileosDirectory> levels = pathHelper.extractDirectoryLevels("app/dev/cat/file.jpg", "bkt");
        assertEquals(3, levels.size());

        assertEquals("app", levels.get(0).getDirName());
        assertEquals("app", levels.get(0).getDirPath());
        assertEquals(1, levels.get(0).getDirLevel());
        assertEquals("", levels.get(0).getParentPath());
        assertEquals("bkt", levels.get(0).getBucketName());

        assertEquals("cat", levels.get(2).getDirName());
        assertEquals("app/dev/cat", levels.get(2).getDirPath());
        assertEquals(3, levels.get(2).getDirLevel());
        assertEquals("app/dev", levels.get(2).getParentPath());
    }

    @Test
    void extractDirectoryLevelsShouldReturnEmptyOnBlankOrNoDir() {
        assertTrue(pathHelper.extractDirectoryLevels(null, "bkt").isEmpty());
        assertTrue(pathHelper.extractDirectoryLevels("", "bkt").isEmpty());
        assertTrue(pathHelper.extractDirectoryLevels("file.jpg", "bkt").isEmpty());
    }

}
