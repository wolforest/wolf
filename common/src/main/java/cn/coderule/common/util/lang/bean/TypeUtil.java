package cn.coderule.common.util.lang.bean;

import com.google.common.reflect.TypeToken;
import java.lang.reflect.Method;
import java.lang.reflect.Type;

/**
 * Generic type helpers: resolving type arguments of a class, and the return and parameter
 * types of a method.
 */
public class TypeUtil {

    // ---------- guava thin wrappers: TypeToken ----------
    /** the raw class behind a type, e.g. StringList for the class itself */
    public static Class<?> getClass(Type type) {
        return TypeToken.of(type).getRawType();
    }

    // ---------- JDK ----------
    public static Type getReturnType(Method method) {
        return method.getGenericReturnType();
    }

    public static Type getParamType(Method method, int index) {
        return method.getGenericParameterTypes()[index];
    }

    // ---------- hutool fallback: no guava/commons equivalent for the generic supertype walk ----------
    /** the first type argument, e.g. String for a class extending ArrayList&lt;String&gt; */
    public static Type getTypeArgument(Type type) {
        return cn.hutool.core.util.TypeUtil.getTypeArgument(type);
    }

    public static Type getTypeArgument(Type type, int index) {
        return cn.hutool.core.util.TypeUtil.getTypeArgument(type, index);
    }

    public static Type[] getTypeArguments(Type type) {
        return cn.hutool.core.util.TypeUtil.getTypeArguments(type);
    }
}
