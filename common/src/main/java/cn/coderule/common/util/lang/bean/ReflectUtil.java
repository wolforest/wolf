package cn.coderule.common.util.lang.bean;

import cn.coderule.common.lang.exception.SystemException;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import org.apache.commons.lang3.reflect.ConstructorUtils;
import org.apache.commons.lang3.reflect.FieldUtils;
import org.apache.commons.lang3.reflect.MethodUtils;

/**
 * Reflection helpers: instantiation, field access and method invocation, private members
 * included. Failures surface as the wolf SystemException carrying the reflective cause.
 */
public class ReflectUtil {

    // ---------- commons-lang3 thin wrappers: ConstructorUtils / FieldUtils / MethodUtils ----------
    public static <T> T newInstance(Class<T> clazz) {
        try {
            return ConstructorUtils.invokeConstructor(clazz);
        } catch (ReflectiveOperationException e) {
            throw wrap(e);
        }
    }

    /** the constructor is picked by the argument types */
    public static <T> T newInstance(Class<T> clazz, Object... args) {
        try {
            return ConstructorUtils.invokeConstructor(clazz, args);
        } catch (ReflectiveOperationException e) {
            throw wrap(e);
        }
    }

    /** the fields of the class and its superclasses */
    public static Field[] getFields(Class<?> clazz) {
        return FieldUtils.getAllFields(clazz);
    }

    /** null when the class hierarchy holds no such field */
    public static Field getField(Class<?> clazz, String fieldName) {
        return FieldUtils.getField(clazz, fieldName, true);
    }

    public static Object getFieldValue(Object obj, String fieldName) {
        try {
            return FieldUtils.readField(obj, fieldName, true);
        } catch (IllegalAccessException e) {
            throw wrap(e);
        }
    }

    public static void setFieldValue(Object obj, String fieldName, Object value) {
        try {
            FieldUtils.writeField(obj, fieldName, value, true);
        } catch (IllegalAccessException e) {
            throw wrap(e);
        }
    }

    public static Method getMethod(Class<?> clazz, String methodName, Class<?>... paramTypes) {
        return MethodUtils.getMatchingAccessibleMethod(clazz, methodName, paramTypes);
    }

    /** invokes the named method, private ones included */
    public static Object invoke(Object obj, String methodName, Object... args) {
        try {
            return MethodUtils.invokeMethod(obj, true, methodName, args);
        } catch (ReflectiveOperationException e) {
            throw wrap(e);
        }
    }

    // ---------- hutool fallback: no guava/commons equivalent for the full method list ----------
    /** the methods of the class and its superclasses, non-public ones included */
    public static Method[] getMethods(Class<?> clazz) {
        return cn.hutool.core.util.ReflectUtil.getMethods(clazz);
    }

    private static SystemException wrap(ReflectiveOperationException e) {
        Throwable cause = e instanceof InvocationTargetException ite && ite.getCause() != null
            ? ite.getCause()
            : e;
        return new SystemException("reflection failed: " + cause, cause);
    }
}
