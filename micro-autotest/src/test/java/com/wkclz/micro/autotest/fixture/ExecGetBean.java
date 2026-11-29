package com.wkclz.micro.autotest.fixture;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * GET 参数展开 fixture：覆盖基本类型字段、枚举、集合/数组/接口/嵌套（深度超限）等分支
 */
public class ExecGetBean {

    private static final String CONST_FIELD = "c";
    private final String finalField = "f";
    private String name;
    private Integer num;
    private Boolean flag;
    private Double amount;
    private LocalDate date;
    private BigDecimal money;
    private Object any;
    private Runnable callback;
    private List<String> items;
    private String[] arr;
    private Nested1 nested;
    private GenFixtures.Sample en;

    public static class Nested1 {
        private Nested2 n2;
    }

    public static class Nested2 {
        private Nested3 n3;
    }

    public static class Nested3 {
        private Nested4 n4;
    }

    public static class Nested4 {
        private String s;
    }
}
