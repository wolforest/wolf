package cn.coderule.common.util.lang.bean;

import cn.coderule.common.lang.exception.SystemException;
import cn.coderule.common.lang.exception.lang.ClassNotFoundException;
import com.google.common.reflect.ClassPath;
import java.io.IOException;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.commons.lang3.ClassUtils;

/**
 * Class introspection helpers: classloader access, class loading and package scanning.
 */
public class ClassUtil {

    // ---------- JDK ----------
    public static ClassLoader getContextClassLoader() {
        return Thread.currentThread().getContextClassLoader();
    }

    /** the context classloader, falling back to the one that loaded this class */
    public static ClassLoader getClassLoader() {
        ClassLoader loader = getContextClassLoader();
        return loader != null ? loader : ClassUtil.class.getClassLoader();
    }

    /** the fully qualified class name, null when obj is null */
    public static String getClassName(Object obj) {
        return obj == null ? null : obj.getClass().getName();
    }

    /** the simple class name, null when obj is null */
    public static String getSimpleName(Object obj) {
        return obj == null ? null : obj.getClass().getSimpleName();
    }

    // ---------- guava thin wrappers: ClassPath ----------
    /** every top level class under the package, subpackages included; an expensive call, cache the result */
    public static Set<Class<?>> scanPackage(String packageName) {
        try {
            return ClassPath.from(getClassLoader()).getTopLevelClassesRecursive(packageName).stream()
                .map(ClassPath.ClassInfo::load)
                .collect(Collectors.toSet());
        } catch (IOException e) {
            throw new SystemException("scan package failed: " + packageName, e);
        }
    }

    // ---------- commons-lang3 thin wrappers: ClassUtils ----------
    /** loads and initializes the class; a missing class surfaces as the wolf ClassNotFoundException */
    public static Class<?> loadClass(String className) {
        try {
            return ClassUtils.getClass(className);
        } catch (java.lang.ClassNotFoundException e) {
            throw new ClassNotFoundException(className, e);
        }
    }

    /** whether the class is on the classpath; loading it here does not initialize it */
    public static boolean isPresent(String className) {
        try {
            ClassUtils.getClass(className, false);
            return true;
        } catch (java.lang.ClassNotFoundException e) {
            return false;
        }
    }

    /** whether cls can be assigned to toClass: cls is toClass itself or a subtype of it */
    public static boolean isAssignable(Class<?> cls, Class<?> toClass) {
        return ClassUtils.isAssignable(cls, toClass);
    }
}
