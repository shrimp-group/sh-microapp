package com.wkclz.micro.dag.utils;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TimeUtilsTest {

    @Test
    void parseFlexibleDateTime_localDateTimeFormat() {
        LocalDateTime t = TimeUtils.parseFlexibleDateTime("2026-01-15T10:30:00");
        assertEquals(LocalDateTime.of(2026, 1, 15, 10, 30, 0), t);
    }

    @Test
    void parseFlexibleDateTime_instantFormatConvertsToSystemZone() {
        LocalDateTime t = TimeUtils.parseFlexibleDateTime("2026-01-15T00:00:00Z");
        assertEquals(LocalDateTime.ofInstant(java.time.Instant.parse("2026-01-15T00:00:00Z"),
            java.time.ZoneId.systemDefault()), t);
    }

    @Test
    void parseFlexibleDateTime_bothFail_rethrows() {
        assertThrows(Exception.class, () -> TimeUtils.parseFlexibleDateTime("not-a-time"));
    }

    @Test
    void privateConstructor_instantiableOnlyViaReflection() throws Exception {
        java.lang.reflect.Constructor<TimeUtils> ctor = TimeUtils.class.getDeclaredConstructor();
        ctor.setAccessible(true);
        assertNotNull(ctor.newInstance());
    }
}
