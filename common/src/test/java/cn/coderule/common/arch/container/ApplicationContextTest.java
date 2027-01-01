package cn.coderule.common.arch.container;

import cn.coderule.common.lang.exception.lang.ClassNotFoundException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ApplicationContextTest {

    static class Foo {
    }

    static class Bar {
    }

    interface Service {
    }

    static class ServiceImpl implements Service {
    }

    @Test
    public void registerAndGetInDefaultNamespace() {
        ApplicationContext context = new ApplicationContext();
        Foo foo = new Foo();

        context.register(foo);

        assertSame(foo, context.getBean(Foo.class));
    }

    @Test
    public void registerAndGetInNamespace() {
        ApplicationContext context = new ApplicationContext();
        Foo foo = new Foo();

        context.register(foo, "tenant");

        assertSame(foo, context.getBean(Foo.class, "tenant"));
    }

    @Test
    public void registerWithSuperTypeInNamespace() {
        ApplicationContext context = new ApplicationContext();
        ServiceImpl impl = new ServiceImpl();

        context.register(impl, Service.class, "tenant");

        assertSame(impl, context.getBean(Service.class, "tenant"));
    }

    @Test
    public void isolatedBetweenNamespaces() {
        ApplicationContext context = new ApplicationContext();
        context.register(new Foo(), "a");

        assertThrows(ClassNotFoundException.class, () -> context.getBean(Foo.class, "b"));
    }

    @Test
    public void isolatedFromDefaultNamespace() {
        ApplicationContext context = new ApplicationContext();
        context.register(new Foo(), "a");

        assertThrows(ClassNotFoundException.class, () -> context.getBean(Foo.class));
    }

    @Test
    public void returnNullWhenNotFoundIsDisabled() {
        ApplicationContext context = new ApplicationContext().throwOnNotFound(false);

        assertNull(context.getBean(Foo.class));
        assertNull(context.getBean(Foo.class, "tenant"));
    }

    @Test
    public void findBeanReturnsTheRegisteredBean() {
        ApplicationContext context = new ApplicationContext();
        Foo inDefault = new Foo();
        Foo inTenant = new Foo();

        context.register(inDefault);
        context.register(inTenant, "tenant");

        assertSame(inDefault, context.findBean(Foo.class).orElseThrow());
        assertSame(inTenant, context.findBean(Foo.class, "tenant").orElseThrow());
    }

    @Test
    public void findBeanIsEmptyForMissingBeanEvenWhenThrowOnNotFound() {
        ApplicationContext context = new ApplicationContext();
        assertTrue(context.isThrowOnNotFound());

        assertTrue(context.findBean(Foo.class).isEmpty());
        assertTrue(context.findBean(Foo.class, "tenant").isEmpty());
    }

    @Test
    public void findBeanIsUnaffectedByTheThrowOnNotFoundFlag() {
        ApplicationContext context = new ApplicationContext().throwOnNotFound(false);

        assertTrue(context.findBean(Foo.class).isEmpty());
    }

    @Test
    public void findBeanIsEmptyForWrongTypeBean() {
        ApplicationContext context = new ApplicationContext();
        context.register("not a foo", Foo.class);

        assertTrue(context.findBean(Foo.class).isEmpty());
    }

    @Test
    public void findBeanRefusesBlankNamespace() {
        ApplicationContext context = new ApplicationContext();

        assertThrows(IllegalArgumentException.class, () -> context.findBean(Foo.class, (String) null));
        assertThrows(IllegalArgumentException.class, () -> context.findBean(Foo.class, "   "));
    }

    @Test
    public void getBeanListReturnsAllBeansOfTheType() {
        ApplicationContext context = new ApplicationContext();
        Foo first = new Foo();
        Foo second = new Foo();

        context.registerAll(beanMap(Foo.class, first, second));

        List<Foo> beans = context.getBeanList(Foo.class);
        assertEquals(2, beans.size());
        assertTrue(beans.contains(first));
        assertTrue(beans.contains(second));
    }

    @Test
    public void getBeanListInNamespace() {
        ApplicationContext context = new ApplicationContext();
        Foo inTenant = new Foo();
        context.register(inTenant, "tenant");

        assertEquals(List.of(inTenant), context.getBeanList(Foo.class, "tenant"));
        assertTrue(context.getBeanList(Foo.class).isEmpty(), "the default namespace stays isolated");
    }

    @Test
    public void getBeanListIsEmptyForMissingTypeEvenWhenThrowOnNotFound() {
        ApplicationContext context = new ApplicationContext();
        assertTrue(context.isThrowOnNotFound());

        assertTrue(context.getBeanList(Foo.class).isEmpty());
        assertTrue(context.getBeanList(Foo.class, "tenant").isEmpty());
    }

    @Test
    public void getBeanListSkipsWrongTypeBeans() {
        ApplicationContext context = new ApplicationContext();
        Foo foo = new Foo();

        context.registerAll(beanMap(Foo.class, foo, "not a foo"));

        assertEquals(List.of(foo), context.getBeanList(Foo.class));
    }

    @Test
    public void getBeanListIsUnmodifiable() {
        ApplicationContext context = new ApplicationContext();
        context.register(new Foo());

        List<Foo> beans = context.getBeanList(Foo.class);
        assertThrows(UnsupportedOperationException.class, () -> beans.add(new Foo()));

        context.register(new Bar());
        assertEquals(1, context.getBeanList(Bar.class).size());
    }

    @Test
    public void getBeanListRefusesBlankNamespace() {
        ApplicationContext context = new ApplicationContext();

        assertThrows(IllegalArgumentException.class, () -> context.getBeanList(Foo.class, (String) null));
        assertThrows(IllegalArgumentException.class, () -> context.getBeanList(Foo.class, "   "));
    }

    @Test
    public void mergeMergesWithoutOverwrite() {
        ApplicationContext parent = new ApplicationContext();
        Foo parentFoo = new Foo();
        parent.register(parentFoo);

        ApplicationContext sub = new ApplicationContext();
        Foo subFoo = new Foo();
        sub.register(subFoo);

        parent.merge(sub);

        Set<Object> beans = parent.getBeanMap().get(Foo.class.getName());
        assertEquals(2, beans.size());
        assertTrue(beans.contains(parentFoo));
        assertTrue(beans.contains(subFoo));
    }

    @Test
    public void mergeIntoNamespace() {
        ApplicationContext sub = new ApplicationContext();
        Foo subFoo = new Foo();
        sub.register(subFoo);

        ApplicationContext parent = new ApplicationContext();
        parent.merge(sub, "tenant");

        assertSame(subFoo, parent.getBean(Foo.class, "tenant"));
        assertThrows(ClassNotFoundException.class, () -> parent.getBean(Foo.class));
    }

    @Test
    public void registerWithSuperTypeInDefaultNamespace() {
        ApplicationContext context = new ApplicationContext();
        ServiceImpl impl = new ServiceImpl();

        context.register(impl, Service.class);

        assertSame(impl, context.getBean(Service.class));
    }

    @Test
    public void throwOnNotFoundByDefault() {
        ApplicationContext context = new ApplicationContext();

        assertTrue(context.isThrowOnNotFound());
        assertThrows(ClassNotFoundException.class, () -> context.getBean(Foo.class));
    }

    @Test
    public void wrongTypeBeanThrowsClassNotFound() {
        ApplicationContext context = new ApplicationContext();
        context.register("not a foo", Foo.class);

        assertThrows(ClassNotFoundException.class, () -> context.getBean(Foo.class));
    }

    @Test
    public void wrongTypeBeanReturnsNullWhenNotFoundIsDisabled() {
        ApplicationContext context = new ApplicationContext().throwOnNotFound(false);
        context.register("not a foo", Foo.class);

        assertNull(context.getBean(Foo.class));
    }

    @Test
    public void registerAllIntoDefaultNamespace() {
        ApplicationContext context = new ApplicationContext();
        Foo foo = new Foo();

        context.registerAll(beanMap(Foo.class, foo));

        assertSame(foo, context.getBean(Foo.class));
    }

    @Test
    public void registerAllIntoNamespace() {
        ApplicationContext context = new ApplicationContext();
        Foo foo = new Foo();

        context.registerAll(beanMap(Foo.class, foo), "tenant");

        assertSame(foo, context.getBean(Foo.class, "tenant"));
        assertThrows(ClassNotFoundException.class, () -> context.getBean(Foo.class));
    }

    @Test
    public void registerAllReplacesBeansOfSameClass() {
        ApplicationContext context = new ApplicationContext();
        context.register(new Foo());

        Foo replaced = new Foo();
        context.registerAll(beanMap(Foo.class, replaced));

        Set<Object> beans = context.getBeanMap().get(Foo.class.getName());
        assertEquals(1, beans.size());
        assertTrue(beans.contains(replaced));
    }

    @Test
    public void mergeEmptySubContextIsNoop() {
        ApplicationContext parent = new ApplicationContext();
        Foo foo = new Foo();
        parent.register(foo);

        parent.merge(new ApplicationContext());

        assertSame(foo, parent.getBean(Foo.class));
    }

    @Test
    public void blankNamespaceIsRejected() {
        ApplicationContext context = new ApplicationContext();
        Foo foo = new Foo();

        assertThrows(IllegalArgumentException.class, () -> context.register(foo, (String) null));
        assertThrows(IllegalArgumentException.class, () -> context.register(foo, ""));
        assertThrows(IllegalArgumentException.class, () -> context.register(foo, "   "));
        assertThrows(IllegalArgumentException.class, () -> context.getBean(Foo.class, (String) null));
        assertThrows(IllegalArgumentException.class, () -> context.getBean(Foo.class, "   "));
    }

    @Test
    public void namespaceIsTrimmed() {
        ApplicationContext context = new ApplicationContext();
        Foo foo = new Foo();

        context.register(foo, "  tenant  ");

        assertSame(foo, context.getBean(Foo.class, "tenant"));
    }

    private static Map<String, Set<Object>> beanMap(Class<?> clazz, Object... beans) {
        Map<String, Set<Object>> map = new HashMap<>();
        map.put(clazz.getName(), new HashSet<>(Arrays.asList(beans)));
        return map;
    }

}
