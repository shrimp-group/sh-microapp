package com.wkclz.micro.pdf.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * PDF 配置项单元测试
 */
class PdfConfigTest {

    @Test
    void shouldSetAndGetSimsunPath() {
        PdfConfig config = new PdfConfig();
        config.setSimsunPath("/usr/share/fonts/zh/simsun.ttf");
        assertEquals("/usr/share/fonts/zh/simsun.ttf", config.getSimsunPath());
    }
}
