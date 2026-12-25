package cn.coderule.common.util.lang.bean;

import lombok.Data;
import lombok.EqualsAndHashCode;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * com.wolf.common.util.lang
 *
 * @author Wingle
 * @since 2020/2/14 5:47 下午
 **/
public class BeanUtilTest {

    @Test
    @SuppressWarnings("all")
    public void testEquals() {
        assertTrue(BeanUtil.equals(Integer.valueOf(1), 1), "ObjectUtil.equals fail");
        assertTrue(BeanUtil.equals(Long.valueOf(1), 1L), "ObjectUtil.equals fail");
        assertTrue(BeanUtil.equals(Double.valueOf(1.0), 1.0), "ObjectUtil.equals fail");
    }

    @Test
    public void testEquals1() {
    }

    @Test
    public void inArray() {
    }

    @Test
    public void isEmpty() {
    }

    @Test
    public void testCopyProperties() {
        Obj source = new Obj();
        source.setName("wingle");
        source.setAge(18);

        Obj target = new Obj();
        BeanUtil.copyProperties(source, target);

        assertEquals("wingle", target.getName(), "BeanUtil.copyProperties fail");
        assertEquals(18, target.getAge(), "BeanUtil.copyProperties fail");
    }

    @Test
    public void copyPropertiesCopiesNulls() {
        Obj source = new Obj();
        Obj target = new Obj();
        target.setName("name");
        target.setAge(1);

        // same as Spring BeanUtils: a null source property overwrites the target
        BeanUtil.copyProperties(source, target);
        assertNull(target.getName(), "BeanUtil.copyProperties fail");
        assertNull(target.getAge(), "BeanUtil.copyProperties fail");

        // skipping nulls is still one call away
        Obj kept = new Obj();
        kept.setName("name");
        kept.setAge(1);

        BeanUtil.copyProperties(source, kept, BeanUtil.getNullPropertyNames(source));
        assertEquals("name", kept.getName(), "BeanUtil.copyProperties fail");
        assertEquals(1, kept.getAge(), "BeanUtil.copyProperties fail");
    }

    @Test
    public void copyPropertiesIgnoreProperties() {
        Obj source = new Obj();
        source.setName("wingle");
        source.setAge(18);

        Obj target = new Obj();
        target.setName("name");
        target.setAge(1);

        BeanUtil.copyProperties(source, target, "age");
        assertEquals("wingle", target.getName(), "BeanUtil.copyProperties fail");
        assertEquals(1, target.getAge(), "BeanUtil.copyProperties fail");

        BeanUtil.copyProperties(source, target, "name", "age");
        assertEquals("wingle", target.getName(), "BeanUtil.copyProperties fail");
        assertEquals(1, target.getAge(), "BeanUtil.copyProperties fail");
    }

    @Test
    public void copyPropertiesEditable() {
        Child source = new Child();
        source.setName("wingle");
        source.setAge(18);

        Child target = new Child();
        target.setName("name");
        target.setAge(1);

        // only the properties declared by Parent are copied
        BeanUtil.copyProperties(source, target, Parent.class);
        assertEquals("wingle", target.getName(), "BeanUtil.copyProperties fail");
        assertEquals(1, target.getAge(), "BeanUtil.copyProperties fail");

        // a source property the target cannot receive is skipped silently
        Parent parent = new Parent();
        parent.setName("name");
        BeanUtil.copyProperties(source, parent);
        assertEquals("wingle", parent.getName(), "BeanUtil.copyProperties fail");
    }

    @Test
    public void copyPropertiesRejectsNullBeans() {
        Obj bean = new Obj();

        assertThrows(NullPointerException.class, () -> BeanUtil.copyProperties(null, bean));
        assertThrows(NullPointerException.class, () -> BeanUtil.copyProperties(bean, null));
    }

    @Test
    public void toMap() {
    }

    @Test
    public void toBean() {
    }

    @Test
    public void testEquals2() {
    }

    @Test
    public void newInstance() {
    }

    @Test
    public void isSimpleObject() {
    }

    @Test
    public void nullToBlank() {
    }

    @Test
    public void trim() {
    }

    @Test
    public void testToString() {
    }

    @Data
    static class Obj {
        private String name;
        private Integer age;
    }

    @Data
    static class Parent {
        private String name;
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    static class Child extends Parent {
        private Integer age;
    }

    @Test
    public void commonsWrappers() {
        assertTrue(BeanUtil.getPropertyDescriptors(String.class).length > 0);
        assertNotNull(BeanUtil.getPropertyDescriptor(String.class, "class"));
        assertEquals(int.class, BeanUtil.findPropertyType("length", StringBuilder.class));

        assertTrue(BeanUtil.isSimpleProperty(String.class));
        assertTrue(BeanUtil.isSimpleValueType(Integer.class));
        assertFalse(BeanUtil.isSimpleValueType(java.util.HashMap.class));
    }

    @Test
    public void equalsIsObjectsEquals() {
        assertTrue(BeanUtil.equals(null, null));
        assertFalse(BeanUtil.equals(null, "a"));
        assertFalse(BeanUtil.equals("a", null));
        assertTrue(BeanUtil.equals("a", "a"));
        assertFalse(BeanUtil.equals("a", "b"));

        // identity wins even when equals says otherwise
        Object same = new Object() {
            @Override
            public boolean equals(Object o) {
                return false;
            }

            @Override
            public int hashCode() {
                return 1;
            }
        };
        assertTrue(BeanUtil.equals(same, same));
    }

    @Test
    public void toMapIncludesInheritedFields() {
        Child child = new Child();
        child.setName("n");
        child.setAge(7);

        Map<String, Object> map = BeanUtil.toMap(child);

        assertEquals("n", map.get("name"), "inherited field missing in toMap");
        assertEquals(7, map.get("age"));
    }

    @Test
    public void getPropertyNamesIncludesInheritedFields() {
        java.util.List<String> names = BeanUtil.getPropertyNames(Child.class);

        assertTrue(names.contains("age"));
        assertTrue(names.contains("name"), "inherited field missing in getPropertyNames");
    }

    @Test
    public void objectUtilsWrappers() {
        assertEquals("d", BeanUtil.defaultIfNull(null, "d"));
        assertEquals("a", BeanUtil.defaultIfNull("a", "d"));
        assertEquals("a", BeanUtil.firstNonNull(null, "a", "b"));
        assertNull(BeanUtil.firstNonNull(null, null));
        assertEquals("f", BeanUtil.getIfNull(null, "f"));
        assertEquals("a", BeanUtil.getIfNull("a", "f"));
        assertEquals("s", BeanUtil.getIfNull(null, () -> "s"));

        assertTrue(BeanUtil.allNull(null, null));
        assertFalse(BeanUtil.allNull(null, "x"));
        assertFalse(BeanUtil.anyNull("x", "y"));
        assertTrue(BeanUtil.anyNotNull("x", null));
        assertTrue(BeanUtil.allNotNull("x", "y"));
        assertFalse(BeanUtil.allNotNull("x", null));

        assertEquals(0, BeanUtil.compare("a", "a"));
        assertTrue(BeanUtil.compare("a", "b") < 0);
        assertEquals(1, BeanUtil.compare("a", null));
        assertEquals(-1, BeanUtil.compare(null, "a"));
        assertEquals(-1, BeanUtil.compare("a", null, true));
    }

    @Test
    public void toBeanConvertsAMapIntoABean() {
        java.util.Map<String, Object> map = new java.util.HashMap<>();
        map.put("id", 7);
        map.put("name", "wolf");

        Item item = BeanUtil.toBean(map, Item.class);

        assertEquals(7, item.getId());
        assertEquals("wolf", item.getName());
        assertNull(BeanUtil.toBean(null, Item.class), "null source stays null");
    }

    @Test
    public void mapToBeanFailsOrSkipsOnBadValuesDependingOnIgnoreError() {
        java.util.Map<String, Object> map = new java.util.HashMap<>();
        map.put("id", "not-a-number");
        map.put("name", "wolf");

        assertThrows(NumberFormatException.class, () -> BeanUtil.mapToBean(map, Item.class, false),
            "without ignoreError the conversion failure propagates");

        Item lenient = BeanUtil.mapToBean(map, Item.class, true);
        assertNull(lenient.getId(), "with ignoreError the bad value is skipped");
        assertEquals("wolf", lenient.getName(), "the good values still come across");
    }

    @Test
    public void copyToListBuildsTargetBeans() {
        java.util.Map<String, Object> first = new java.util.HashMap<>();
        first.put("id", 1);
        first.put("name", "a");
        java.util.Map<String, Object> second = new java.util.HashMap<>();
        second.put("id", 2);
        second.put("name", "b");

        java.util.List<Item> items = BeanUtil.copyToList(java.util.List.of(first, second), Item.class);

        assertEquals(2, items.size());
        assertEquals("a", items.get(0).getName());
        assertEquals(2, items.get(1).getId());
    }

    @lombok.Data
    public static class Item {
        private Integer id;
        private String name;
    }
}
