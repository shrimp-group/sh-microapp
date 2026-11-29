package com.wkclz.micro.dict.bean;

import com.wkclz.micro.dict.bean.dto.MdmDictDto;
import com.wkclz.micro.dict.bean.dto.MdmDictItemDto;
import com.wkclz.micro.dict.bean.entity.MdmDict;
import com.wkclz.micro.dict.bean.entity.MdmDictItem;
import com.wkclz.micro.dict.bean.req.CommonDictListReq;
import com.wkclz.micro.dict.bean.req.CommonDictsListReq;
import com.wkclz.micro.dict.bean.req.DictCopyReq;
import com.wkclz.micro.dict.bean.req.DictCreateReq;
import com.wkclz.micro.dict.bean.req.DictInfoReq;
import com.wkclz.micro.dict.bean.req.DictItemListReq;
import com.wkclz.micro.dict.bean.req.DictItemSaveReq;
import com.wkclz.micro.dict.bean.req.DictPageReq;
import com.wkclz.micro.dict.bean.req.DictPasteReq;
import com.wkclz.micro.dict.bean.req.DictUpdateReq;
import com.wkclz.micro.dict.bean.resp.DictCopyResp;
import com.wkclz.micro.dict.bean.resp.DictItemResp;
import com.wkclz.micro.dict.bean.resp.DictOptionsResp;
import com.wkclz.micro.dict.bean.resp.DictPageResp;
import com.wkclz.micro.dict.bean.resp.DictResp;
import com.wkclz.micro.testsupport.CopyCoverageTestSupport;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * bean 包全量覆盖测试：
 * Req/Resp/Dto 通过 CopyCoverageTestSupport.coverAll 安全遍历（无匹配手写拷贝方法时为空遍历）；
 * MdmDict/MdmDictItem 的手写 copy/copyIfNotNull 由工具逐字段断言，null 分支在此专项补充；
 * MdmDictDto.copy(MdmDict) / MdmDictItemDto.copy(MdmDictItem) 为单参 Entity 转 Dto 拷贝，
 * 工具按参数类型不匹配自动跳过，在此直接覆盖。
 */
class BeanCopyCoverageTest {

    /**
     * bean 包下全部类（entity/dto/req/resp，含内部类）
     */
    private static List<Class<?>> allBeanClasses() {
        return List.of(
                // entity
                MdmDict.class,
                MdmDictItem.class,
                // dto
                MdmDictDto.class,
                MdmDictItemDto.class,
                // req
                CommonDictListReq.class,
                CommonDictsListReq.class,
                DictCopyReq.class,
                DictCreateReq.class,
                DictInfoReq.class,
                DictItemListReq.class,
                DictItemSaveReq.class,
                DictItemSaveReq.DictItemSaveItem.class,
                DictPageReq.class,
                DictPasteReq.class,
                DictPasteReq.DictPasteItem.class,
                DictPasteReq.DictPasteDictItem.class,
                DictUpdateReq.class,
                // resp
                DictCopyResp.class,
                DictItemResp.class,
                DictOptionsResp.class,
                DictPageResp.class,
                DictResp.class
        );
    }

    @Test
    void shouldEnumerateAllBeanClasses() {
        CopyCoverageTestSupport.coverAll(allBeanClasses());
    }

    @Test
    void dictCopyShouldCoverNullBranches() {
        // source 为 null：target 为 null 时方法内自动创建并直接返回
        assertNotNull(MdmDict.copy(null, null));
        assertNotNull(MdmDict.copyIfNotNull(null, null));

        // target 为 null、source 有值：返回新建对象并完成全量拷贝
        MdmDict source = filledDict();
        MdmDict copied = MdmDict.copy(source, null);
        assertEquals(source.getId(), copied.getId());
        assertEquals(source.getDictCtg(), copied.getDictCtg());
        assertEquals(source.getDictType(), copied.getDictType());
        assertEquals(source.getDescription(), copied.getDescription());
        assertEquals(source.getSort(), copied.getSort());
        assertEquals(source.getCreateBy(), copied.getCreateBy());
        assertEquals(source.getVersion(), copied.getVersion());
    }

    @Test
    void dictItemCopyShouldCoverNullBranches() {
        assertNotNull(MdmDictItem.copy(null, null));
        assertNotNull(MdmDictItem.copyIfNotNull(null, null));

        MdmDictItem source = filledDictItem();
        MdmDictItem copied = MdmDictItem.copy(source, null);
        assertEquals(source.getId(), copied.getId());
        assertEquals(source.getDictType(), copied.getDictType());
        assertEquals(source.getDictValue(), copied.getDictValue());
        assertEquals(source.getDictLabel(), copied.getDictLabel());
        assertEquals(source.getElType(), copied.getElType());
        assertEquals(source.getEnableFlag(), copied.getEnableFlag());
    }

    @Test
    void dictDtoCopyShouldConvertEntity() {
        MdmDict source = filledDict();
        MdmDictDto dto = MdmDictDto.copy(source);
        assertEquals(source.getId(), dto.getId());
        assertEquals(source.getDictType(), dto.getDictType());
        assertNull(dto.getDictTypes());
        assertNull(dto.getItems());

        // 全字段拷贝后 setters 正常工作（Lombok 生成的字段容器）
        dto.setDictTypes(List.of("COLOR"));
        dto.setItems(List.of(filledDictItem()));
        assertSame("COLOR", dto.getDictTypes().get(0));
        assertEquals(1, dto.getItems().size());
    }

    @Test
    void dictItemDtoCopyShouldConvertEntity() {
        MdmDictItem source = filledDictItem();
        MdmDictItemDto dto = MdmDictItemDto.copy(source);
        assertEquals(source.getDictType(), dto.getDictType());
        assertEquals(source.getDictValue(), dto.getDictValue());
        assertNull(dto.getDictTypes());
        assertNull(dto.getTypeDescription());

        dto.setDictTypes(List.of("COLOR"));
        dto.setTypeDescription("颜色");
        assertEquals("颜色", dto.getTypeDescription());
    }

    /**
     * 全字段测试数据
     */
    private MdmDict filledDict() {
        MdmDict dict = new MdmDict();
        dict.setId(1L);
        dict.setDictCtg("sys");
        dict.setDictType("COLOR");
        dict.setDescription("颜色字典");
        dict.setSort(1);
        dict.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        dict.setCreateBy("admin");
        dict.setUpdateTime(LocalDateTime.of(2026, 1, 2, 0, 0));
        dict.setUpdateBy("ops");
        dict.setRemark("remark");
        dict.setVersion(3);
        return dict;
    }

    /**
     * 全字段测试数据
     */
    private MdmDictItem filledDictItem() {
        MdmDictItem item = new MdmDictItem();
        item.setId(2L);
        item.setDictType("COLOR");
        item.setDictValue("RED");
        item.setDictLabel("红色");
        item.setElType("tag");
        item.setDescription("红色项");
        item.setEnableFlag(1);
        item.setSort(2);
        item.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        item.setCreateBy("admin");
        item.setUpdateTime(LocalDateTime.of(2026, 1, 2, 0, 0));
        item.setUpdateBy("ops");
        item.setRemark("remark");
        item.setVersion(3);
        return item;
    }

}
