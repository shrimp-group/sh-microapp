package io.kubernetes.client.custom;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonWriter;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * vendored IntOrString（覆盖自 client-java v26 修复 getStrValue/getIntValue NPE）的行为测试。
 * 两个构造器互斥赋值，throw 分支需借助反射构造字段组合方可触达。
 */
class IntOrStringTest {

    private final IntOrString.IntOrStringAdapter adapter = new IntOrString.IntOrStringAdapter();

    @Test
    void stringConstructorShouldKeepStringValue() {
        IntOrString value = new IntOrString("http");
        assertFalse(value.isInteger());
        assertEquals("http", value.getStrValue());
        assertNull(value.getIntValue());
        assertEquals("http", value.toString());
    }

    @Test
    void intConstructorShouldKeepIntValue() {
        IntOrString value = new IntOrString(8080);
        assertTrue(value.isInteger());
        assertEquals(8080, value.getIntValue());
        assertNull(value.getStrValue());
        assertEquals("8080", value.toString());
    }

    @Test
    void getStrValueShouldReturnNullWhenAbsent() {
        // 补丁行为：int 构造时 strValue 为 null，getStrValue 返回 null 而非 NPE/异常
        assertNull(new IntOrString(1).getStrValue());
    }

    @Test
    void getIntValueShouldReturnNullWhenAbsent() {
        // 补丁行为：string 构造时 intValue 为 null，getIntValue 返回 null 而非 NPE/异常
        assertNull(new IntOrString("s").getIntValue());
    }

    @Test
    void getStrValueShouldThrowWhenIntegerAndStringCoexist() throws Exception {
        IntOrString value = new IntOrString(80);
        setField(value, "strValue", "http");
        assertThrows(IllegalStateException.class, value::getStrValue);
    }

    @Test
    void getIntValueShouldThrowWhenStringAndIntCoexist() throws Exception {
        IntOrString value = new IntOrString("http");
        setField(value, "intValue", 80);
        assertThrows(IllegalStateException.class, value::getIntValue);
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field field = IntOrString.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    @Test
    void equalsAndHashCodeShouldFollowTypeAndValue() {
        IntOrString s1 = new IntOrString("s");
        IntOrString s2 = new IntOrString("s");
        IntOrString s3 = new IntOrString("x");
        IntOrString i1 = new IntOrString(1);
        IntOrString i2 = new IntOrString(1);

        assertEquals(s1, s1);
        assertEquals(s1, s2);
        assertEquals(s1.hashCode(), s2.hashCode());
        assertNotEquals(s1, s3);
        assertEquals(i1, i2);
        assertNotEquals(s1, i1);
        assertNotEquals(s1, "s");
        assertEquals(i1.hashCode(), new IntOrString(1).hashCode());
    }

    @Test
    void adapterShouldWriteIntAndString() throws IOException {
        StringWriter intOut = new StringWriter();
        JsonWriter intWriter = new JsonWriter(intOut);
        adapter.write(intWriter, new IntOrString(80));
        intWriter.close();
        assertEquals("80", intOut.toString());

        StringWriter strOut = new StringWriter();
        JsonWriter strWriter = new JsonWriter(strOut);
        adapter.write(strWriter, new IntOrString("http"));
        strWriter.close();
        assertEquals("\"http\"", strOut.toString());
    }

    @Test
    void adapterShouldReadNumberStringAndRejectOther() throws IOException {
        IntOrString num = adapter.read(new JsonReader(new StringReader("42")));
        assertTrue(num.isInteger());
        assertEquals(42, num.getIntValue());

        IntOrString str = adapter.read(new JsonReader(new StringReader("\"http\"")));
        assertFalse(str.isInteger());
        assertEquals("http", str.getStrValue());

        try (JsonReader reader = new JsonReader(new StringReader("true"))) {
            IllegalStateException ex = assertThrows(IllegalStateException.class, () -> adapter.read(reader));
            assertTrue(ex.getMessage().startsWith("Could not deserialize to IntOrString"));
        }
    }
}
