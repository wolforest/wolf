package cn.coderule.common.util.lang.bean;

import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.builder.CompareToBuilder;
import org.apache.commons.lang3.builder.EqualsBuilder;
import org.apache.commons.lang3.builder.HashCodeBuilder;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.BeanWrapper;
import org.springframework.beans.BeanWrapperImpl;
import cn.coderule.common.lang.exception.lang.NullPointerException;

import java.beans.FeatureDescriptor;
import java.beans.PropertyDescriptor;
import java.lang.reflect.Field;
import java.lang.reflect.InaccessibleObjectException;
import java.util.*;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.apache.commons.lang3.reflect.FieldUtils;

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
        List<Field> fieldList = FieldUtils.getAllFieldsList(clazz);

        try {
            for (Field field : fieldList) {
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
        List<Field> fieldList = FieldUtils.getAllFieldsList(object.getClass());

        try {
            for (Field field : fieldList) {
                field.setAccessible(true);
                map.put(field.getName(), field.get(object));
            }
        } catch (IllegalAccessException | InaccessibleObjectException e) {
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

    // ---------- commons-lang3 thin wrappers: ObjectUtils ----------
    public static <T> T defaultIfNull(T object, T defaultValue) {
        return ObjectUtils.defaultIfNull(object, defaultValue);
    }

    public static <T> T firstNonNull(T... values) {
        return ObjectUtils.firstNonNull(values);
    }

    public static <T> T getIfNull(T object, T defaultValue) {
        return ObjectUtils.getIfNull(object, defaultValue);
    }

    public static <T> T getIfNull(T object, Supplier<T> defaultSupplier) {
        return ObjectUtils.getIfNull(object, defaultSupplier);
    }

    public static boolean allNull(Object... values) {
        return ObjectUtils.allNull(values);
    }

    public static boolean anyNull(Object... values) {
        return ObjectUtils.anyNull(values);
    }

    public static boolean allNotNull(Object... values) {
        return ObjectUtils.allNotNull(values);
    }

    public static boolean anyNotNull(Object... values) {
        return ObjectUtils.anyNotNull(values);
    }

    public static <T extends Comparable<? super T>> int compare(T c1, T c2) {
        return ObjectUtils.compare(c1, c2);
    }

    public static <T extends Comparable<? super T>> int compare(T c1, T c2, boolean nullGreater) {
        return ObjectUtils.compare(c1, c2, nullGreater);
    }

    // ---------- hutool thin wrappers: cn.hutool.core.bean.BeanUtil (conversion) ----------
    /** map→bean or bean→bean copy; null source returns null */
    public static <T> T toBean(Object source, Class<T> clazz) {
        return cn.hutool.core.bean.BeanUtil.toBean(source, clazz);
    }

    /** when isIgnoreError is true, values that fail to convert are skipped; with false the failure propagates */
    public static <T> T mapToBean(Map<?, ?> map, Class<T> beanClass, boolean isIgnoreError) {
        return cn.hutool.core.bean.BeanUtil.mapToBean(map, beanClass, isIgnoreError);
    }

    public static <T> T mapToBean(Map<?, ?> map, Class<T> beanClass) {
        return mapToBean(map, beanClass, false);
    }

    /** copies matching properties of every element into a new instance of targetClass */
    public static <T> List<T> copyToList(Collection<?> source, Class<T> targetClass) {
        return cn.hutool.core.bean.BeanUtil.copyToList(source, targetClass);
    }
}
