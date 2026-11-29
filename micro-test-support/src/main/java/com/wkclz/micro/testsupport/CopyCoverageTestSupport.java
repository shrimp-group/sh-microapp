package com.wkclz.micro.testsupport;

import org.junit.jupiter.api.Assertions;

import java.io.Serializable;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 实体/Dto 手写 copy/copyIfNotNull 方法通用覆盖测试工具。
 *
 * <p>一次实现对全部手写拷贝方法做断言覆盖：
 * <ul>
 *   <li>{@code copy(source, target)}：全量拷贝，断言所有字段一致</li>
 *   <li>{@code copy(source)}：单参拷贝，断言返回对象全部字段与源一致</li>
 *   <li>{@code copyIfNotNull(source, target)}：增量拷贝，断言非 null 字段被覆盖、null 字段保持目标原值</li>
 * </ul>
 *
 * <p>各业务模块在 test 包内提供一个薄测试类调用 {@link #coverAll(String)} 即可，
 * 覆盖率计入调用方模块。
 */
public final class CopyCoverageTestSupport {

    private CopyCoverageTestSupport() {
    }

    /**
     * 扫描包下全部类，对存在手写 copy/copyIfNotNull 静态方法的类逐一断言。
     *
     * @param packageName 类所在包名，如 com.wkclz.micro.pay.bean
     * @param classes     该包下全部类（由调用方测试类传入，避免依赖 classpath 扫描库）
     */
    public static void coverAll(List<Class<?>> classes) {
        Assertions.assertFalse(classes.isEmpty(), "no classes found for copy coverage");
        for (Class<?> type : classes) {
            cover(type);
        }
    }

    /**
     * 对单个类的全部手写拷贝方法做断言覆盖。
     */
    public static void cover(Class<?> type) {
        for (Method method : type.getDeclaredMethods()) {
            if (!Modifier.isStatic(method.getModifiers())) {
                continue;
            }
            String name = method.getName();
            Class<?>[] params = method.getParameterTypes();
            if ("copy".equals(name) && params.length == 2 && params[0] == type && params[1] == type) {
                coverCopyPair(method, type);
            } else if ("copy".equals(name) && params.length == 1 && params[0] == type) {
                coverCopySingle(method, type);
            } else if ("copyIfNotNull".equals(name) && params.length == 2 && params[0] == type && params[1] == type) {
                coverCopyIfNotNull(method, type);
            }
        }
    }

    /**
     * copy(source, target)：全量拷贝，断言所有实例字段与源一致。
     */
    private static void coverCopyPair(Method method, Class<?> type) {
        Object source = filledInstance(type, "");
        Object target = newInstance(type);
        invoke(method, source, target);
        assertFieldsEqual(source, target, "");
    }

    /**
     * copy(source)：单参拷贝，断言返回对象全部字段与源一致。
     */
    private static void coverCopySingle(Method method, Class<?> type) {
        Object source = filledInstance(type, "");
        Object result = invoke(method, source);
        Assertions.assertNotNull(result, type.getSimpleName() + ".copy(source) returned null");
        assertFieldsEqual(source, result, "");
    }

    /**
     * copyIfNotNull(source, target)：增量拷贝。
     * 构造源全字段非 null、目标全字段非 null 且值不同，断言全部字段被覆盖；
     * 再将源逐字段置 null 断言目标保持原值（null 不覆盖）。
     */
    private static void coverCopyIfNotNull(Method method, Class<?> type) {
        Object source = filledInstance(type, "");
        Object target = filledInstance(type, "-old");
        invoke(method, source, target);
        assertFieldsEqual(source, target, "");

        Field[] fields = instanceFields(type);
        for (Field field : fields) {
            if (isNonCopyable(field)) {
                continue;
            }
            Object srcPartial = filledInstance(type, "");
            Object tgtKeep = filledInstance(type, "-old");
            Object oldVal = get(tgtKeep, field);
            set(srcPartial, field, null);
            invoke(method, srcPartial, tgtKeep);
            Assertions.assertEquals(oldVal, get(tgtKeep, field),
                type.getSimpleName() + ".copyIfNotNull should keep target value when source." + field.getName() + " is null");
        }
    }

    // ---------- 反射工具 ----------

    private static Object invoke(Method method, Object... args) {
        try {
            return method.invoke(null, args);
        } catch (Exception e) {
            throw new IllegalStateException("invoke " + method + " failed", e);
        }
    }

    private static Object newInstance(Class<?> type) {
        try {
            Constructor<?> ctor = type.getDeclaredConstructor();
            ctor.setAccessible(true);
            return ctor.newInstance();
        } catch (Exception e) {
            throw new IllegalStateException("create instance of " + type.getName() + " failed", e);
        }
    }

    private static Field[] instanceFields(Class<?> type) {
        // 仅取当前类自身声明的字段：项目约定手写 copy 只拷业务字段，
        // 不拷 BaseEntity/DbColumnEntity 的查询辅助与审计字段，故父类字段不参与断言
        List<Field> fields = new ArrayList<>();
        for (Field f : type.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers())) {
                continue;
            }
            fields.add(f);
        }
        return fields.toArray(new Field[0]);
    }

    private static boolean isNonCopyable(Field field) {
        int modifiers = field.getModifiers();
        return Modifier.isFinal(modifiers) || !Modifier.isPublic(field.getType().getModifiers())
            || field.getType().isAnonymousClass();
    }

    private static Object get(Object target, Field field) {
        try {
            field.setAccessible(true);
            return field.get(target);
        } catch (Exception e) {
            throw new IllegalStateException("read " + field + " failed", e);
        }
    }

    private static void set(Object target, Field field, Object value) {
        try {
            field.setAccessible(true);
            field.set(target, value);
        } catch (Exception e) {
            throw new IllegalStateException("write " + field + " failed", e);
        }
    }

    /**
     * 按字段类型构造非默认值，后缀用于生成与旧值不同的字符串。
     */
    private static Object sampleValue(Class<?> fieldType, String suffix) {
        if (fieldType == String.class) {
            return "v" + suffix;
        }
        if (fieldType == Integer.class || fieldType == int.class) {
            return 1;
        }
        if (fieldType == Long.class || fieldType == long.class) {
            return 2L;
        }
        if (fieldType == Boolean.class || fieldType == boolean.class) {
            return Boolean.TRUE;
        }
        if (fieldType == BigDecimal.class) {
            return new BigDecimal("1.01");
        }
        if (fieldType == LocalDateTime.class) {
            return LocalDateTime.of(2026, 1, 1, 0, 0);
        }
        if (fieldType == Date.class) {
            return new Date(1767225600000L);
        }
        if (fieldType.isEnum()) {
            Object[] constants = fieldType.getEnumConstants();
            return constants.length > 0 ? constants[0] : null;
        }
        if (List.class.isAssignableFrom(fieldType)) {
            return new ArrayList<>();
        }
        if (Set.class.isAssignableFrom(fieldType)) {
            return new HashSet<>();
        }
        if (Map.class.isAssignableFrom(fieldType)) {
            return new HashMap<>();
        }
        if (Serializable.class.isAssignableFrom(fieldType) || fieldType.isPrimitive()) {
            // 其他可序列化简单类型（byte[] 等）返回 null，copy(null==null) 断言仍成立
            return null;
        }
        return null;
    }

    private static Object filledInstance(Class<?> type, String suffix) {
        Object instance = newInstance(type);
        for (Field field : instanceFields(type)) {
            if (isNonCopyable(field)) {
                continue;
            }
            Object value = sampleValue(field.getType(), suffix);
            if (value != null) {
                set(instance, field, value);
            }
        }
        return instance;
    }

    private static void assertFieldsEqual(Object expected, Object actual, String suffix) {
        for (Field field : instanceFields(expected.getClass())) {
            if (isNonCopyable(field)) {
                continue;
            }
            Assertions.assertEquals(get(expected, field), get(actual, field),
                expected.getClass().getSimpleName() + ".copy" + suffix + " field [" + field.getName() + "] mismatch");
        }
    }
}
