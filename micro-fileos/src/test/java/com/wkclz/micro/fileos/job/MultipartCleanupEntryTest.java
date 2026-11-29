package com.wkclz.micro.fileos.job;

import com.wkclz.micro.fileos.config.FileosConfig;
import com.wkclz.micro.fileos.job.impl.MultipartCleanupJob;
import com.wkclz.micro.fileos.job.schedule.MultipartCleanupScheduledJob;
import com.wkclz.micro.fileos.job.xxl.MultipartCleanupXxlJob;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 分片清理任务双入口测试（Schedule 开关 / XxlJob 透传）
 */
@ExtendWith(MockitoExtension.class)
class MultipartCleanupEntryTest {

    @Mock
    private MultipartCleanupJob multipartCleanupJob;

    @Mock
    private FileosConfig fileosConfig;

    @InjectMocks
    private MultipartCleanupScheduledJob scheduledJob;

    @InjectMocks
    private MultipartCleanupXxlJob xxlJob;

    @Test
    void scheduledCleanupShouldSkipWhenDisabled() {
        when(fileosConfig.getMultipartCleanupEnabled()).thenReturn(false);
        scheduledJob.cleanup();
        verify(multipartCleanupJob, never()).cleanup();
    }

    @Test
    void scheduledCleanupShouldRunWhenEnabled() {
        when(fileosConfig.getMultipartCleanupEnabled()).thenReturn(true);
        scheduledJob.cleanup();
        verify(multipartCleanupJob).cleanup();
    }

    @Test
    void scheduledCleanupShouldSkipWhenEnabledNull() {
        when(fileosConfig.getMultipartCleanupEnabled()).thenReturn(null);
        scheduledJob.cleanup();
        verify(multipartCleanupJob, never()).cleanup();
    }

    @Test
    void xxlCleanupShouldDelegate() {
        xxlJob.cleanup();
        verify(multipartCleanupJob).cleanup();
    }

}
