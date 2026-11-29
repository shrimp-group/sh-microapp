package com.wkclz.micro.material.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.core.identity.UserIdentity;
import com.wkclz.micro.fileos.api.FileosDeleteApi;
import com.wkclz.micro.material.bean.entity.MdmMaterial;
import com.wkclz.micro.material.bean.entity.MdmMaterialVersion;
import com.wkclz.micro.material.bean.req.MaterialBatchCreateReq;
import com.wkclz.micro.material.mapper.MdmMaterialMapper;
import com.wkclz.micro.material.mapper.MdmMaterialRefMapper;
import com.wkclz.micro.material.mapper.MdmMaterialVersionMapper;
import com.wkclz.micro.material.support.MapperInjector;
import com.wkclz.redis.helper.RedisIdGenerator;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 素材服务单元测试（mock Mapper/外部模块 API，不依赖 Spring 上下文）
 * 覆盖：分页/详情/创建/批量创建/链接引入/修改/删除/恢复/移动/替换文件/可见性/链接检测的
 * 全部分支（权限校验、异常路径、文件关联删除、版本号计算）
 * <p>链接有效性检测使用本机回环 HttpServer 与已关闭端口，不发起外部网络调用
 */
@ExtendWith(MockitoExtension.class)
class MdmMaterialServiceTest {

    private static HttpServer httpServer;
    private static int closedPort;

    @Mock
    private MdmMaterialMapper materialMapper;
    @Mock
    private MdmMaterialRefMapper refMapper;
    @Mock
    private MdmMaterialVersionMapper versionMapper;
    @Mock
    private FileosDeleteApi fileosDeleteApi;
    @Mock
    private RedisIdGenerator redisIdGenerator;

    private MdmMaterialService materialService;

    /**
     * 启动本机回环 HTTP 服务：/valid 返回 200，/missing 返回 404；
     * 另取一个已关闭的空闲端口用于模拟连接拒绝
     */
    @BeforeAll
    static void startLoopbackServer() throws Exception {
        httpServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        httpServer.createContext("/valid", exchange -> exchange.sendResponseHeaders(200, -1));
        httpServer.createContext("/missing", exchange -> exchange.sendResponseHeaders(404, -1));
        httpServer.start();

        try (ServerSocket socket = new ServerSocket(0)) {
            closedPort = socket.getLocalPort();
        }
    }

    @AfterAll
    static void stopLoopbackServer() {
        if (httpServer != null) {
            httpServer.stop(0);
        }
    }

    @BeforeEach
    void setUp() {
        materialService = new MdmMaterialService();
        MapperInjector.inject(materialService, materialMapper);
        ReflectionTestUtils.setField(materialService, "refMapper", refMapper);
        ReflectionTestUtils.setField(materialService, "versionMapper", versionMapper);
        ReflectionTestUtils.setField(materialService, "fileosDeleteApi", fileosDeleteApi);
        ReflectionTestUtils.setField(materialService, "redisIdGenerator", redisIdGenerator);

        UserIdentity identity = new UserIdentity();
        identity.setUserCode("U001");
        IdentityContext.set(identity, "token");
        IdentityContext.setTenantCode("T001");
    }

    @AfterEach
    void tearDown() {
        IdentityContext.clear();
    }

    private MdmMaterial material(Long id, String owner, String visibility, String sourceType, String fileId) {
        MdmMaterial material = new MdmMaterial();
        material.setId(id);
        material.setMaterialCode("M" + id);
        material.setUserCode(owner);
        material.setVisibility(visibility);
        material.setSourceType(sourceType);
        material.setFileId(fileId);
        material.setVersion(1);
        return material;
    }

    private Page<MdmMaterial> pageOf(MdmMaterial record) {
        Page<MdmMaterial> page = new Page<>(1, 10);
        page.addAll(List.of(record));
        page.setTotal(1);
        return page;
    }

    @Test
    void getPageShouldFillLoginIdentity() {
        when(materialMapper.getMaterialList4Page(any(MdmMaterial.class)))
                .thenReturn(pageOf(material(1L, "U001", "PUBLIC", "UPLOAD", null)));

        PageData<MdmMaterial> data = materialService.getPage(new MdmMaterial());

        assertEquals(1, data.getRecords().size());
        assertEquals("M1", data.getRecords().get(0).getMaterialCode());
        ArgumentCaptor<MdmMaterial> captor = ArgumentCaptor.forClass(MdmMaterial.class);
        verify(materialMapper).getMaterialList4Page(captor.capture());
        assertEquals("T001", captor.getValue().getTenantCode());
        assertEquals("U001", captor.getValue().getUserCode());
    }

    @Test
    void getInfoShouldRejectAbsentMaterial() {
        when(materialMapper.selectById(9L)).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class, () -> materialService.getInfo(9L));
        assertEquals("素材不存在或无权操作", ex.getMessage());
    }

    @Test
    void getInfoShouldReturnPublicMaterial() {
        when(materialMapper.selectById(1L)).thenReturn(material(1L, "U001", "PUBLIC", "UPLOAD", null));

        MdmMaterial result = materialService.getInfo(1L);

        assertEquals("M1", result.getMaterialCode());
    }

    @Test
    void getInfoShouldReturnPrivateMaterialToOwner() {
        when(materialMapper.selectById(1L)).thenReturn(material(1L, "U001", "PRIVATE", "UPLOAD", null));

        MdmMaterial result = materialService.getInfo(1L);

        assertEquals("U001", result.getUserCode());
    }

    @Test
    void getInfoShouldRejectPrivateMaterialOfOthers() {
        when(materialMapper.selectById(1L)).thenReturn(material(1L, "U002", "PRIVATE", "UPLOAD", null));

        ValidationException ex = assertThrows(ValidationException.class, () -> materialService.getInfo(1L));
        assertEquals("素材不存在或无权操作", ex.getMessage());
    }

    @Test
    void createShouldAttachFileWhenFileIdPresent() {
        when(redisIdGenerator.generateIdWithPrefix("m_")).thenReturn("m_001");
        when(materialMapper.insert(any(MdmMaterial.class))).thenReturn(1);

        MdmMaterial result = materialService.create("F1", "a.png", 100L, "素材", "IMAGE", "G1", "PUBLIC", "描述");

        assertEquals("m_001", result.getMaterialCode());
        assertEquals("UPLOAD", result.getSourceType());
        assertEquals("F1", result.getFileId());
        assertEquals("a.png", result.getFileName());
        assertEquals(100L, result.getFileSize());
        assertEquals("T001", result.getTenantCode());
        assertEquals("U001", result.getUserCode());
        verify(materialMapper).insert(result);
    }

    @Test
    void createShouldSkipFileFieldsWhenFileIdBlank() {
        when(redisIdGenerator.generateIdWithPrefix("m_")).thenReturn("m_002");
        when(materialMapper.insert(any(MdmMaterial.class))).thenReturn(1);

        MdmMaterial result = materialService.create(" ", "a.png", 100L, "素材", "IMAGE", null, null, null);

        assertNull(result.getFileId());
        assertNull(result.getFileName());
        assertNull(result.getFileSize());
    }

    @Test
    void batchCreateShouldRejectEmptyItems() {
        MaterialBatchCreateReq req = new MaterialBatchCreateReq();
        req.setItems(List.of());

        ValidationException ex = assertThrows(ValidationException.class, () -> materialService.batchCreate(req));
        assertEquals("素材列表不能为空", ex.getMessage());
    }

    @Test
    void batchCreateShouldCollectFailedItemAsPlaceholder() {
        MaterialBatchCreateReq req = new MaterialBatchCreateReq();
        MaterialBatchCreateReq.MaterialCreateItem okItem = new MaterialBatchCreateReq.MaterialCreateItem();
        okItem.setFileId("F1");
        okItem.setFileName("ok.png");
        MaterialBatchCreateReq.MaterialCreateItem badItem = new MaterialBatchCreateReq.MaterialCreateItem();
        badItem.setFileId("F2");
        badItem.setFileName("bad.png");
        req.setItems(List.of(okItem, badItem));
        req.setMaterialType("IMAGE");

        when(redisIdGenerator.generateIdWithPrefix("m_")).thenReturn("m_001");
        when(materialMapper.insert(any(MdmMaterial.class))).thenReturn(1).thenThrow(new RuntimeException("db down"));

        List<MdmMaterial> results = materialService.batchCreate(req);

        assertEquals(2, results.size());
        assertEquals("ok.png", results.get(0).getFileName());
        assertNotNull(results.get(1));
        assertEquals("bad.png", results.get(1).getFileName());
        assertNull(results.get(1).getMaterialCode());
    }

    @Test
    void linkCreateShouldSaveLinkStatus() {
        when(redisIdGenerator.generateIdWithPrefix("m_")).thenReturn("m_003");
        when(materialMapper.insert(any(MdmMaterial.class))).thenReturn(1);

        MdmMaterial result = materialService.linkCreate("链接素材", "OTHER", "http://127.0.0.1:" + httpServer.getAddress().getPort() + "/valid", "G1", "PUBLIC", null);

        assertEquals("LINK", result.getSourceType());
        assertEquals("VALID", result.getLinkStatus());
    }

    @Test
    void updateShouldRejectAbsentMaterial() {
        MdmMaterial entity = new MdmMaterial();
        entity.setId(9L);
        when(materialMapper.selectById(9L)).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class, () -> materialService.update(entity));
        assertEquals("素材不存在或无权操作", ex.getMessage());
    }

    @Test
    void updateShouldRejectNonOwner() {
        MdmMaterial entity = new MdmMaterial();
        entity.setId(1L);
        when(materialMapper.selectById(1L)).thenReturn(material(1L, "U002", "PUBLIC", "UPLOAD", null));

        ValidationException ex = assertThrows(ValidationException.class, () -> materialService.update(entity));
        assertEquals("无权操作该素材", ex.getMessage());
    }

    @Test
    void updateShouldFillTenantAndReturnResult() {
        MdmMaterial entity = new MdmMaterial();
        entity.setId(1L);
        entity.setMaterialName("新名称");
        when(materialMapper.selectById(1L)).thenReturn(material(1L, "U001", "PUBLIC", "UPLOAD", null));
        when(materialMapper.updateByIdSelective(entity)).thenReturn(1);

        Integer result = materialService.update(entity);

        assertEquals(1, result);
        assertEquals("T001", entity.getTenantCode());
    }

    @Test
    void removeShouldRejectAbsentMaterials() {
        when(materialMapper.selectByIds(List.of(9L))).thenReturn(List.of());

        ValidationException ex = assertThrows(ValidationException.class, () -> materialService.remove(List.of(9L)));
        assertEquals("素材不存在或无权操作", ex.getMessage());
    }

    @Test
    void removeShouldRejectNonOwner() {
        when(materialMapper.selectByIds(List.of(1L)))
                .thenReturn(List.of(material(1L, "U002", "PUBLIC", "UPLOAD", "F1")));

        ValidationException ex = assertThrows(ValidationException.class, () -> materialService.remove(List.of(1L)));
        assertEquals("无权操作该素材", ex.getMessage());
    }

    @Test
    void removeShouldDeleteRelatedFileForUpload() {
        when(materialMapper.selectByIds(List.of(1L)))
                .thenReturn(List.of(material(1L, "U001", "PUBLIC", "UPLOAD", "F1")));
        when(materialMapper.deleteByIdsEntity(any(MdmMaterial.class))).thenReturn(1);

        Integer result = materialService.remove(List.of(1L));

        assertEquals(1, result);
        verify(fileosDeleteApi).delete("F1");
    }

    @Test
    void removeShouldContinueWhenFileDeleteFails() {
        when(materialMapper.selectByIds(List.of(1L)))
                .thenReturn(List.of(material(1L, "U001", "PUBLIC", "UPLOAD", "F1")));
        when(materialMapper.deleteByIdsEntity(any(MdmMaterial.class))).thenReturn(1);
        when(fileosDeleteApi.delete("F1")).thenThrow(new RuntimeException("oss down"));

        Integer result = materialService.remove(List.of(1L));

        assertEquals(1, result);
        verify(fileosDeleteApi).delete("F1");
    }

    @Test
    void removeShouldSkipFileDeleteForLinkSource() {
        when(materialMapper.selectByIds(List.of(1L)))
                .thenReturn(List.of(material(1L, "U001", "PUBLIC", "LINK", null)));
        when(materialMapper.deleteByIdsEntity(any(MdmMaterial.class))).thenReturn(1);

        materialService.remove(List.of(1L));

        verify(fileosDeleteApi, never()).delete(anyString());
    }

    @Test
    void restoreShouldUpdateEachMaterialWithVersion() {
        MdmMaterial first = material(1L, "U001", "PUBLIC", "UPLOAD", null);
        MdmMaterial second = material(2L, "U001", "PUBLIC", "UPLOAD", null);
        when(materialMapper.selectByIds(List.of(1L, 2L))).thenReturn(List.of(first, second));
        when(materialMapper.updateByIdSelective(any(MdmMaterial.class))).thenReturn(1);

        Integer result = materialService.restore(List.of(1L, 2L));

        assertEquals(2, result);
        ArgumentCaptor<MdmMaterial> captor = ArgumentCaptor.forClass(MdmMaterial.class);
        verify(materialMapper, times(2)).updateByIdSelective(captor.capture());
        List<MdmMaterial> updates = captor.getAllValues();
        assertEquals(1L, updates.get(0).getId());
        assertEquals(1, updates.get(0).getVersion());
        assertEquals(2L, updates.get(1).getId());
    }

    @Test
    void moveShouldBatchUpdateGroupCode() {
        when(materialMapper.updateBatch(any(MdmMaterial.class))).thenReturn(2);

        Integer result = materialService.move(List.of(1L, 2L), "G2");

        assertEquals(2, result);
        ArgumentCaptor<MdmMaterial> captor = ArgumentCaptor.forClass(MdmMaterial.class);
        verify(materialMapper).updateBatch(captor.capture());
        assertEquals(List.of(1L, 2L), captor.getValue().getIds());
        assertEquals("G2", captor.getValue().getGroupCode());
    }

    @Test
    void replaceFileShouldRejectAbsentMaterial() {
        when(materialMapper.selectById(9L)).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class,
                () -> materialService.replaceFile(9L, 1, "F2", "b.png", 10L));
        assertEquals("素材不存在或无权操作", ex.getMessage());
    }

    @Test
    void replaceFileShouldRejectNonOwner() {
        when(materialMapper.selectById(1L)).thenReturn(material(1L, "U002", "PUBLIC", "UPLOAD", "F1"));

        ValidationException ex = assertThrows(ValidationException.class,
                () -> materialService.replaceFile(1L, 1, "F2", "b.png", 10L));
        assertEquals("无权操作该素材", ex.getMessage());
    }

    @Test
    void replaceFileShouldSnapshotVersionAndCleanup() {
        MdmMaterial existing = material(1L, "U001", "PUBLIC", "UPLOAD", "F1");
        MdmMaterial after = material(1L, "U001", "PUBLIC", "UPLOAD", "F2");
        after.setFileName("b.png");
        when(materialMapper.selectById(1L)).thenReturn(existing, after);
        when(versionMapper.getByMaterialCode("M1", "T001")).thenReturn(List.of());
        when(versionMapper.insert(any(MdmMaterialVersion.class))).thenReturn(1);
        when(materialMapper.updateByIdSelective(any(MdmMaterial.class))).thenReturn(1);

        MdmMaterial result = materialService.replaceFile(1L, 1, "F2", "b.png", 20L);

        assertSame(after, result);
        ArgumentCaptor<MdmMaterialVersion> versionCaptor = ArgumentCaptor.forClass(MdmMaterialVersion.class);
        verify(versionMapper).insert(versionCaptor.capture());
        assertEquals("M1", versionCaptor.getValue().getMaterialCode());
        assertEquals(1, versionCaptor.getValue().getVersionNo());
        assertEquals("F1", versionCaptor.getValue().getFileId());
        assertEquals("T001", versionCaptor.getValue().getTenantCode());
        verify(fileosDeleteApi).delete("F1");
        verify(versionMapper).deleteOldestVersions("M1", "T001", 10);
    }

    @Test
    void replaceFileShouldComputeNextVersionNoFromExisting() {
        MdmMaterial existing = material(1L, "U001", "PUBLIC", "UPLOAD", "F1");
        MdmMaterialVersion v1 = new MdmMaterialVersion();
        v1.setVersionNo(3);
        when(materialMapper.selectById(1L)).thenReturn(existing, existing);
        when(versionMapper.getByMaterialCode("M1", "T001")).thenReturn(List.of(v1));
        when(materialMapper.updateByIdSelective(any(MdmMaterial.class))).thenReturn(1);

        materialService.replaceFile(1L, 1, "F2", "b.png", 20L);

        ArgumentCaptor<MdmMaterialVersion> versionCaptor = ArgumentCaptor.forClass(MdmMaterialVersion.class);
        verify(versionMapper).insert(versionCaptor.capture());
        assertEquals(4, versionCaptor.getValue().getVersionNo());
    }

    @Test
    void replaceFileShouldContinueWhenOldFileDeleteFails() {
        MdmMaterial existing = material(1L, "U001", "PUBLIC", "UPLOAD", "F1");
        when(materialMapper.selectById(1L)).thenReturn(existing, existing);
        when(versionMapper.getByMaterialCode("M1", "T001")).thenReturn(List.of());
        when(fileosDeleteApi.delete("F1")).thenThrow(new RuntimeException("oss down"));
        when(materialMapper.updateByIdSelective(any(MdmMaterial.class))).thenReturn(1);

        MdmMaterial result = materialService.replaceFile(1L, 1, "F2", "b.png", 20L);

        assertNotNull(result);
        verify(fileosDeleteApi).delete("F1");
    }

    @Test
    void replaceFileShouldSkipDeleteWhenOldFileIdBlank() {
        MdmMaterial existing = material(1L, "U001", "PUBLIC", "UPLOAD", " ");
        when(materialMapper.selectById(1L)).thenReturn(existing, existing);
        when(versionMapper.getByMaterialCode("M1", "T001")).thenReturn(List.of());
        when(materialMapper.updateByIdSelective(any(MdmMaterial.class))).thenReturn(1);

        materialService.replaceFile(1L, 1, "F2", "b.png", 20L);

        verify(fileosDeleteApi, never()).delete(anyString());
    }

    @Test
    void updateVisibilityShouldBatchUpdate() {
        when(materialMapper.updateBatch(any(MdmMaterial.class))).thenReturn(2);

        Integer result = materialService.updateVisibility(List.of(1L, 2L), "PRIVATE");

        assertEquals(2, result);
        ArgumentCaptor<MdmMaterial> captor = ArgumentCaptor.forClass(MdmMaterial.class);
        verify(materialMapper).updateBatch(captor.capture());
        assertEquals("PRIVATE", captor.getValue().getVisibility());
        assertEquals(List.of(1L, 2L), captor.getValue().getIds());
    }

    @Test
    void checkLinkShouldReturnValidFor2xx() {
        assertEquals("VALID", materialService.checkLink("http://127.0.0.1:" + httpServer.getAddress().getPort() + "/valid"));
    }

    @Test
    void checkLinkShouldReturnInvalidFor4xx() {
        assertEquals("INVALID", materialService.checkLink("http://127.0.0.1:" + httpServer.getAddress().getPort() + "/missing"));
    }

    @Test
    void checkLinkShouldReturnUnknownWhenConnectFails() {
        // 已关闭的空闲端口，连接立即被拒绝
        assertEquals("UNKNOWN", materialService.checkLink("http://127.0.0.1:" + closedPort + "/down"));
    }

    @Test
    void linkCreateShouldFallbackStatusWhenUnknown() {
        when(redisIdGenerator.generateIdWithPrefix("m_")).thenReturn("m_004");
        when(materialMapper.insert(any(MdmMaterial.class))).thenReturn(1);

        MdmMaterial result = materialService.linkCreate("链接素材", "OTHER", "http://127.0.0.1:" + closedPort + "/down", null, null, null);

        assertEquals("UNKNOWN", result.getLinkStatus());
    }

    @Test
    void getHotPageShouldDelegateHotList() {
        when(materialMapper.getHotMaterialList(any(MdmMaterial.class)))
                .thenReturn(pageOf(material(1L, "U001", "PUBLIC", "UPLOAD", null)));

        PageData<MdmMaterial> data = materialService.getHotPage(new MdmMaterial());

        assertEquals(1, data.getRecords().size());
        ArgumentCaptor<MdmMaterial> captor = ArgumentCaptor.forClass(MdmMaterial.class);
        verify(materialMapper).getHotMaterialList(captor.capture());
        assertEquals("T001", captor.getValue().getTenantCode());
    }

    @Test
    void getPickerPageShouldFillLoginIdentity() {
        when(materialMapper.getPickerMaterialList(any(MdmMaterial.class)))
                .thenReturn(pageOf(material(1L, "U001", "PUBLIC", "UPLOAD", null)));

        PageData<MdmMaterial> data = materialService.getPickerPage(new MdmMaterial());

        assertEquals(1, data.getRecords().size());
        ArgumentCaptor<MdmMaterial> captor = ArgumentCaptor.forClass(MdmMaterial.class);
        verify(materialMapper).getPickerMaterialList(captor.capture());
        assertEquals("T001", captor.getValue().getTenantCode());
        assertEquals("U001", captor.getValue().getUserCode());
    }
}
