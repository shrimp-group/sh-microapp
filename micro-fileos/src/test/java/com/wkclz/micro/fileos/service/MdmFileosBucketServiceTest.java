package com.wkclz.micro.fileos.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.micro.fileos.bean.entity.MdmFileosBucket;
import com.wkclz.micro.fileos.helper.BucketCache;
import com.wkclz.micro.fileos.mapper.MdmFileosBucketMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Bucket 服务测试（分页/默认标识重置/选项列表）
 */
@ExtendWith(MockitoExtension.class)
class MdmFileosBucketServiceTest {

    @Mock
    private MdmFileosBucketMapper mapper;

    @Mock
    private BucketCache bucketCache;

    @InjectMocks
    private MdmFileosBucketService service;

    @BeforeEach
    void injectBaseMapper() throws Exception {
        // @InjectMocks 无法注入 BaseService 的受保护泛型字段，手动反射注入
        java.lang.reflect.Field field = com.wkclz.mybatis.service.BaseService.class.getDeclaredField("mapper");
        field.setAccessible(true);
        field.set(service, mapper);
    }

    @AfterEach
    void cleanIdentity() {
        IdentityContext.setTenantCode(null);
    }

    private Page<MdmFileosBucket> pageOf(MdmFileosBucket bucket) {
        Page<MdmFileosBucket> page = new Page<>(1, 10);
        page.add(bucket);
        page.setTotal(1);
        return page;
    }

    @Test
    void getBucketPageShouldReturnPageData() {
        MdmFileosBucket bucket = new MdmFileosBucket();
        bucket.setBucketName("b1");
        when(mapper.getBucketList(any(MdmFileosBucket.class))).thenReturn(pageOf(bucket));

        MdmFileosBucket query = new MdmFileosBucket();
        query.setCurrent(1L);
        query.setSize(10L);
        PageData<MdmFileosBucket> result = service.getBucketPage(query);

        assertEquals(1, result.getRecords().size());
        assertEquals("b1", result.getRecords().get(0).getBucketName());
    }

    @Test
    void clearCacheShouldDelegateToBucketCache() {
        service.clearCache();
        verify(bucketCache).clearCache();
    }

    @Test
    void setDefaultFlagShouldUseEntityTenantWhenPresent() {
        when(mapper.selectByEntity(any(MdmFileosBucket.class))).thenReturn(List.of(
            bucketWithId(1L, 3), bucketWithId(2L, 5)));

        MdmFileosBucket entity = new MdmFileosBucket();
        entity.setTenantCode("T001");
        service.setDefaultFlag(entity);

        verify(mapper, org.mockito.Mockito.times(2)).updateByIdSelective(any(MdmFileosBucket.class));
    }

    @Test
    void setDefaultFlagShouldFallbackToIdentityTenant() {
        when(mapper.selectByEntity(any(MdmFileosBucket.class))).thenReturn(List.of());
        IdentityContext.setTenantCode("T001");

        MdmFileosBucket entity = new MdmFileosBucket();
        service.setDefaultFlag(entity);

        verify(mapper).selectByEntity(any(MdmFileosBucket.class));
        verify(mapper, org.mockito.Mockito.never()).updateByIdSelective(any(MdmFileosBucket.class));
    }

    @Test
    void getBucketOptionsShouldDelegateToMapper() {
        MdmFileosBucket option = new MdmFileosBucket();
        option.setBucketName("b1");
        when(mapper.getBucketOptions(any(MdmFileosBucket.class))).thenReturn(List.of(option));

        List<MdmFileosBucket> options = service.getBucketOptions(new MdmFileosBucket());

        assertEquals(1, options.size());
        assertEquals("b1", options.get(0).getBucketName());
    }

    private MdmFileosBucket bucketWithId(Long id, Integer version) {
        MdmFileosBucket bucket = new MdmFileosBucket();
        bucket.setId(id);
        bucket.setVersion(version);
        return bucket;
    }

}
