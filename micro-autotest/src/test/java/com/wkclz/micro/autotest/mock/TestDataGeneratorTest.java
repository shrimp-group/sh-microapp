package com.wkclz.micro.autotest.mock;

import com.wkclz.micro.autotest.fixture.ExecGetBean;
import com.wkclz.micro.autotest.fixture.GenFixtures;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Date;
import java.util.HashMap;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TestDataGenerator 单元测试：覆盖全部类型分支（原始类型/包装类/时间/枚举首值/空枚举/数组/
 * 集合/接口与抽象类/null/深度超限/构造器缺失与抛错/跳过字段）
 */
class TestDataGeneratorTest {

    @Test
    void generateShouldReturnFixedValuesForPrimitiveTypes() {
        assertEquals(Boolean.TRUE, TestDataGenerator.generate(boolean.class));
        assertEquals(Boolean.TRUE, TestDataGenerator.generate(Boolean.class));
        assertEquals((byte) 1, TestDataGenerator.generate(byte.class));
        assertEquals((byte) 1, TestDataGenerator.generate(Byte.class));
        assertEquals((short) 1, TestDataGenerator.generate(short.class));
        assertEquals((short) 1, TestDataGenerator.generate(Short.class));
        assertEquals(1, TestDataGenerator.generate(int.class));
        assertEquals(1, TestDataGenerator.generate(Integer.class));
        assertEquals(1L, TestDataGenerator.generate(long.class));
        assertEquals(1L, TestDataGenerator.generate(Long.class));
        assertEquals(1.0f, TestDataGenerator.generate(float.class));
        assertEquals(1.0f, TestDataGenerator.generate(Float.class));
        assertEquals(1.0, TestDataGenerator.generate(double.class));
        assertEquals(1.0, TestDataGenerator.generate(Double.class));
        assertEquals('a', TestDataGenerator.generate(char.class));
        assertEquals('a', TestDataGenerator.generate(Character.class));
        assertEquals("", TestDataGenerator.generate(String.class));
    }

    @Test
    void generateShouldReturnInstancesForTimeAndObjectTypes() {
        assertNotNull(TestDataGenerator.generate(LocalDateTime.class));
        assertNotNull(TestDataGenerator.generate(LocalDate.class));
        assertNotNull(TestDataGenerator.generate(LocalTime.class));
        assertNotNull(TestDataGenerator.generate(Date.class));
        // BigDecimal 无无参构造器，走构造失败兜底返回 null
        assertNull(TestDataGenerator.generate(BigDecimal.class));
        assertTrue(TestDataGenerator.generate(Object.class) instanceof HashMap);
    }

    @Test
    void generateShouldHandleEnumArrayCollectionAndAbstractTypes() {
        assertSame(GenFixtures.Sample.A, TestDataGenerator.generate(GenFixtures.Sample.class));
        assertNull(TestDataGenerator.generate(GenFixtures.Empty.class));
        assertTrue(TestDataGenerator.generate(int[].class) instanceof int[]);
        assertTrue(TestDataGenerator.generate(String[].class) instanceof String[]);
        assertTrue(TestDataGenerator.generate(java.util.ArrayList.class) instanceof List);
        assertTrue(TestDataGenerator.generate(java.util.HashSet.class) instanceof java.util.Set);
        assertTrue(TestDataGenerator.generate(HashMap.class) instanceof HashMap);
        assertNull(TestDataGenerator.generate(GenFixtures.Iface.class));
        assertNull(TestDataGenerator.generate(GenFixtures.Abstract.class));
        assertNull(TestDataGenerator.generate(null));
    }

    @Test
    void generateShouldFillPojoFieldsAndRespectDepthAndSkipRules() throws Exception {
        assertNotNull(TestDataGenerator.generate(ExecGetBean.class));

        GenFixtures.SkipBean skipBean = (GenFixtures.SkipBean) TestDataGenerator.generate(GenFixtures.SkipBean.class);
        assertNull(skipBean.id);
        assertNull(skipBean.version);
        assertNull(skipBean.deleted);
        assertEquals("", skipBean.name);

        assertNull(TestDataGenerator.generate(ExecGetBean.class, 99));
        assertNull(TestDataGenerator.generate(GenFixtures.NoDefaultCtor.class));
        assertNull(TestDataGenerator.generate(GenFixtures.ThrowCtor.class));
    }

    @Test
    void generateForParamsShouldFillEachParamType() {
        List<Object> params = TestDataGenerator.generateForParams(
            List.of(String.class, int.class, GenFixtures.Iface.class));

        assertEquals("", params.get(0));
        assertEquals(1, params.get(1));
        assertNull(params.get(2));
    }

    @Test
    void implicitConstructorShouldBeAccessible() {
        assertNotNull(new TestDataGenerator());
    }
}
