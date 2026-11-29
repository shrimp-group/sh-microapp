package com.wkclz.micro.material.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.fileos.api.FileosSignApi;
import com.wkclz.micro.material.bean.entity.MdmMaterial;
import com.wkclz.micro.material.bean.entity.MdmMaterialGroup;
import com.wkclz.micro.material.bean.req.MaterialPickerListReq;
import com.wkclz.micro.material.bean.resp.MaterialGroupTreeResp;
import com.wkclz.micro.material.bean.resp.MaterialPageResp;
import com.wkclz.micro.material.service.MdmMaterialGroupService;
import com.wkclz.micro.material.service.MdmMaterialService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 素材选择器 REST 单元测试（mock Service/签名 API）
 * 覆盖 customer 端点：选择器素材列表与选择器分组树
 */
@ExtendWith(MockitoExtension.class)
class MaterialPickerRestTest {

    @Mock
    private FileosSignApi fileosSignApi;
    @Mock
    private MdmMaterialService mdmMaterialService;
    @Mock
    private MdmMaterialGroupService mdmMaterialGroupService;

    @InjectMocks
    private MaterialPickerRest materialPickerRest;

    @Test
    void listShouldConvertAndSignRecords() {
        MdmMaterial record = new MdmMaterial();
        record.setId(1L);
        record.setMaterialCode("M1");
        record.setFileId("F1");
        when(mdmMaterialService.getPickerPage(any(MdmMaterial.class)))
                .thenReturn(PageData.of(List.of(record), 1L, 1L, 10L));

        R<PageData<MaterialPageResp>> result = materialPickerRest.list(new MaterialPickerListReq());

        assertNotNull(result.getData());
        assertEquals(1, result.getData().getRecords().size());
        assertEquals("M1", result.getData().getRecords().get(0).getMaterialCode());
        verify(fileosSignApi).sign(ArgumentMatchers.<List<MaterialPageResp>>any(),
                ArgumentMatchers.<Function<MaterialPageResp, String>>any(),
                ArgumentMatchers.<BiConsumer<MaterialPageResp, String>>any());
    }

    @Test
    void groupsShouldAssembleNestedTree() {
        MdmMaterialGroup root = new MdmMaterialGroup();
        root.setGroupCode("G1");
        root.setParentCode("0");
        MdmMaterialGroup child = new MdmMaterialGroup();
        child.setGroupCode("G2");
        child.setParentCode("G1");
        when(mdmMaterialGroupService.getPickerTree()).thenReturn(List.of(root, child));

        R<List<MaterialGroupTreeResp>> result = materialPickerRest.groups();

        assertEquals(1, result.getData().size());
        assertEquals("G1", result.getData().get(0).getGroupCode());
        assertEquals(1, result.getData().get(0).getChildren().size());
        assertEquals("G2", result.getData().get(0).getChildren().get(0).getGroupCode());
    }

    @Test
    void groupsShouldReturnEmptyWhenNoGroups() {
        when(mdmMaterialGroupService.getPickerTree()).thenReturn(List.of());

        R<List<MaterialGroupTreeResp>> result = materialPickerRest.groups();

        assertNotNull(result.getData());
        assertEquals(0, result.getData().size());
    }
}
