package com.wkclz.micro.fun.service;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.fun.bean.dto.FunCategoryDto;
import com.wkclz.micro.fun.bean.entity.FunCategory;
import com.wkclz.micro.fun.bean.entity.FunFunction;
import com.wkclz.micro.fun.mapper.FunCategoryMapper;
import com.wkclz.micro.fun.mapper.FunFunctionMapper;
import com.wkclz.redis.helper.RedisIdGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 函数分类服务单元测试（纯 Mockito，不依赖 Spring 上下文）
 * BaseService 泛型 mapper 字段无法 @InjectMocks，统一 ReflectionTestUtils 手动注入
 */
class FunCategoryServiceTest {

    private FunCategoryMapper mapper;
    private FunFunctionMapper funFunctionMapper;
    private RedisIdGenerator redisIdGenerator;
    private FunCategoryService service;

    @BeforeEach
    void setUp() {
        mapper = mock(FunCategoryMapper.class);
        funFunctionMapper = mock(FunFunctionMapper.class);
        redisIdGenerator = mock(RedisIdGenerator.class);
        service = new FunCategoryService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        ReflectionTestUtils.setField(service, "funFunctionMapper", funFunctionMapper);
        ReflectionTestUtils.setField(service, "redisIdGenerator", redisIdGenerator);
    }

    private FunCategory category(Long id, String code, String pcode, String name) {
        FunCategory entity = new FunCategory();
        entity.setId(id);
        entity.setCategoryCode(code);
        entity.setPcode(pcode);
        entity.setCategoryName(name);
        return entity;
    }

    @Test
    void getFunCategoryListShouldDelegateToMapper() {
        List<FunCategory> list = List.of(category(1L, "C1", "0", "分类1"));
        when(mapper.getFunCategoryList(any(FunCategory.class))).thenReturn(list);
        assertSame(list, service.getFunCategoryList(new FunCategory()));
    }

    @Test
    void getFunCategoryTreeShouldBuildTree() {
        // root(0) + 两个子节点（第二个命中 children 非空分支）+ 孤儿节点（无父级，被丢弃）
        FunCategory root = category(1L, "R", "0", "根");
        FunCategory child1 = category(2L, "C1", "R", "子1");
        FunCategory child2 = category(3L, "C2", "R", "子2");
        FunCategory orphan = category(4L, "O", "X", "孤儿");
        when(mapper.getFunCategoryList(any(FunCategory.class))).thenReturn(List.of(root, child1, child2, orphan));

        List<FunCategoryDto> tree = service.getFunCategoryTree(new FunCategory());

        assertEquals(1, tree.size());
        assertEquals("R", tree.get(0).getCategoryCode());
        assertEquals(2, tree.get(0).getChildren().size());
        assertEquals("C1", tree.get(0).getChildren().get(0).getCategoryCode());
        assertEquals("C2", tree.get(0).getChildren().get(1).getCategoryCode());
    }

    @Test
    void getFunCategoryOptionsShouldBuildTreeFromOptions() {
        FunCategory root = category(1L, "R", "0", "根");
        FunCategory child = category(2L, "C1", "R", "子1");
        when(mapper.getFunCategoryOptions(any(FunCategory.class))).thenReturn(List.of(root, child));

        List<FunCategoryDto> tree = service.getFunCategoryOptions(new FunCategory());

        assertEquals(1, tree.size());
        assertEquals(1, tree.get(0).getChildren().size());
    }

    @Test
    void createShouldGenerateCategoryCodeWhenBlankCode() {
        // categoryCode 为空：唯一性校验直接通过，生成编码后插入
        FunCategory entity = category(null, null, "0", "新分类");
        when(redisIdGenerator.generateIdWithPrefix("ctg_")).thenReturn("ctg_001");
        when(mapper.insert(entity)).thenReturn(1);

        FunCategory result = service.create(entity);

        assertEquals("ctg_001", result.getCategoryCode());
        verify(mapper).insert(entity);
    }

    @Test
    void createShouldThrowWhenCodeDuplicated() {
        FunCategory entity = category(null, "C1", "0", "新分类");
        when(mapper.selectOneByEntity(any(FunCategory.class))).thenReturn(category(2L, "C1", "0", "已有"));

        assertThrows(ValidationException.class, () -> service.create(entity));
    }

    @Test
    void createShouldPassWhenDuplicateIsSelf() {
        // 查到的唯一记录就是自身（id 一致），放行
        FunCategory entity = category(1L, "C1", "0", "分类");
        when(mapper.selectOneByEntity(any(FunCategory.class))).thenReturn(category(1L, "C1", "0", "分类"));
        when(mapper.insert(entity)).thenReturn(1);

        assertSame(entity, service.create(entity));
    }

    @Test
    void updateShouldThrowWhenRecordNotExist() {
        FunCategory entity = category(1L, "C1", "0", "分类");
        when(mapper.selectOneByEntity(any(FunCategory.class))).thenReturn(null);
        when(mapper.selectById(1L)).thenReturn(null);

        assertThrows(ValidationException.class, () -> service.update(entity));
    }

    @Test
    void updateShouldSkipPcodeCheckWhenPcodeNull() {
        FunCategory entity = category(1L, "C1", null, "新名");
        when(mapper.selectOneByEntity(any(FunCategory.class))).thenReturn(null);
        FunCategory old = category(1L, "C1", "0", "旧名");
        when(mapper.selectById(1L)).thenReturn(old);
        when(mapper.updateByIdSelective(any(FunCategory.class))).thenReturn(1);

        FunCategory result = service.update(entity);

        assertEquals("新名", result.getCategoryName());
        verify(mapper).updateByIdSelective(old);
    }

    @Test
    void updateShouldSkipPcodeCheckWhenPcodeEqualsSelf() {
        // pcode 等于自身编码：跳过父级链校验
        FunCategory entity = category(1L, "C1", "C1", "新名");
        when(mapper.selectOneByEntity(any(FunCategory.class))).thenReturn(category(1L, "C1", "0", "旧名"));
        when(mapper.selectById(1L)).thenReturn(category(1L, "C1", "0", "旧名"));
        when(mapper.updateByIdSelective(any(FunCategory.class))).thenReturn(1);

        assertEquals("新名", service.update(entity).getCategoryName());
    }

    @Test
    void updateShouldThrowWhenPcodeChainContainsSelf() {
        // 父级链 R←B←C，将 A 的父级改为 C：链上回溯发现自身 A，拒绝
        FunCategory self = category(1L, "A", null, "自身");
        List<FunCategory> orgs = List.of(
            category(1L, "A", null, "自身"),
            category(2L, "B", "A", "父级"),
            category(3L, "C", "B", "祖父级"));
        when(mapper.selectOneByEntity(any(FunCategory.class))).thenReturn(null);
        when(mapper.selectById(1L)).thenReturn(self);
        FunCategory entity = category(1L, "A", "C", "自身");
        when(mapper.getFunCategoryList(any(FunCategory.class))).thenReturn(orgs);

        ValidationException ex = assertThrows(ValidationException.class, () -> service.update(entity));
        assertEquals("请不要选择自身，或自身的子节点作为新的父节点！", ex.getMessage());
    }

    @Test
    void updateShouldPassWhenPcodeChainTerminatesAtRoot() {
        // 父级链 C(pcode=0) 在链上但回溯不到自身：递归正常返回后 break，放行更新
        FunCategory old = category(1L, "A", "0", "自身");
        List<FunCategory> orgs = List.of(
            category(1L, "A", "0", "自身"),
            category(3L, "C", "0", "新父级"));
        when(mapper.selectOneByEntity(any(FunCategory.class))).thenReturn(null);
        when(mapper.selectById(1L)).thenReturn(old);
        FunCategory entity = category(1L, "A", "C", "自身");
        when(mapper.getFunCategoryList(any(FunCategory.class))).thenReturn(orgs);
        when(mapper.updateByIdSelective(any(FunCategory.class))).thenReturn(1);

        assertEquals("自身", service.update(entity).getCategoryName());
    }

    @Test
    void updateShouldPassWhenPcodeNotFoundInChain() {
        // pcode 不在分类列表中：校验循环无命中，放行
        FunCategory old = category(1L, "A", "0", "自身");
        when(mapper.selectOneByEntity(any(FunCategory.class))).thenReturn(null);
        when(mapper.selectById(1L)).thenReturn(old);
        FunCategory entity = category(1L, "A", "Z", "自身");
        when(mapper.getFunCategoryList(any(FunCategory.class))).thenReturn(List.of(old));
        when(mapper.updateByIdSelective(any(FunCategory.class))).thenReturn(1);

        assertEquals("自身", service.update(entity).getCategoryName());
    }

    @Test
    void customDeleteShouldThrowWhenRecordMissing() {
        FunCategory entity = category(1L, "C1", "0", "分类");
        when(mapper.selectById(1L)).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class, () -> service.customDelete(entity));
        assertEquals("数据不存在, 或无权操作此数据!", ex.getMessage());
    }

    @Test
    void customDeleteShouldThrowWhenFunctionsAttached() {
        when(mapper.selectById(1L)).thenReturn(category(1L, "C1", "0", "分类"));
        FunFunction f1 = new FunFunction();
        f1.setFunName("函数1");
        FunFunction f2 = new FunFunction();
        f2.setFunName("函数2");
        when(funFunctionMapper.selectByEntity(any(FunFunction.class))).thenReturn(List.of(f1, f2));

        ValidationException ex = assertThrows(ValidationException.class, () -> service.customDelete(category(1L, null, null, null)));
        assertTrue(ex.getMessage().contains("函数1"));
        assertTrue(ex.getMessage().contains("函数2"));
    }

    @Test
    void customDeleteShouldRemoveWhenNoFunctionsAttached() {
        when(mapper.selectById(1L)).thenReturn(category(1L, "C1", "0", "分类"));
        when(funFunctionMapper.selectByEntity(any(FunFunction.class))).thenReturn(List.of());
        when(mapper.deleteByIdEntity(any(FunCategory.class))).thenReturn(1);

        assertEquals(1, service.customDelete(category(1L, null, null, null)));
        verify(mapper).deleteByIdEntity(any(FunCategory.class));
    }

    @Test
    void duplicateCheckShouldPassWhenCodeBlankOnUpdate() {
        // categoryCode 为空（唯一条件为空）时校验直接通过；pcode 非空时进入父级链校验（列表无命中放行）
        FunCategory entity = category(1L, null, "0", "分类");
        when(mapper.selectById(1L)).thenReturn(category(1L, null, "0", "旧"));
        when(mapper.getFunCategoryList(any(FunCategory.class))).thenReturn(List.of());
        when(mapper.updateByIdSelective(any(FunCategory.class))).thenReturn(1);

        assertEquals("分类", service.update(entity).getCategoryName());
    }
}
