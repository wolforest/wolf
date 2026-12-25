package cn.coderule.common.util.lang.bean;

import cn.coderule.common.lang.exception.lang.ClassNotFoundException;
import cn.coderule.common.lang.type.Pair;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ClassUtilTest {

    @Test
    public void classLoadersAreAvailable() {
        assertNotNull(ClassUtil.getClassLoader());
        assertNotNull(ClassUtil.getContextClassLoader());
    }

    @Test
    public void classNames() {
        assertEquals("java.lang.Object", ClassUtil.getClassName(new Object()));
        assertEquals("Object", ClassUtil.getSimpleName(new Object()));
        assertNull(ClassUtil.getClassName(null));
        assertNull(ClassUtil.getSimpleName(null));
    }

    @Test
    public void loadClassResolvesAndRefuses() {
        assertEquals(String.class, ClassUtil.loadClass("java.lang.String"));
        assertThrows(ClassNotFoundException.class, () -> ClassUtil.loadClass("no.such.Klass"));
    }

    @Test
    public void isPresentAndAssignable() {
        assertTrue(ClassUtil.isPresent("java.lang.String"));
        assertFalse(ClassUtil.isPresent("no.such.Klass"));

        assertTrue(ClassUtil.isAssignable(String.class, Object.class));
        assertTrue(ClassUtil.isAssignable(String.class, String.class));
        assertFalse(ClassUtil.isAssignable(Object.class, String.class));
    }

    @Test
    public void scanPackageFindsTheTypes() {
        Set<Class<?>> classes = ClassUtil.scanPackage("cn.coderule.common.lang.type");
        assertTrue(classes.contains(Pair.class), "the scan should find the types of the package");
    }
}
