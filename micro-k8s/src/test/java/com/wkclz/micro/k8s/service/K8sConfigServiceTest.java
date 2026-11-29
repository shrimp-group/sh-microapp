package com.wkclz.micro.k8s.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.core.enums.ResultCode;
import com.wkclz.core.exception.UserException;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.k8s.bean.entity.K8sConfig;
import com.wkclz.micro.k8s.mapper.K8sConfigMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class K8sConfigServiceTest {

    private K8sConfigMapper mapper;
    private K8sConfigService service;

    @BeforeEach
    void setUp() {
        mapper = mock(K8sConfigMapper.class);
        service = new K8sConfigService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
    }

    @Test
    void getClusterPageShouldWrapPageHelperResult() {
        Page<K8sConfig> page = new Page<>(1, 10);
        page.setTotal(21L);
        K8sConfig record = new K8sConfig();
        record.setClusterName("c1");
        page.add(record);
        when(mapper.getClusterList(any(K8sConfig.class))).thenReturn(page);

        K8sConfig entity = new K8sConfig();
        PageData<K8sConfig> result = service.getClusterPage(entity);

        assertEquals(1L, result.getCurrent());
        assertEquals(10L, result.getSize());
        assertEquals(21L, result.getTotal());
        assertEquals(1, result.getRecords().size());
        assertEquals("c1", result.getRecords().get(0).getClusterName());
    }

    @Test
    void getClusterOptionsShouldDelegateToMapper() {
        when(mapper.getClusterOptions()).thenReturn(List.of("a", "b"));

        List<String> options = service.getClusterOptions();

        assertEquals(List.of("a", "b"), options);
    }

    @Test
    void createShouldInsertWhenNotDuplicate() {
        when(mapper.selectOneByEntity(any(K8sConfig.class))).thenReturn(null);
        when(mapper.insert(any(K8sConfig.class))).thenReturn(1);

        K8sConfig entity = new K8sConfig();
        entity.setClusterName("c1");
        K8sConfig result = service.create(entity);

        assertSame(entity, result);
        verify(mapper).insert(entity);
    }

    @Test
    void createShouldThrowWhenDuplicate() {
        K8sConfig existed = new K8sConfig();
        existed.setId(9L);
        when(mapper.selectOneByEntity(any(K8sConfig.class))).thenReturn(existed);

        K8sConfig entity = new K8sConfig();
        entity.setClusterName("c1");
        UserException ex = assertThrows(UserException.class, () -> service.create(entity));
        assertEquals(ResultCode.RECORD_DUPLICATE.getCode(), ex.getCode());
    }

    @Test
    void updateShouldThrowWhenRecordNotExist() {
        when(mapper.selectById(9L)).thenReturn(null);

        K8sConfig entity = new K8sConfig();
        entity.setId(9L);
        entity.setClusterName("c1");
        ValidationException ex = assertThrows(ValidationException.class, () -> service.update(entity));
        assertEquals(ResultCode.RECORD_NOT_EXIST.getCode(), ex.getCode());
    }

    @Test
    void updateShouldCopyIfNotNullAndSelectiveUpdate() {
        K8sConfig old = new K8sConfig();
        old.setId(1L);
        old.setClusterName("old-cluster");
        old.setKubeConfig("old-kube");
        when(mapper.selectOneByEntity(any(K8sConfig.class))).thenReturn(old);
        when(mapper.selectById(1L)).thenReturn(old);
        when(mapper.updateByIdSelective(any(K8sConfig.class))).thenReturn(1);

        K8sConfig entity = new K8sConfig();
        entity.setId(1L);
        entity.setClusterName("new-cluster");

        K8sConfig result = service.update(entity);

        assertEquals("new-cluster", result.getClusterName());
        assertEquals("old-kube", result.getKubeConfig());
        verify(mapper).updateByIdSelective(old);
    }

    @Test
    void saveShouldRouteToCreateWhenIdNull() {
        when(mapper.selectOneByEntity(any(K8sConfig.class))).thenReturn(null);
        when(mapper.insert(any(K8sConfig.class))).thenReturn(1);

        K8sConfig entity = new K8sConfig();
        entity.setClusterName("c1");

        assertSame(entity, service.save(entity));
        verify(mapper).insert(entity);
    }

    @Test
    void saveShouldRouteToUpdateWhenIdPresent() {
        K8sConfig old = new K8sConfig();
        old.setId(1L);
        when(mapper.selectOneByEntity(any(K8sConfig.class))).thenReturn(old);
        when(mapper.selectById(1L)).thenReturn(old);
        when(mapper.updateByIdSelective(any(K8sConfig.class))).thenReturn(1);

        K8sConfig entity = new K8sConfig();
        entity.setId(1L);
        entity.setClusterName("c1");

        K8sConfig result = service.save(entity);
        assertNotNull(result);
        verify(mapper).updateByIdSelective(old);
    }

    @Test
    void removeShouldThrowWhenRecordNotExist() {
        when(mapper.selectById(9L)).thenReturn(null);

        K8sConfig entity = new K8sConfig();
        entity.setId(9L);
        assertThrows(ValidationException.class, () -> service.remove(entity));
    }

    @Test
    void removeShouldDeleteByIdEntityWhenExist() {
        K8sConfig old = new K8sConfig();
        old.setId(1L);
        old.setClusterName("c1");
        when(mapper.selectById(1L)).thenReturn(old);
        when(mapper.deleteByIdEntity(any(K8sConfig.class))).thenReturn(1);

        K8sConfig entity = new K8sConfig();
        entity.setId(1L);

        K8sConfig result = service.remove(entity);

        assertSame(old, result);
        ArgumentCaptor<K8sConfig> captor = ArgumentCaptor.forClass(K8sConfig.class);
        verify(mapper).deleteByIdEntity(captor.capture());
        assertEquals(1L, captor.getValue().getId());
    }

    @Test
    void duplicateCheckShouldSkipWhenClusterNameBlank() {
        // clusterName 为空时跳过唯一性校验，直接插入
        when(mapper.insert(any(K8sConfig.class))).thenReturn(1);

        K8sConfig entity = new K8sConfig();
        K8sConfig result = service.create(entity);

        assertSame(entity, result);
        assertNull(result.getClusterName());
        verify(mapper).insert(entity);
    }

    @Test
    void duplicateCheckShouldPassWhenSameId() {
        K8sConfig existed = new K8sConfig();
        existed.setId(1L);
        when(mapper.selectOneByEntity(any(K8sConfig.class))).thenReturn(existed);
        when(mapper.updateByIdSelective(any(K8sConfig.class))).thenReturn(1);
        when(mapper.selectById(1L)).thenReturn(existed);

        K8sConfig entity = new K8sConfig();
        entity.setId(1L);
        entity.setClusterName("c1");

        K8sConfig result = service.update(entity);
        assertTrue(result != null);
        verify(mapper).updateByIdSelective(any(K8sConfig.class));
    }
}
