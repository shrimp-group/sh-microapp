package com.wkclz.micro.dag.bean.enums;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InstanceStatusTest {

    @Test
    void isStable_onlyRunningIsUnstable() {
        assertFalse(InstanceStatus.RUNNING.isStable());
        assertTrue(InstanceStatus.SUCCESS.isStable());
        assertTrue(InstanceStatus.FAILED.isStable());
        assertTrue(InstanceStatus.STOPPED.isStable());
        assertTrue(InstanceStatus.TERMINATED.isStable());
    }
}
