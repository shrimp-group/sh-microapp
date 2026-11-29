package com.wkclz.micro.autotest.fixture;

import org.springframework.context.ApplicationContext;

/**
 * MockHelper fixture：覆盖 static/final 字段跳过、Bean 名命中与未命中分支
 */
public class MockTargetController {

    private static String staticField;
    private final String finalField = "f";
    private ApplicationContext applicationContext;
    private GenFixtures.Iface noBeanField;
}
