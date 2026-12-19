package cn.coderule.common.util.lang.bean;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.function.Predicate;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.builder.CompareToBuilder;
import org.apache.commons.lang3.builder.EqualsBuilder;
import org.apache.commons.lang3.builder.HashCodeBuilder;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.BeanWrapper;
import org.springframework.beans.BeanWrapperImpl;
import cn.coderule.common.lang.exception.lang.NullPointerException;

import java.beans.FeatureDescriptor;
import java.beans.PropertyDescriptor;
import java.lang.reflect.Field;
import java.util.*;
import java.util.stream.Stream;

/**
 * com.wolf.common.util.lang
 *
 * @author Wingle
 * @since 2020/2/14 5:44 下午
 **/
@Slf4j
public class BeanUtil {
    public static void checkNotNull(Object a) {
        if (a != null) {
            return;
        }

        throw new NullPointerException();
    }

    public static boolean isTrue(Boolean data) {
        return data != null && data;
    }

    public static boolean notTrue(Boolean data) {
        return data == null || !data;
    }

    public static boolean equals(Object a, Object b) {
        return Objects.equals(a, b);
    }

    /**
     * Returns the names of the source bean's properties whose value is null.
     * <p>Pass them as {@code ignoreProperties} to keep the target's values instead of
     * overwriting them with null:
     * {@code copyProperties(source, target, getNullPropertyNames(source))}.
     *
     * @param source the source bean
     */
    public static String[] getNullPropertyNames(Object source) {
        final BeanWrapper wrappedSource = new BeanWrapperImpl(source);
        return Stream.of(wrappedSource.getPropertyDescriptors())
                .map(FeatureDescriptor::getName)
                .filter(propertyName -> {
                    try {
                        return wrappedSource.getPropertyValue(propertyName) == null;
                    } catch (Exception e) {
                        return false;
                    }
                })
                .toArray(String[]::new);
    }

    public static <T> ArrayList<String> getPropertyNames(@NonNull Class<T> clazz) {
        ArrayList<String> properties = new ArrayList<>();
        Field[] fields = clazz.getDeclaredFields();

        try {
            for (Field field : fields) {
                field.setAccessible(true);
                properties.add(field.getName());
            }
        } catch (RuntimeException e) {
            log.error(e.getMessage(), e);
            return properties;
        }

        return properties;
    }

    public static Map<String, Object> toMap(@NonNull Object object) {
        Map<String, Object> map = new HashMap<>();
        Field[] fields = object.getClass().getDeclaredFields();

        try {
            for (Field field : fields) {
                field.setAccessible(true);
                map.put(field.getName(), field.get(object));
            }
        } catch (IllegalAccessException e) {
            log.error("BeanUtil toMap Error:", e);
            return map;
        }

        return map;
    }

    public static String toString(Object o) {
        if (o == null) {
            return "";
        }

        return o.toString();
    }

    public static String toString(final Properties properties) {
        return toString(properties, false);
    }

    public static String toString(final Properties properties, final boolean isSort) {
        StringBuilder sb = new StringBuilder();
        Set<Map.Entry<Object, Object>> entrySet = isSort ? new TreeMap<>(properties).entrySet() : properties.entrySet();
        for (Map.Entry<Object, Object> entry : entrySet) {
            if (entry.getValue() == null) {
                continue;
            }

            sb.append(entry.getKey().toString())
                .append("=")
                .append(entry.getValue().toString())
                .append("\n");
        }
        return sb.toString();
    }

    public static Properties toProperties(final String str) {
        Properties properties = new Properties();
        try {
            InputStream in = new ByteArrayInputStream(str.getBytes(StandardCharsets.UTF_8));
            properties.load(in);
        } catch (Exception e) {
            log.error("Failed to handle properties", e);
            return null;
        }

        return properties;
    }

    public static Properties toProperties(final Object object) {
        Properties properties = new Properties();

        Class<?> objectClass = object.getClass();
        while (true) {
            toProperties(object, objectClass, properties);

            if (objectClass == Object.class || objectClass.getSuperclass() == Object.class) {
                break;
            }
            objectClass = objectClass.getSuperclass();
        }

        return properties;
    }

    private static void toProperties(final Object object, final Class<?> objectClass, Properties properties) {
        Field[] fields = objectClass.getDeclaredFields();
        for (Field field : fields) {
            if (Modifier.isStatic(field.getModifiers())) {
                continue;
            }

            String name = field.getName();
            if (name.startsWith("this")) {
                continue;
            }

            Object value = null;
            try {
                field.setAccessible(true);
                value = field.get(object);
            } catch (IllegalAccessException e) {
                log.error("Failed to handle properties", e);
            }

            if (value != null) {
                properties.setProperty(name, value.toString());
            }
        }
    }

    public static void toObject(final Properties p, final Object object) {
        Method[] methods = object.getClass().getMethods();
        for (Method method : methods) {
            String mn = method.getName();
            if (!mn.startsWith("set")) {
                continue;
            }

            try {
                String tmp = mn.substring(4);
                String first = mn.substring(3, 4);

                String key = first.toLowerCase() + tmp;
                String property = p.getProperty(key);
                if (property == null) {
                    continue;
                }

                Class<?>[] pt = method.getParameterTypes();
                if (pt.length <= 0) {
                    continue;
                }

                String cn = pt[0].getSimpleName();
                Object arg = getArg(cn, property);
                if (arg == null) {
                    continue;
                }

                method.invoke(object, arg);
            } catch (Throwable ignored) {
            }
        }
    }

    private static Object getArg(String cn, String property) {
        Object arg;
        switch (cn) {
            case "int":
            case "Integer":
                arg = Integer.parseInt(property);
                break;
            case "long":
            case "Long":
                arg = Long.parseLong(property);
                break;
            case "double":
            case "Double":
                arg = Double.parseDouble(property);
                break;
            case "boolean":
            case "Boolean":
                arg = Boolean.parseBoolean(property);
                break;
            case "float":
            case "Float":
                arg = Float.parseFloat(property);
                break;
            case "String":
                property = property.trim();
                arg = property;
                break;
            default:
                return null;
        }

        return arg;
    }

    public static boolean isPropertiesEqual(final Properties p1, final Properties p2) {
        return p1.equals(p2);
    }

    public static boolean isPropertyValid(Properties props, String key, Predicate<String> validator) {
        return validator.test(props.getProperty(key));
    }

    public static ToStringBuilder toStringBuilder(Object o) {
        return new ToStringBuilder(o);
    }

    public static CompareToBuilder compareToBuilder() {
        return new CompareToBuilder();
    }

    public static EqualsBuilder equalsBuilder() {
        return new EqualsBuilder();
    }

    public static int hashCode(Object... objects) {
        return Arrays.hashCode(objects);
    }

    public static HashCodeBuilder hashCodeBuilder() {
        return new HashCodeBuilder();
    }

    public static HashCodeBuilder hashCodeBuilder( int initialOddNumber, int multiplierOddNumber) {
        return new HashCodeBuilder(initialOddNumber, multiplierOddNumber);
    }

    // ---------- spring-beans thin wrappers: BeanUtils ----------
    public static PropertyDescriptor[] getPropertyDescriptors(Class<?> clazz) {
        return BeanUtils.getPropertyDescriptors(clazz);
    }

    public static PropertyDescriptor getPropertyDescriptor(Class<?> clazz, String propertyName) {
        return BeanUtils.getPropertyDescriptor(clazz, propertyName);
    }

    public static Class<?> findPropertyType(String propertyName, Class<?>... propertyClasses) {
        return BeanUtils.findPropertyType(propertyName, propertyClasses);
    }

    public static boolean isSimpleProperty(Class<?> clazz) {
        return BeanUtils.isSimpleProperty(clazz);
    }

    public static boolean isSimpleValueType(Class<?> clazz) {
        return BeanUtils.isSimpleValueType(clazz);
    }

    public static void copyProperties(@NonNull Object source, @NonNull Object target) {
        BeanUtils.copyProperties(source, target);
    }

    /**
     * Copies properties as {@link #copyProperties(Object, Object)}, restricted to the
     * properties declared by {@code editable} or its superclasses.
     *
     * @param editable the class (or interface) to restrict property setting to, null for no restriction
     */
    public static void copyProperties(@NonNull Object source, @NonNull Object target, Class<?> editable) {
        BeanUtils.copyProperties(source, target, editable);
    }

    /**
     * Copies properties as {@link #copyProperties(Object, Object)}, leaving the named properties untouched.
     *
     * @param ignoreProperties property names to ignore, null or empty for none
     */
    public static void copyProperties(@NonNull Object source, @NonNull Object target, String... ignoreProperties) {
        BeanUtils.copyProperties(source, target, ignoreProperties);
    }
}
