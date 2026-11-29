package com.wkclz.micro.material.bean;

import com.wkclz.micro.material.bean.dto.MdmMaterialDto;
import com.wkclz.micro.material.bean.dto.MdmMaterialGroupDto;
import com.wkclz.micro.material.bean.dto.MdmMaterialRefDto;
import com.wkclz.micro.material.bean.dto.MdmMaterialTransferLogDto;
import com.wkclz.micro.material.bean.dto.MdmMaterialVersionDto;
import com.wkclz.micro.material.bean.entity.MdmMaterial;
import com.wkclz.micro.material.bean.entity.MdmMaterialGroup;
import com.wkclz.micro.material.bean.entity.MdmMaterialRef;
import com.wkclz.micro.material.bean.entity.MdmMaterialTransferLog;
import com.wkclz.micro.material.bean.entity.MdmMaterialVersion;
import com.wkclz.micro.material.bean.req.MaterialBatchCreateReq;
import com.wkclz.micro.material.bean.req.MaterialCreateReq;
import com.wkclz.micro.material.bean.req.MaterialGroupCreateReq;
import com.wkclz.micro.material.bean.req.MaterialGroupMoveReq;
import com.wkclz.micro.material.bean.req.MaterialGroupRemoveReq;
import com.wkclz.micro.material.bean.req.MaterialGroupSortReq;
import com.wkclz.micro.material.bean.req.MaterialGroupUpdateReq;
import com.wkclz.micro.material.bean.req.MaterialInfoReq;
import com.wkclz.micro.material.bean.req.MaterialLinkCheckReq;
import com.wkclz.micro.material.bean.req.MaterialLinkCreateReq;
import com.wkclz.micro.material.bean.req.MaterialMoveReq;
import com.wkclz.micro.material.bean.req.MaterialPageReq;
import com.wkclz.micro.material.bean.req.MaterialPickerListReq;
import com.wkclz.micro.material.bean.req.MaterialRefBindReq;
import com.wkclz.micro.material.bean.req.MaterialRefListReq;
import com.wkclz.micro.material.bean.req.MaterialRefUnbindReq;
import com.wkclz.micro.material.bean.req.MaterialRemoveReq;
import com.wkclz.micro.material.bean.req.MaterialReplaceFileReq;
import com.wkclz.micro.material.bean.req.MaterialRestoreReq;
import com.wkclz.micro.material.bean.req.MaterialTransferCreateReq;
import com.wkclz.micro.material.bean.req.MaterialTransferLogReq;
import com.wkclz.micro.material.bean.req.MaterialUpdateReq;
import com.wkclz.micro.material.bean.req.MaterialVersionListReq;
import com.wkclz.micro.material.bean.req.MaterialVersionRollbackReq;
import com.wkclz.micro.material.bean.req.MaterialVisibilityReq;
import com.wkclz.micro.material.bean.resp.MaterialBatchCreateResp;
import com.wkclz.micro.material.bean.resp.MaterialDistributionResp;
import com.wkclz.micro.material.bean.resp.MaterialGroupResp;
import com.wkclz.micro.material.bean.resp.MaterialGroupTreeResp;
import com.wkclz.micro.material.bean.resp.MaterialPageResp;
import com.wkclz.micro.material.bean.resp.MaterialRefCheckResp;
import com.wkclz.micro.material.bean.resp.MaterialRefResp;
import com.wkclz.micro.material.bean.resp.MaterialResp;
import com.wkclz.micro.material.bean.resp.MaterialTransferLogResp;
import com.wkclz.micro.material.bean.resp.MaterialVersionResp;
import com.wkclz.micro.testsupport.CopyCoverageTestSupport;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * bean 包全量覆盖测试：
 * 实体手写 copy/copyIfNotNull 与枚举外的全部类经 CopyCoverageTestSupport.coverAll 枚举；
 * 5 个 Dto 的单参 copy(Entity) 签名不匹配通用工具，在此逐一手动覆盖。
 */
class BeanCopyCoverageTest {

    /**
     * bean 包下全部类（entity/dto/req/resp），供 coverAll 全量枚举
     */
    private static List<Class<?>> allBeanClasses() {
        return List.of(
                // entity
                MdmMaterial.class,
                MdmMaterialGroup.class,
                MdmMaterialRef.class,
                MdmMaterialTransferLog.class,
                MdmMaterialVersion.class,
                // dto
                MdmMaterialDto.class,
                MdmMaterialGroupDto.class,
                MdmMaterialRefDto.class,
                MdmMaterialTransferLogDto.class,
                MdmMaterialVersionDto.class,
                // req
                MaterialBatchCreateReq.class,
                MaterialBatchCreateReq.MaterialCreateItem.class,
                MaterialCreateReq.class,
                MaterialGroupCreateReq.class,
                MaterialGroupMoveReq.class,
                MaterialGroupRemoveReq.class,
                MaterialGroupSortReq.class,
                MaterialGroupUpdateReq.class,
                MaterialInfoReq.class,
                MaterialLinkCheckReq.class,
                MaterialLinkCreateReq.class,
                MaterialMoveReq.class,
                MaterialPageReq.class,
                MaterialPickerListReq.class,
                MaterialRefBindReq.class,
                MaterialRefListReq.class,
                MaterialRefUnbindReq.class,
                MaterialRemoveReq.class,
                MaterialReplaceFileReq.class,
                MaterialRestoreReq.class,
                MaterialTransferCreateReq.class,
                MaterialTransferLogReq.class,
                MaterialUpdateReq.class,
                MaterialVersionListReq.class,
                MaterialVersionRollbackReq.class,
                MaterialVisibilityReq.class,
                // resp
                MaterialBatchCreateResp.class,
                MaterialDistributionResp.class,
                MaterialGroupResp.class,
                MaterialGroupTreeResp.class,
                MaterialPageResp.class,
                MaterialRefCheckResp.class,
                MaterialRefResp.class,
                MaterialResp.class,
                MaterialTransferLogResp.class,
                MaterialVersionResp.class
        );
    }

    @Test
    void shouldCoverAllBeanCopyMethods() {
        // 实体手写 copy/copyIfNotNull 由通用工具反射断言（仅当前类声明字段，天然兼容）；
        // 其余类无手写拷贝方法，安全空遍历
        CopyCoverageTestSupport.coverAll(allBeanClasses());
    }

    @Test
    void shouldInstantiateAllBeanClasses() throws Exception {
        for (Class<?> type : allBeanClasses()) {
            var ctor = type.getDeclaredConstructor();
            ctor.setAccessible(true);
            assertNotNull(ctor.newInstance(), type.getSimpleName() + " should be instantiable");
        }
    }

    @Test
    void materialDtoCopyShouldMapEntityFields() {
        MdmMaterial source = filledMaterial();
        MdmMaterialDto dto = MdmMaterialDto.copy(source);
        assertNotNull(dto);
        assertEquals(source.getMaterialCode(), dto.getMaterialCode());
        assertEquals(source.getFileName(), dto.getFileName());
        assertEquals(source.getTenantCode(), dto.getTenantCode());
    }

    @Test
    void materialGroupDtoCopyShouldMapEntityFields() {
        MdmMaterialGroup source = new MdmMaterialGroup();
        source.setGroupCode("G1");
        source.setParentCode("0");
        source.setGroupName("分组");
        MdmMaterialGroupDto dto = MdmMaterialGroupDto.copy(source);
        assertNotNull(dto);
        assertEquals("G1", dto.getGroupCode());
        assertEquals("0", dto.getParentCode());
        assertEquals("分组", dto.getGroupName());
    }

    @Test
    void materialRefDtoCopyShouldMapEntityFields() {
        MdmMaterialRef source = new MdmMaterialRef();
        source.setMaterialCode("M1");
        source.setBizType("FORM");
        source.setBizCode("F1");
        MdmMaterialRefDto dto = MdmMaterialRefDto.copy(source);
        assertNotNull(dto);
        assertEquals("M1", dto.getMaterialCode());
        assertEquals("FORM", dto.getBizType());
        assertEquals("F1", dto.getBizCode());
    }

    @Test
    void materialTransferLogDtoCopyShouldMapEntityFields() {
        MdmMaterialTransferLog source = new MdmMaterialTransferLog();
        source.setMaterialCode("M1");
        source.setFromUserCode("U001");
        source.setToUserCode("U002");
        source.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        MdmMaterialTransferLogDto dto = MdmMaterialTransferLogDto.copy(source);
        assertNotNull(dto);
        assertEquals("M1", dto.getMaterialCode());
        assertEquals("U001", dto.getFromUserCode());
        assertEquals("U002", dto.getToUserCode());
    }

    @Test
    void materialVersionDtoCopyShouldMapEntityFields() {
        MdmMaterialVersion source = new MdmMaterialVersion();
        source.setMaterialCode("M1");
        source.setVersionNo(2);
        source.setFileId("F1");
        MdmMaterialVersionDto dto = MdmMaterialVersionDto.copy(source);
        assertNotNull(dto);
        assertEquals("M1", dto.getMaterialCode());
        assertEquals(2, dto.getVersionNo());
        assertEquals("F1", dto.getFileId());
    }

    private MdmMaterial filledMaterial() {
        MdmMaterial material = new MdmMaterial();
        material.setMaterialCode("M1");
        material.setMaterialName("素材");
        material.setMaterialType("IMAGE");
        material.setSourceType("UPLOAD");
        material.setFileId("F1");
        material.setFileName("a.png");
        material.setFileSize(10L);
        material.setTenantCode("T001");
        material.setUserCode("U001");
        return material;
    }
}
