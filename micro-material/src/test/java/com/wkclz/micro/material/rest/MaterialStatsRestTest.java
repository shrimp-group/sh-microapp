package com.wkclz.micro.material.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.micro.material.bean.entity.MdmMaterial;
import com.wkclz.micro.material.bean.req.MaterialPageReq;
import com.wkclz.micro.material.bean.resp.MaterialDistributionResp;
import com.wkclz.micro.material.bean.resp.MaterialPageResp;
import com.wkclz.micro.material.service.MdmMaterialService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 素材统计 REST 单元测试（mock Service）
 * 覆盖 manage 统计 2 个端点：热门分页、类型分布（过滤空类型并计数）
 */
@ExtendWith(MockitoExtension.class)
class MaterialStatsRestTest {

    @Mock
    private MdmMaterialService mdmMaterialService;

    @InjectMocks
    private MaterialStatsRest materialStatsRest;

    @AfterEach
    void tearDown() {
        IdentityContext.clear();
    }

    @Test
    void hotShouldDelegateHotPage() {
        MdmMaterial record = new MdmMaterial();
        record.setId(1L);
        record.setMaterialCode("M1");
        when(mdmMaterialService.getHotPage(any(MdmMaterial.class))).thenReturn(PageData.of(List.of(record), 1L, 1L, 10L));

        R<PageData<MaterialPageResp>> result = materialStatsRest.hot(new MaterialPageReq());

        assertEquals(1, result.getData().getRecords().size());
        assertEquals("M1", result.getData().getRecords().get(0).getMaterialCode());
    }

    @Test
    void distributionShouldGroupByMaterialType() {
        IdentityContext.setTenantCode("T001");
        MdmMaterial image1 = new MdmMaterial();
        image1.setMaterialType("IMAGE");
        MdmMaterial image2 = new MdmMaterial();
        image2.setMaterialType("IMAGE");
        MdmMaterial video = new MdmMaterial();
        video.setMaterialType("VIDEO");
        MdmMaterial noType = new MdmMaterial();
        noType.setMaterialType(null);
        when(mdmMaterialService.selectByEntity(any(MdmMaterial.class))).thenReturn(List.of(image1, image2, video, noType));

        R<List<MaterialDistributionResp>> result = materialStatsRest.distribution();

        assertEquals(2, result.getData().size());
        ArgumentCaptor<MdmMaterial> captor = ArgumentCaptor.forClass(MdmMaterial.class);
        verify(mdmMaterialService).selectByEntity(captor.capture());
        assertEquals("T001", captor.getValue().getTenantCode());

        MaterialDistributionResp imageResp = result.getData().stream()
                .filter(item -> "IMAGE".equals(item.getMaterialType())).findFirst().orElseThrow();
        assertEquals(2L, imageResp.getCount());
        MaterialDistributionResp videoResp = result.getData().stream()
                .filter(item -> "VIDEO".equals(item.getMaterialType())).findFirst().orElseThrow();
        assertEquals(1L, videoResp.getCount());
    }

    @Test
    void distributionShouldReturnEmptyWhenNoMaterials() {
        IdentityContext.setTenantCode("T001");
        when(mdmMaterialService.selectByEntity(any(MdmMaterial.class))).thenReturn(List.of());

        R<List<MaterialDistributionResp>> result = materialStatsRest.distribution();

        assertEquals(0, result.getData().size());
    }
}
