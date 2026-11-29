package com.wkclz.micro.dag.utils;

import com.wkclz.core.exception.ValidationException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JsonUtilsTest {

    /** getter 抛异常的不可序列化对象 */
    static class Boom {
        public String getVal() {
            throw new IllegalStateException("boom");
        }
    }

    @Test
    void parseMap_blankReturnsEmpty() {
        assertEquals(Map.of(), JsonUtils.parseMap(null));
        assertEquals(Map.of(), JsonUtils.parseMap("  "));
    }

    @Test
    void parseMap_invalidJsonFallsBackToEmpty() {
        assertEquals(Map.of(), JsonUtils.parseMap("not-json"));
        assertEquals(Map.of("k", "v"), JsonUtils.parseMap("{\"k\":\"v\"}"));
    }

    @Test
    void parseMapQuiet_invalidJsonSilentlyFallsBackToEmpty() {
        assertEquals(Map.of(), JsonUtils.parseMapQuiet(null));
        assertEquals(Map.of(), JsonUtils.parseMapQuiet("[1,2"));
        assertEquals(Map.of("k", 1), JsonUtils.parseMapQuiet("{\"k\":1}"));
    }

    @Test
    void readValue_parsesToTargetType() {
        Map<?, ?> map = JsonUtils.readValue("{\"a\":2}", Map.class);
        assertEquals(2, map.get("a"));
    }

    @Test
    void toJson_serializationFailureFallsBackToEmptyObject() {
        assertEquals("{\"a\":1}", JsonUtils.toJson(Map.of("a", 1)));
        assertEquals("{}", JsonUtils.toJson(new Boom()));
    }

    @Test
    void toJsonStrict_serializationFailureThrows() {
        assertEquals("{}", JsonUtils.toJsonStrict(Map.of()));
        assertThrows(ValidationException.class, () -> JsonUtils.toJsonStrict(List.of(new Boom())));
    }

    @Test
    void privateConstructor_instantiableOnlyViaReflection() throws Exception {
        java.lang.reflect.Constructor<JsonUtils> ctor = JsonUtils.class.getDeclaredConstructor();
        ctor.setAccessible(true);
        assertNotNull(ctor.newInstance());
    }
}
