package com.wkclz.micro.material.service;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.core.identity.UserIdentity;
import com.wkclz.micro.material.bean.entity.MdmMaterial;
import com.wkclz.micro.material.bean.entity.MdmMaterialGroup;
import com.wkclz.micro.material.cache.MaterialGroupCache;
import com.wkclz.micro.material.mapper.MdmMaterialGroupMapper;
import com.wkclz.micro.material.mapper.MdmMaterialMapper;
import com.wkclz.micro.material.support.MapperInjector;
import com.wkclz.redis.helper.RedisIdGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 素材分组服务单元测试（mock Mapper/缓存）
 * 覆盖：树查询、新增（父级链深度校验）、修改、删除（子分组/素材占用校验）、移动（自身/子树深度校验）、排序
 */
@ExtendWith(MockitoExtension.class)
class MdmMaterialGroupServiceTest {

    private static final int MAX_DEPTH = 5;

    @Mock
    private MdmMaterialGroupMapper groupMapper;
    @Mock
    private MdmMaterialMapper materialMapper;
    @Mock
    private MaterialGroupCache groupCache;
    @Mock
    private RedisIdGenerator redisIdGenerator;

    private MdmMaterialGroupService groupService;

    @BeforeEach
    void setUp() {
        groupService = new MdmMaterialGroupService();
        MapperInjector.inject(groupService, groupMapper);
        ReflectionTestUtils.setField(groupService, "materialMapper", materialMapper);
        ReflectionTestUtils.setField(groupService, "groupCache", groupCache);
        ReflectionTestUtils.setField(groupService, "redisIdGenerator", redisIdGenerator);

        UserIdentity identity = new UserIdentity();
        identity.setUserCode("U001");
        IdentityContext.set(identity, "token");
        IdentityContext.setTenantCode("T001");
    }

    @AfterEach
    void tearDown() {
        IdentityContext.clear();
    }

    private MdmMaterialGroup group(Long id, String groupCode, String parentCode) {
        MdmMaterialGroup group = new MdmMaterialGroup();
        group.setId(id);
        group.setGroupCode(groupCode);
        group.setParentCode(parentCode);
        group.setGroupName("分组-" + groupCode);
        group.setVersion(1);
        return group;
    }

    /**
     * 构造父级分组查询应答：按 selectOneByEntity 入参的 groupCode 返回对应父级
     */
    private void stubParentLookup(Map<String, MdmMaterialGroup> parents) {
        when(groupMapper.selectOneByEntity(any(MdmMaterialGroup.class))).thenAnswer(invocation -> {
            MdmMaterialGroup param = invocation.getArgument(0);
            return parents.get(param.getGroupCode());
        });
    }

    /**
     * 构造 P1→0, P2→P1 ... P5→P4 的父级链（深度 5）
     */
    private Map<String, MdmMaterialGroup> deepParentChain() {
        Map<String, MdmMaterialGroup> parents = new HashMap<>();
        parents.put("P1", group(1L, "P1", "0"));
        parents.put("P2", group(2L, "P2", "P1"));
        parents.put("P3", group(3L, "P3", "P2"));
        parents.put("P4", group(4L, "P4", "P3"));
        parents.put("P5", group(5L, "P5", "P4"));
        return parents;
    }

    @Test
    void getTreeShouldQueryByLoginIdentity() {
        List<MdmMaterialGroup> tree = List.of(group(1L, "G1", "0"));
        when(groupMapper.getGroupTree("T001", "U001")).thenReturn(tree);

        List<MdmMaterialGroup> result = groupService.getTree();

        assertEquals(1, result.size());
        assertEquals("G1", result.get(0).getGroupCode());
    }

    @Test
    void getPickerTreeShouldQueryByLoginIdentity() {
        List<MdmMaterialGroup> tree = List.of(group(2L, "G2", "0"));
        when(groupMapper.getPickerGroupTree("T001", "U001")).thenReturn(tree);

        List<MdmMaterialGroup> result = groupService.getPickerTree();

        assertEquals(1, result.size());
        assertEquals("G2", result.get(0).getGroupCode());
    }

    @Test
    void createShouldNormalizeBlankParentToRoot() {
        when(redisIdGenerator.generateIdWithPrefix("mg_")).thenReturn("mg_001");
        when(groupMapper.insert(any(MdmMaterialGroup.class))).thenReturn(1);

        MdmMaterialGroup entity = new MdmMaterialGroup();
        entity.setGroupName("根分组");

        MdmMaterialGroup result = groupService.create(entity);

        assertEquals("0", result.getParentCode());
        assertEquals("mg_001", result.getGroupCode());
        assertEquals("T001", result.getTenantCode());
        assertEquals("U001", result.getUserCode());
        verify(groupCache).clearCache();
    }

    @Test
    void createShouldKeepRootParentCode() {
        when(redisIdGenerator.generateIdWithPrefix("mg_")).thenReturn("mg_002");
        when(groupMapper.insert(any(MdmMaterialGroup.class))).thenReturn(1);

        MdmMaterialGroup entity = new MdmMaterialGroup();
        entity.setParentCode("0");
        entity.setGroupName("根分组");

        MdmMaterialGroup result = groupService.create(entity);

        assertEquals("0", result.getParentCode());
    }

    @Test
    void createShouldAcceptParentWithinDepthLimit() {
        Map<String, MdmMaterialGroup> parents = new HashMap<>();
        parents.put("P1", group(1L, "P1", "0"));
        stubParentLookup(parents);
        when(redisIdGenerator.generateIdWithPrefix("mg_")).thenReturn("mg_003");
        when(groupMapper.insert(any(MdmMaterialGroup.class))).thenReturn(1);

        MdmMaterialGroup entity = new MdmMaterialGroup();
        entity.setParentCode("P1");
        entity.setGroupName("子分组");

        MdmMaterialGroup result = groupService.create(entity);

        assertEquals("P1", result.getParentCode());
        verify(groupCache).clearCache();
    }

    @Test
    void createShouldRejectWhenParentAbsent() {
        stubParentLookup(new HashMap<>());

        MdmMaterialGroup entity = new MdmMaterialGroup();
        entity.setParentCode("GONE");
        entity.setGroupName("子分组");

        ValidationException ex = assertThrows(ValidationException.class, () -> groupService.create(entity));
        assertEquals("父级分组不存在", ex.getMessage());
    }

    @Test
    void createShouldRejectWhenDepthExceedsLimit() {
        stubParentLookup(deepParentChain());

        MdmMaterialGroup entity = new MdmMaterialGroup();
        entity.setParentCode("P5");
        entity.setGroupName("深层分组");

        ValidationException ex = assertThrows(ValidationException.class, () -> groupService.create(entity));
        assertEquals("分组层级不能超过" + MAX_DEPTH + "级", ex.getMessage());
    }

    @Test
    void updateShouldRejectAbsentGroup() {
        when(groupMapper.selectById(9L)).thenReturn(null);

        MdmMaterialGroup entity = new MdmMaterialGroup();
        entity.setId(9L);

        ValidationException ex = assertThrows(ValidationException.class, () -> groupService.update(entity));
        assertEquals("分组不存在", ex.getMessage());
    }

    @Test
    void updateShouldUpdateAndClearCache() {
        when(groupMapper.selectById(1L)).thenReturn(group(1L, "G1", "0"));

        MdmMaterialGroup entity = new MdmMaterialGroup();
        entity.setId(1L);
        entity.setGroupName("新名称");

        MdmMaterialGroup result = groupService.update(entity);

        assertEquals("新名称", result.getGroupName());
        verify(groupMapper).updateByIdSelective(entity);
        verify(groupCache).clearCache();
    }

    @Test
    void removeShouldRejectAbsentGroup() {
        when(groupMapper.selectById(9L)).thenReturn(null);

        MdmMaterialGroup entity = new MdmMaterialGroup();
        entity.setId(9L);

        ValidationException ex = assertThrows(ValidationException.class, () -> groupService.remove(entity));
        assertEquals("分组不存在", ex.getMessage());
    }

    @Test
    void removeShouldRejectWhenChildrenExist() {
        when(groupMapper.selectById(1L)).thenReturn(group(1L, "G1", "0"));
        when(groupMapper.getChildGroupCodes("G1", "T001")).thenReturn(List.of(group(2L, "G2", "G1")));

        MdmMaterialGroup entity = new MdmMaterialGroup();
        entity.setId(1L);

        ValidationException ex = assertThrows(ValidationException.class, () -> groupService.remove(entity));
        assertEquals("分组下存在子分组，无法删除", ex.getMessage());
    }

    @Test
    void removeShouldRejectWhenMaterialsExist() {
        when(groupMapper.selectById(1L)).thenReturn(group(1L, "G1", "0"));
        when(groupMapper.getChildGroupCodes("G1", "T001")).thenReturn(List.of());
        when(materialMapper.selectCountByEntity(any(MdmMaterial.class))).thenReturn(3L);

        MdmMaterialGroup entity = new MdmMaterialGroup();
        entity.setId(1L);

        ValidationException ex = assertThrows(ValidationException.class, () -> groupService.remove(entity));
        assertEquals("分组下存在素材，请先移动素材到其他分组", ex.getMessage());

        ArgumentCaptor<MdmMaterial> captor = ArgumentCaptor.forClass(MdmMaterial.class);
        verify(materialMapper).selectCountByEntity(captor.capture());
        assertEquals("G1", captor.getValue().getGroupCode());
    }

    @Test
    void removeShouldDeleteAndClearCache() {
        when(groupMapper.selectById(1L)).thenReturn(group(1L, "G1", "0"));
        when(groupMapper.getChildGroupCodes("G1", "T001")).thenReturn(List.of());
        when(materialMapper.selectCountByEntity(any(MdmMaterial.class))).thenReturn(0L);
        when(groupMapper.deleteByIdEntity(any(MdmMaterialGroup.class))).thenReturn(1);

        MdmMaterialGroup entity = new MdmMaterialGroup();
        entity.setId(1L);

        Integer result = groupService.remove(entity);

        assertEquals(1, result);
        verify(groupMapper).deleteByIdEntity(entity);
        verify(groupCache).clearCache();
    }

    @Test
    void moveShouldRejectAbsentGroup() {
        when(groupMapper.selectById(9L)).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class, () -> groupService.move(9L, 1, "0"));
        assertEquals("分组不存在", ex.getMessage());
    }

    @Test
    void moveShouldRejectMoveToSelf() {
        when(groupMapper.selectById(1L)).thenReturn(group(1L, "G1", "0"));

        ValidationException ex = assertThrows(ValidationException.class, () -> groupService.move(1L, 1, "G1"));
        assertEquals("不能将分组移动到自身下", ex.getMessage());
    }

    @Test
    void moveShouldAcceptRootParentWithoutDepthCheck() {
        when(groupMapper.selectById(1L)).thenReturn(group(1L, "G1", "P1"));

        MdmMaterialGroup update = new MdmMaterialGroup();
        update.setParentCode("0");
        when(groupMapper.updateByIdSelective(any(MdmMaterialGroup.class))).thenReturn(1);

        Integer result = groupService.move(1L, 1, "0");

        assertEquals(1, result);
        ArgumentCaptor<MdmMaterialGroup> captor = ArgumentCaptor.forClass(MdmMaterialGroup.class);
        verify(groupMapper).updateByIdSelective(captor.capture());
        assertEquals("0", captor.getValue().getParentCode());
        assertEquals(1, captor.getValue().getVersion());
        verify(groupCache).clearCache();
    }

    @Test
    void moveShouldRejectWhenTargetChainExceedsDepth() {
        when(groupMapper.selectById(1L)).thenReturn(group(1L, "G1", "0"));
        when(groupMapper.getChildGroupCodes("G1", "T001")).thenReturn(List.of());
        stubParentLookup(deepParentChain());

        ValidationException ex = assertThrows(ValidationException.class, () -> groupService.move(1L, 1, "P4"));
        assertEquals("分组层级不能超过" + MAX_DEPTH + "级", ex.getMessage());
    }

    @Test
    void moveShouldAcceptWhenSubtreeFitsTargetChain() {
        MdmMaterialGroup existing = group(1L, "G1", "0");
        when(groupMapper.selectById(1L)).thenReturn(existing);
        // 子树深度：G1 → C1 → 1，总计 2；目标链 P1(深度1) + 子树 2 = 3 ≤ 5
        MdmMaterialGroup child = group(2L, "C1", "G1");
        when(groupMapper.getChildGroupCodes("G1", "T001")).thenReturn(List.of(child));
        when(groupMapper.getChildGroupCodes("C1", "T001")).thenReturn(List.of());
        Map<String, MdmMaterialGroup> parents = new HashMap<>();
        parents.put("P1", group(3L, "P1", "0"));
        stubParentLookup(parents);
        when(groupMapper.updateByIdSelective(any(MdmMaterialGroup.class))).thenReturn(1);

        Integer result = groupService.move(1L, 2, "P1");

        assertEquals(1, result);
        verify(groupCache).clearCache();
    }

    @Test
    void sortShouldUpdateEachGroupWithIncrementalSort() {
        when(groupMapper.updateByIdSelective(any(MdmMaterialGroup.class))).thenReturn(1);

        Integer result = groupService.sort(List.of(3L, 1L));

        assertEquals(2, result);
        ArgumentCaptor<MdmMaterialGroup> captor = ArgumentCaptor.forClass(MdmMaterialGroup.class);
        verify(groupMapper, org.mockito.Mockito.times(2)).updateByIdSelective(captor.capture());
        List<MdmMaterialGroup> updates = captor.getAllValues();
        assertEquals(3L, updates.get(0).getId());
        assertEquals(0, updates.get(0).getSort());
        assertEquals(1L, updates.get(1).getId());
        assertEquals(1, updates.get(1).getSort());
        verify(groupCache).clearCache();
    }
}
