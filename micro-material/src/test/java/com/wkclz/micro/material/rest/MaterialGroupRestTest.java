package com.wkclz.micro.material.rest;

import com.wkclz.core.base.R;
import com.wkclz.micro.material.bean.entity.MdmMaterialGroup;
import com.wkclz.micro.material.bean.req.MaterialGroupCreateReq;
import com.wkclz.micro.material.bean.req.MaterialGroupMoveReq;
import com.wkclz.micro.material.bean.req.MaterialGroupRemoveReq;
import com.wkclz.micro.material.bean.req.MaterialGroupSortReq;
import com.wkclz.micro.material.bean.req.MaterialGroupUpdateReq;
import com.wkclz.micro.material.bean.resp.MaterialGroupTreeResp;
import com.wkclz.micro.material.service.MdmMaterialGroupService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 素材分组管理 REST 单元测试（mock Service）
 * 覆盖 manage 分组 7 个端点：树/详情/新增/修改/删除/移动/排序，含树形组装分支
 */
@ExtendWith(MockitoExtension.class)
class MaterialGroupRestTest {

    @Mock
    private MdmMaterialGroupService mdmMaterialGroupService;

    @InjectMocks
    private MaterialGroupRest materialGroupRest;

    private MdmMaterialGroup group(Long id, String groupCode, String parentCode, String groupName) {
        MdmMaterialGroup group = new MdmMaterialGroup();
        group.setId(id);
        group.setGroupCode(groupCode);
        group.setParentCode(parentCode);
        group.setGroupName(groupName);
        group.setGroupType("PERSONAL");
        return group;
    }

    @Test
    void treeShouldAssembleParentChildStructure() {
        when(mdmMaterialGroupService.getTree()).thenReturn(List.of(
                group(1L, "G1", "0", "根分组"),
                group(2L, "G2", "G1", "子分组")));

        R<List<MaterialGroupTreeResp>> result = materialGroupRest.tree();

        assertEquals(1, result.getData().size());
        assertEquals("G1", result.getData().get(0).getGroupCode());
        assertEquals(1, result.getData().get(0).getChildren().size());
        assertEquals("G2", result.getData().get(0).getChildren().get(0).getGroupCode());
    }

    @Test
    void treeShouldTreatMissingParentAsRoot() {
        when(mdmMaterialGroupService.getTree()).thenReturn(List.of(
                group(1L, "G1", "GONE", "孤儿分组")));

        R<List<MaterialGroupTreeResp>> result = materialGroupRest.tree();

        assertEquals(1, result.getData().size());
        assertNotNull(result.getData().get(0).getChildren());
    }

    @Test
    void treeShouldReturnEmptyWhenNoGroups() {
        when(mdmMaterialGroupService.getTree()).thenReturn(List.of());

        R<List<MaterialGroupTreeResp>> result = materialGroupRest.tree();

        assertNotNull(result.getData());
        assertEquals(0, result.getData().size());
    }

    @Test
    void infoShouldReturnErrorWhenGroupAbsent() {
        when(mdmMaterialGroupService.selectById(9L)).thenReturn(null);

        R<MaterialGroupTreeResp> result = materialGroupRest.info(9L);

        assertEquals("分组不存在", result.getMsg());
    }

    @Test
    void infoShouldReturnGroupWhenPresent() {
        when(mdmMaterialGroupService.selectById(1L)).thenReturn(group(1L, "G1", "0", "根分组"));

        R<MaterialGroupTreeResp> result = materialGroupRest.info(1L);

        assertEquals("G1", result.getData().getGroupCode());
        assertEquals("根分组", result.getData().getGroupName());
    }

    @Test
    void createShouldNormalizeNullParentAndType() {
        MaterialGroupCreateReq req = new MaterialGroupCreateReq();
        req.setGroupName("根分组");
        when(mdmMaterialGroupService.create(any(MdmMaterialGroup.class))).thenAnswer(invocation -> invocation.getArgument(0));

        R<com.wkclz.micro.material.bean.resp.MaterialGroupResp> result = materialGroupRest.create(req);

        assertEquals("0", result.getData().getParentCode());
        assertEquals("PERSONAL", result.getData().getGroupType());
        assertEquals("根分组", result.getData().getGroupName());
    }

    @Test
    void createShouldKeepExplicitParentAndType() {
        MaterialGroupCreateReq req = new MaterialGroupCreateReq();
        req.setParentCode("G1");
        req.setGroupName("子分组");
        req.setGroupType("SYSTEM");
        when(mdmMaterialGroupService.create(any(MdmMaterialGroup.class))).thenAnswer(invocation -> invocation.getArgument(0));

        R<com.wkclz.micro.material.bean.resp.MaterialGroupResp> result = materialGroupRest.create(req);

        assertEquals("G1", result.getData().getParentCode());
        assertEquals("SYSTEM", result.getData().getGroupType());
    }

    @Test
    void updateShouldConvertReqAndDelegate() {
        MaterialGroupUpdateReq req = new MaterialGroupUpdateReq();
        req.setId(1L);
        req.setVersion(2);
        req.setGroupName("新名称");
        when(mdmMaterialGroupService.update(any(MdmMaterialGroup.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        R<com.wkclz.micro.material.bean.resp.MaterialGroupResp> result = materialGroupRest.update(req);

        assertEquals("新名称", result.getData().getGroupName());
        ArgumentCaptor<MdmMaterialGroup> captor = ArgumentCaptor.forClass(MdmMaterialGroup.class);
        verify(mdmMaterialGroupService).update(captor.capture());
        assertEquals(1L, captor.getValue().getId());
        assertEquals(2, captor.getValue().getVersion());
    }

    @Test
    void removeShouldDelegateWithId() {
        MaterialGroupRemoveReq req = new MaterialGroupRemoveReq();
        req.setId(1L);
        when(mdmMaterialGroupService.remove(any(MdmMaterialGroup.class))).thenReturn(1);

        R<Integer> result = materialGroupRest.remove(req);

        assertEquals(1, result.getData());
        ArgumentCaptor<MdmMaterialGroup> captor = ArgumentCaptor.forClass(MdmMaterialGroup.class);
        verify(mdmMaterialGroupService).remove(captor.capture());
        assertEquals(1L, captor.getValue().getId());
    }

    @Test
    void moveShouldDelegateWithIdVersionParent() {
        MaterialGroupMoveReq req = new MaterialGroupMoveReq();
        req.setId(1L);
        req.setVersion(2);
        req.setParentCode("G9");
        when(mdmMaterialGroupService.move(1L, 2, "G9")).thenReturn(1);

        R<Integer> result = materialGroupRest.move(req);

        assertEquals(1, result.getData());
        verify(mdmMaterialGroupService).move(1L, 2, "G9");
    }

    @Test
    void sortShouldDelegateIds() {
        MaterialGroupSortReq req = new MaterialGroupSortReq();
        req.setIds(List.of(3L, 1L));
        when(mdmMaterialGroupService.sort(List.of(3L, 1L))).thenReturn(2);

        R<Integer> result = materialGroupRest.sort(req);

        assertEquals(2, result.getData());
        verify(mdmMaterialGroupService).sort(List.of(3L, 1L));
    }
}
