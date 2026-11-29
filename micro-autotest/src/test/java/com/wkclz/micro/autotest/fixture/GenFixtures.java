package com.wkclz.micro.autotest.fixture;

/**
 * 测试数据生成 fixture：覆盖 TestDataGenerator 的构造失败/跳过字段/空枚举/抽象与接口等分支
 */
public final class GenFixtures {

    private GenFixtures() {
    }

    public static class Body {
        public String name;
    }

    public interface Iface {
    }

    public abstract static class Abstract {
    }

    public static class NoDefaultCtor {
        public NoDefaultCtor(int value) {
            // 仅含带参构造器，触发 NoSuchMethodException 分支
        }
    }

    public static class ThrowCtor {
        public ThrowCtor() {
            throw new IllegalStateException("ctor boom");
        }
    }

    public static class SkipBean {
        public Long id;
        public Integer version;
        public String deleted;
        public String name;
    }

    public enum Sample {
        A, B
    }

    public enum Empty {
    }
}
