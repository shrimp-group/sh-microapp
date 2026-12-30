package com.wkclz.micro.form.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.form.bean.entity.FormField;
import com.wkclz.micro.form.bean.entity.FormVersion;
import com.wkclz.micro.form.bean.req.FormInfoInfoReq;
import com.wkclz.micro.form.bean.req.VersionCreateReq;
import com.wkclz.micro.form.bean.req.VersionPageReq;
import com.wkclz.micro.form.bean.resp.VersionResp;
import com.wkclz.micro.form.service.FormVersionService;
import com.wkclz.web.bean.RemoveReq;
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
 * 版本管理 REST 单元测试：分页/详情/开新草稿/发布/删除，及业务版本号 formVersion → version 的响应映射
 */
@ExtendWith(MockitoExtension.class)
class FormVersionRestTest {

    @Mock
    private FormVersionService formVersionService;

    @InjectMocks
    private FormVersionRest formVersionRest;

    private FormVersion version(Long id, int formVersion, String status) {
        FormVersion version = new FormVersion();
        version.setId(id);
        version.setFormCode("F1");
        version.setFormVersion(formVersion);
        version.setVersionStatus(status);
        return version;
    }

    @Test
    void versionPageShouldMapVersionNumber() {
        when(formVersionService.getVersionPage(any(FormVersion.class))).thenReturn(
            PageData.of(List.of(version(1L, 2, "PUBLISHED")), 1L));

        R<PageData<VersionResp>> result = formVersionRest.versionPage(new VersionPageReq());

        assertEquals(1, result.getData().getRecords().size());
        assertEquals(2, result.getData().getRecords().get(0).getVersion());
    }

    @Test
    void versionInfoShouldCarryFields() {
        when(formVersionService.getVersionInfo(1L)).thenReturn(new FormVersionService.VersionInfo(
            version(1L, 1, "DRAFT"), List.of(new FormField())));

        FormInfoInfoReq req = new FormInfoInfoReq();
        req.setId(1L);
        R<VersionResp> result = formVersionRest.versionInfo(req);

        assertEquals(1, result.getData().getVersion());
        assertEquals(1, result.getData().getFields().size());
    }

    @Test
    void versionCreateShouldReturnDraft() {
        when(formVersionService.createDraft("F1")).thenReturn(version(1L, 3, "DRAFT"));

        VersionCreateReq req = new VersionCreateReq();
        req.setFormCode("F1");
        R<VersionResp> result = formVersionRest.versionCreate(req);

        assertEquals(3, result.getData().getVersion());
        assertEquals("DRAFT", result.getData().getVersionStatus());
    }

    @Test
    void versionPublishShouldPassIdAndReturnResp() {
        when(formVersionService.publish(1L)).thenReturn(version(1L, 2, "PUBLISHED"));

        R<VersionResp> result = formVersionRest.versionPublish(1L);

        assertEquals(2, result.getData().getVersion());
    }

    @Test
    void versionRemoveShouldDelegate() {
        when(formVersionService.remove(1L)).thenReturn(1);

        RemoveReq req = new RemoveReq();
        req.setId(1L);
        R<Integer> result = formVersionRest.versionRemove(req);

        assertEquals(1, result.getData());
    }

}
