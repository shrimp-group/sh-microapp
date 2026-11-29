package com.wkclz.micro.dag.bean.enums;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SystemHandlerTest {

    @Test
    void of_nullOrUnknown_returnsNull() {
        assertNull(SystemHandler.of(null));
        assertNull(SystemHandler.of("ghost"));
    }

    @Test
    void of_knownCodes() {
        assertEquals(SystemHandler.START, SystemHandler.of("system-start"));
        assertEquals(SystemHandler.END, SystemHandler.of("system-end"));
        assertEquals(SystemHandler.BRANCH, SystemHandler.of("system-branch"));
        assertEquals(SystemHandler.TIMER, SystemHandler.of("system-timer"));
    }

    @Test
    void timerPairsWithNormalNodeType() {
        assertEquals(NodeType.NORMAL.getCode(), SystemHandler.TIMER.getNodeType().getCode());
        assertFalse(SystemHandler.TIMER.getNodeType() == NodeType.START);
        assertTrue(SystemHandler.START.getNodeType() == NodeType.START);
    }
}
