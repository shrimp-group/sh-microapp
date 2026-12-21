package com.wkclz.micro.flowable.bean.enums;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 枚举覆盖测试：values()/valueOf() 全枚举遍历
 */
class EnumsCoverageTest {

    @Test
    void allEnumsShouldExposeValuesAndValueOf() {
        assertEquals(7, NodeType.values().length);
        assertEquals(NodeType.APPROVAL, NodeType.valueOf("APPROVAL"));

        assertEquals(6, ApplyStatus.values().length);
        assertEquals(ApplyStatus.RUNNING, ApplyStatus.valueOf("RUNNING"));

        assertEquals(9, ApprovalAction.values().length);
        assertEquals(ApprovalAction.SUBMIT, ApprovalAction.valueOf("SUBMIT"));
        assertEquals(ApprovalAction.ADD_SIGN, ApprovalAction.valueOf("ADD_SIGN"));
        assertEquals(ApprovalAction.REMOVE_SIGN, ApprovalAction.valueOf("REMOVE_SIGN"));

        assertEquals(3, ProcessVersionStatus.values().length);
        assertEquals(ProcessVersionStatus.DEPLOYED, ProcessVersionStatus.valueOf("DEPLOYED"));

        assertEquals(5, ErrorType.values().length);
        assertEquals(ErrorType.QUERY_ERROR, ErrorType.valueOf("QUERY_ERROR"));

        assertEquals(3, HandleStatus.values().length);
        assertEquals(HandleStatus.PENDING, HandleStatus.valueOf("PENDING"));

        assertEquals(5, ApproveStrategy.values().length);
        assertEquals(ApproveStrategy.OR_SIGN, ApproveStrategy.valueOf("OR_SIGN"));
    }
}
