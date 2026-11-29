package com.wkclz.micro.dag.bean.dto;

import com.wkclz.micro.dag.bean.enums.NodeParamType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NodeParamDefTest {

    @Test
    void of_initializesKeyLabelType() {
        NodeParamDef def = NodeParamDef.of("delayMs", "延时", NodeParamType.NUMBER);
        assertEquals("delayMs", def.getKey());
        assertEquals("延时", def.getLabel());
        assertEquals(NodeParamType.NUMBER, def.getType());
        assertTrue(!def.isRequired());
        assertNull(def.getMin());
    }

    @Test
    void builderChain_allAccessors() {
        NodeParamDef def = NodeParamDef.of("cron", "cron 表达式", NodeParamType.CRON)
            .required()
            .requiredWhen("triggerType", "TIMER")
            .range(0L, 10L)
            .options(new NodeParamDef.Option("TIMER", "定时"), new NodeParamDef.Option("MANUAL", "手动"))
            .defaultValue("* * * * * *")
            .placeholder("请输入 cron")
            .help("Spring Cron 表达式");

        assertTrue(def.isRequired());
        assertEquals("triggerType", def.getRequiredWhenKey());
        assertEquals("TIMER", def.getRequiredWhenValue());
        assertEquals(0L, def.getMin());
        assertEquals(10L, def.getMax());
        assertEquals(2, def.getOptions().size());
        assertEquals("TIMER", def.getOptions().get(0).getValue());
        assertEquals("定时", def.getOptions().get(0).getLabel());
        assertEquals("* * * * * *", def.getDefaultValue());
        assertEquals("请输入 cron", def.getPlaceholder());
        assertEquals("Spring Cron 表达式", def.getHelp());
        assertTrue(def.getOptions() instanceof List);
    }
}
