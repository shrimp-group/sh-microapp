package com.wkclz.micro.material.support;

import java.lang.reflect.Field;

/**
 * 测试注入工具：把 mapper mock 注入 BaseService 泛型字段与 Service 子类 shadow 字段。
 * Mockito @InjectMocks 无法注入 BaseService 的泛型 mapper 字段，统一走反射注入。
 */
public final class MapperInjector {

    private MapperInjector() {
    }

    /**
     * 沿类层级注入全部名为 mapper 的字段（子类 shadow 字段 + BaseService 泛型字段共用同一个 mock）
     */
    public static void inject(Object service, Object mapper) {
        Class<?> type = service.getClass();
        while (type != null && type != Object.class) {
            try {
                Field field = type.getDeclaredField("mapper");
                field.setAccessible(true);
                field.set(service, mapper);
            } catch (NoSuchFieldException ignored) {
                // 该层级未声明 mapper 字段，继续向上找
            } catch (IllegalAccessException e) {
                throw new IllegalStateException("inject mapper into " + type.getName() + " failed", e);
            }
            type = type.getSuperclass();
        }
    }
}
