package com.wkclz.micro.dag.bean.constant;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class DagConstantsTest {

    @Test
    void constants_holdDocumentedValues() {
        assertEquals("NORMAL", DagConstants.EDGE_TYPE_NORMAL);
        assertEquals("CONDITION", DagConstants.EDGE_TYPE_CONDITION);
        assertEquals("db", DagConstants.CHANNEL_DB);
        assertEquals("pubsub", DagConstants.CHANNEL_PUBSUB);
        assertEquals("upstreams", DagConstants.SNAPSHOT_KEY_UPSTREAMS);
        assertEquals(30_000L, DagConstants.LEASE_MARGIN_MS);
        assertEquals(1_000_000L, DagConstants.MS_TO_NS);
    }

    @Test
    void privateConstructor_instantiableOnlyViaReflection() throws Exception {
        java.lang.reflect.Constructor<DagConstants> ctor = DagConstants.class.getDeclaredConstructor();
        ctor.setAccessible(true);
        assertNotNull(ctor.newInstance());
    }
}
