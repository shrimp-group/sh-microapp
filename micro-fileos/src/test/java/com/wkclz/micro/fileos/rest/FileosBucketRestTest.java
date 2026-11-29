package com.wkclz.micro.fileos.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.fileos.bean.entity.MdmFileosBucket;
import com.wkclz.micro.fileos.bean.req.BucketCreateReq;
import com.wkclz.micro.fileos.bean.req.BucketInfoReq;
import com.wkclz.micro.fileos.bean.req.BucketOptionsReq;
import com.wkclz.micro.fileos.bean.req.BucketPageReq;
import com.wkclz.micro.fileos.bean.req.BucketRemoveReq;
import com.wkclz.micro.fileos.bean.req.BucketUpdateReq;
import com.wkclz.micro.fileos.bean.resp.BucketResp;
import com.wkclz.micro.fileos.service.MdmFileosBucketService;
import com.wkclz.tool.utils.BeanUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Bucket 管理 REST 测试（脱敏/默认标识处理）
 */
@ExtendWith(MockitoExtension.class)
class FileosBucketRestTest {

    @Mock
    private MdmFileosBucketService mdmFileosBucketService;

    @InjectMocks
    private FileosBucketRest rest;

    private MdmFileosBucket bucket(Long id, String secretKey, Integer defaultFlag) {
        MdmFileosBucket bucket = new MdmFileosBucket();
        bucket.setId(id);
        bucket.setBucketName("bkt");
        bucket.setSecretKey(secretKey);
        bucket.setDefaultFlag(defaultFlag);
        return bucket;
    }

    @Test
    void pageShouldMaskSecretKey() {
        PageData<MdmFileosBucket> page = PageData.of(List.of(bucket(1L, "secret", 0)), 1L, 1L, 10L);
        when(mdmFileosBucketService.getBucketPage(any(MdmFileosBucket.class))).thenReturn(page);

        R<PageData<BucketResp>> result = rest.page(new BucketPageReq());

        assertEquals("******", result.getData().getRecords().get(0).getSecretKey());
    }

    @Test
    void infoShouldReturnNullWhenMissing() {
        when(mdmFileosBucketService.selectById(1L)).thenReturn(null);
        BucketInfoReq req = new BucketInfoReq();
        req.setId(1L);

        assertEquals(null, rest.info(req).getData());
    }

    @Test
    void infoShouldMaskSecretKey() {
        when(mdmFileosBucketService.selectById(1L)).thenReturn(bucket(1L, "secret", 0));
        BucketInfoReq req = new BucketInfoReq();
        req.setId(1L);

        assertEquals("******", rest.info(req).getData().getSecretKey());
    }

    @Test
    void createShouldResetDefaultFlagWhenFlagOne() {
        BucketCreateReq req = new BucketCreateReq();
        req.setBucketName("bkt");
        req.setDefaultFlag(1);
        req.setSecretKey("secret");

        R<BucketResp> result = rest.create(req);

        verify(mdmFileosBucketService).setDefaultFlag(any(MdmFileosBucket.class));
        verify(mdmFileosBucketService).insert(any(MdmFileosBucket.class));
        assertEquals("bkt", result.getData().getBucketName());
    }

    @Test
    void createShouldSkipResetWhenFlagNotOne() {
        BucketCreateReq req = new BucketCreateReq();
        req.setBucketName("bkt");
        req.setDefaultFlag(0);
        rest.create(req);
        verify(mdmFileosBucketService, never()).setDefaultFlag(any(MdmFileosBucket.class));
        verify(mdmFileosBucketService).insert(any(MdmFileosBucket.class));
    }

    @Test
    void updateShouldClearMaskedSecretKey() {
        BucketUpdateReq req = new BucketUpdateReq();
        req.setSecretKey("******");
        req.setDefaultFlag(1);

        rest.update(req);

        verify(mdmFileosBucketService).updateByIdSelective(any(MdmFileosBucket.class));
        verify(mdmFileosBucketService).clearCache();
        verify(mdmFileosBucketService).setDefaultFlag(any(MdmFileosBucket.class));
    }

    @Test
    void updateShouldClearBlankSecretKey() {
        BucketUpdateReq req = new BucketUpdateReq();
        req.setSecretKey(" ");
        req.setDefaultFlag(0);

        rest.update(req);

        verify(mdmFileosBucketService).updateByIdSelective(any(MdmFileosBucket.class));
        verify(mdmFileosBucketService).clearCache();
        verify(mdmFileosBucketService, never()).setDefaultFlag(any(MdmFileosBucket.class));
    }

    @Test
    void removeShouldRejectMissingOrDefaultBucket() {
        when(mdmFileosBucketService.selectById(1L)).thenReturn(null);
        BucketRemoveReq missing = new BucketRemoveReq();
        missing.setId(1L);
        assertEquals("记录不存在", rest.remove(missing).getMsg());

        when(mdmFileosBucketService.selectById(2L)).thenReturn(bucket(2L, "secret", 1));
        BucketRemoveReq defaultBucket = new BucketRemoveReq();
        defaultBucket.setId(2L);
        assertEquals("默认Bucket不能删除", rest.remove(defaultBucket).getMsg());

        verify(mdmFileosBucketService, never()).deleteById(any(Long.class));
    }

    @Test
    void removeShouldDeleteNormalBucket() {
        when(mdmFileosBucketService.selectById(3L)).thenReturn(bucket(3L, "secret", 0));
        BucketRemoveReq req = new BucketRemoveReq();
        req.setId(3L);

        rest.remove(req);

        verify(mdmFileosBucketService).deleteById(3L);
        verify(mdmFileosBucketService).clearCache();
    }

    @Test
    void optionsShouldReturnList() {
        when(mdmFileosBucketService.getBucketOptions(any(MdmFileosBucket.class)))
            .thenReturn(List.of(bucket(1L, "secret", 0)));

        R<List<BucketResp>> result = rest.options(new BucketOptionsReq());

        assertEquals(1, result.getData().size());
    }

    @Test
    void beanUtilCopySmoke() {
        // BeanUtil.cp Req→Entity 冒烟验证
        BucketCreateReq req = new BucketCreateReq();
        req.setBucketName("bkt");
        MdmFileosBucket entity = BeanUtil.cp(req, MdmFileosBucket.class);
        assertEquals("bkt", entity.getBucketName());
    }

}
