package com.wkclz.micro.material.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.fileos.api.FileosSignApi;
import com.wkclz.micro.material.bean.entity.MdmMaterial;
import com.wkclz.micro.material.bean.req.MaterialBatchCreateReq;
import com.wkclz.micro.material.bean.req.MaterialCreateReq;
import com.wkclz.micro.material.bean.req.MaterialInfoReq;
import com.wkclz.micro.material.bean.req.MaterialLinkCheckReq;
import com.wkclz.micro.material.bean.req.MaterialLinkCreateReq;
import com.wkclz.micro.material.bean.req.MaterialMoveReq;
import com.wkclz.micro.material.bean.req.MaterialPageReq;
import com.wkclz.micro.material.bean.req.MaterialRemoveReq;
import com.wkclz.micro.material.bean.req.MaterialReplaceFileReq;
import com.wkclz.micro.material.bean.req.MaterialRestoreReq;
import com.wkclz.micro.material.bean.req.MaterialUpdateReq;
import com.wkclz.micro.material.bean.req.MaterialVisibilityReq;
import com.wkclz.micro.material.bean.resp.MaterialPageResp;
import com.wkclz.micro.material.bean.resp.MaterialResp;
import com.wkclz.micro.material.service.MdmMaterialService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 素材管理 REST 单元测试（mock Service/签名 API）
 * 覆盖 manage 素材 12 个端点：分页/详情/创建/批量创建/链接引入/链接检测/修改/删除/恢复/移动/替换文件/可见性
 */
@ExtendWith(MockitoExtension.class)
class MaterialRestTest {

    @Mock
    private FileosSignApi fileosSignApi;
    @Mock
    private MdmMaterialService mdmMaterialService;

    @InjectMocks
    private MaterialRest materialRest;

    private MdmMaterial material(Long id, String fileId) {
        MdmMaterial material = new MdmMaterial();
        material.setId(id);
        material.setMaterialCode("M" + id);
        material.setMaterialName("素材" + id);
        material.setMaterialType("IMAGE");
        material.setSourceType("UPLOAD");
        material.setFileId(fileId);
        material.setFileName("a.png");
        material.setFileSize(10L);
        return material;
    }

    private PageData<MdmMaterial> pageData(MdmMaterial record) {
        return PageData.of(List.of(record), 1L, 1L, 10L);
    }

    @Test
    void pageShouldConvertAndSignRecords() {
        when(mdmMaterialService.getPage(any(MdmMaterial.class))).thenReturn(pageData(material(1L, "F1")));

        R<PageData<MaterialPageResp>> result = materialRest.page(new MaterialPageReq());

        assertNotNull(result.getData());
        assertEquals(1, result.getData().getRecords().size());
        assertEquals("M1", result.getData().getRecords().get(0).getMaterialCode());
        verify(fileosSignApi).sign(ArgumentMatchers.<List<MaterialPageResp>>any(),
                ArgumentMatchers.<Function<MaterialPageResp, String>>any(),
                ArgumentMatchers.<BiConsumer<MaterialPageResp, String>>any());
    }

    @Test
    void infoShouldSignUrlWhenFileIdPresent() {
        when(mdmMaterialService.getInfo(1L)).thenReturn(material(1L, "F1"));
        when(fileosSignApi.sign("F1")).thenReturn("http://signed/a.png");

        R<MaterialResp> result = materialRest.info(reqOf(1L));

        assertEquals("M1", result.getData().getMaterialCode());
        assertEquals("http://signed/a.png", result.getData().getSignedUrl());
    }

    @Test
    void infoShouldSkipSignWhenFileIdAbsent() {
        when(mdmMaterialService.getInfo(2L)).thenReturn(material(2L, null));

        R<MaterialResp> result = materialRest.info(reqOf(2L));

        assertEquals("M2", result.getData().getMaterialCode());
        assertNull(result.getData().getSignedUrl());
        verify(fileosSignApi, never()).sign(any(String.class));
    }

    private MaterialInfoReq reqOf(Long id) {
        MaterialInfoReq req = new MaterialInfoReq();
        req.setId(id);
        return req;
    }

    @Test
    void createShouldDelegateWithReqFields() {
        MaterialCreateReq req = new MaterialCreateReq();
        req.setFileId("F1");
        req.setFileName("a.png");
        req.setFileSize(10L);
        req.setMaterialName("素材");
        req.setMaterialType("IMAGE");
        req.setGroupCode("G1");
        req.setVisibility("PUBLIC");
        req.setDescription("描述");
        when(mdmMaterialService.create("F1", "a.png", 10L, "素材", "IMAGE", "G1", "PUBLIC", "描述"))
                .thenReturn(material(1L, "F1"));

        R<MaterialResp> result = materialRest.create(req);

        assertEquals("M1", result.getData().getMaterialCode());
    }

    @Test
    void batchCreateShouldWrapResults() {
        MaterialBatchCreateReq req = new MaterialBatchCreateReq();
        MaterialBatchCreateReq.MaterialCreateItem item = new MaterialBatchCreateReq.MaterialCreateItem();
        item.setFileId("F1");
        item.setFileName("a.png");
        req.setItems(List.of(item));
        when(mdmMaterialService.batchCreate(req)).thenReturn(List.of(material(1L, "F1")));

        R<com.wkclz.micro.material.bean.resp.MaterialBatchCreateResp> result = materialRest.batchCreate(req);

        assertEquals(1, result.getData().getMaterials().size());
        assertEquals("M1", result.getData().getMaterials().get(0).getMaterialCode());
    }

    @Test
    void linkCreateShouldDelegateWithReqFields() {
        MaterialLinkCreateReq req = new MaterialLinkCreateReq();
        req.setMaterialName("链接素材");
        req.setMaterialType("OTHER");
        req.setLinkUrl("http://example.com/a");
        req.setGroupCode("G1");
        req.setVisibility("PUBLIC");
        req.setDescription("描述");
        when(mdmMaterialService.linkCreate("链接素材", "OTHER", "http://example.com/a", "G1", "PUBLIC", "描述"))
                .thenReturn(material(1L, null));

        R<MaterialResp> result = materialRest.linkCreate(req);

        assertEquals("M1", result.getData().getMaterialCode());
    }

    @Test
    void linkCheckShouldReturnStatusMap() {
        MaterialLinkCheckReq req = new MaterialLinkCheckReq();
        req.setLinkUrl("http://example.com/a");
        when(mdmMaterialService.checkLink("http://example.com/a")).thenReturn("VALID");

        R<Map<String, String>> result = materialRest.linkCheck(req);

        assertEquals("VALID", result.getData().get("linkStatus"));
    }

    @Test
    void updateShouldConvertReqAndDelegate() {
        MaterialUpdateReq req = new MaterialUpdateReq();
        req.setId(1L);
        req.setVersion(2);
        req.setMaterialName("新名称");
        req.setDescription("新描述");
        when(mdmMaterialService.update(any(MdmMaterial.class))).thenReturn(1);

        R<Integer> result = materialRest.update(req);

        assertEquals(1, result.getData());
        ArgumentCaptor<MdmMaterial> captor = ArgumentCaptor.forClass(MdmMaterial.class);
        verify(mdmMaterialService).update(captor.capture());
        assertEquals(1L, captor.getValue().getId());
        assertEquals(2, captor.getValue().getVersion());
        assertEquals("新名称", captor.getValue().getMaterialName());
        assertEquals("新描述", captor.getValue().getDescription());
    }

    @Test
    void removeShouldDelegateIds() {
        MaterialRemoveReq req = new MaterialRemoveReq();
        req.setIds(List.of(1L, 2L));
        when(mdmMaterialService.remove(List.of(1L, 2L))).thenReturn(2);

        R<Integer> result = materialRest.remove(req);

        assertEquals(2, result.getData());
        verify(mdmMaterialService).remove(List.of(1L, 2L));
    }

    @Test
    void restoreShouldDelegateIds() {
        MaterialRestoreReq req = new MaterialRestoreReq();
        req.setIds(List.of(1L));
        when(mdmMaterialService.restore(List.of(1L))).thenReturn(1);

        R<Integer> result = materialRest.restore(req);

        assertEquals(1, result.getData());
        verify(mdmMaterialService).restore(List.of(1L));
    }

    @Test
    void moveShouldDelegateIdsAndGroupCode() {
        MaterialMoveReq req = new MaterialMoveReq();
        req.setIds(List.of(1L));
        req.setGroupCode("G2");
        when(mdmMaterialService.move(List.of(1L), "G2")).thenReturn(1);

        R<Integer> result = materialRest.move(req);

        assertEquals(1, result.getData());
        verify(mdmMaterialService).move(List.of(1L), "G2");
    }

    @Test
    void replaceFileShouldDelegateWithReqFields() {
        MaterialReplaceFileReq req = new MaterialReplaceFileReq();
        req.setId(1L);
        req.setVersion(2);
        req.setFileId("F2");
        req.setFileName("b.png");
        req.setFileSize(20L);
        when(mdmMaterialService.replaceFile(1L, 2, "F2", "b.png", 20L)).thenReturn(material(1L, "F2"));

        R<MaterialResp> result = materialRest.replaceFile(req);

        assertEquals("M1", result.getData().getMaterialCode());
    }

    @Test
    void visibilityShouldDelegateIdsAndVisibility() {
        MaterialVisibilityReq req = new MaterialVisibilityReq();
        req.setIds(List.of(1L));
        req.setVisibility("PRIVATE");
        when(mdmMaterialService.updateVisibility(List.of(1L), "PRIVATE")).thenReturn(1);

        R<Integer> result = materialRest.visibility(req);

        assertEquals(1, result.getData());
        verify(mdmMaterialService).updateVisibility(List.of(1L), "PRIVATE");
    }
}
