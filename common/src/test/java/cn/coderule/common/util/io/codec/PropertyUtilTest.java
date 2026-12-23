package cn.coderule.common.util.io.codec;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Properties;
import lombok.Data;
import org.junit.jupiter.api.Test;

public class PropertyUtilTest {

    @Test
    public void toStringWritesKeyValueLines() {
        Properties properties = twoKeys();

        String text = PropertyUtil.toString(properties);

        assertTrue(text.contains("name=wolf\n"), text);
        assertTrue(text.contains("port=8080\n"), text);
        assertEquals("name=wolf\nport=8080\n", PropertyUtil.toString(properties, true),
            "the sorted variant orders the keys");
    }

    @Test
    public void toPropertiesParsesPropertiesText() {
        Properties properties = PropertyUtil.toProperties("app.name=wolf\n# a comment\nserver.port=8080\n");

        assertNotNull(properties);
        assertEquals("wolf", properties.getProperty("app.name"));
        assertEquals("8080", properties.getProperty("server.port"));
        assertEquals(2, properties.size(), "comment lines are not entries");
    }

    @Test
    public void toPropertiesReturnsNullWhenTheTextCannotBeParsed() {
        assertNull(PropertyUtil.toProperties("k=\\uZZ12"), "a malformed unicode escape fails the load");
    }

    @Test
    public void toPropertiesWalksFieldsIncludingTheSuperclassOnes() {
        Properties properties = PropertyUtil.toProperties(new Sample());

        assertEquals("wolf", properties.getProperty("name"));
        assertEquals("2.5", properties.getProperty("ratio"));
        assertEquals("inherited", properties.getProperty("parentField"), "superclass fields are walked");
        assertEquals("0", properties.getProperty("port"), "primitive defaults come out as their string value");
        assertEquals("false", properties.getProperty("enabled"));
        assertFalse(properties.containsKey("price"), "null fields are skipped");
        assertFalse(properties.containsKey("parentId"), "null fields are skipped");
        assertFalse(properties.containsKey("KIND"), "static fields are skipped");
    }

    @Test
    public void toObjectFillsTypedSetters() {
        Properties properties = PropertyUtil.toProperties(
            "name=typed\nport=8080\nenabled=true\nratio=9.9\nweight=1.5\nparentId=99\n");
        Sample sample = new Sample();

        PropertyUtil.toObject(properties, sample);

        assertEquals("typed", sample.getName());
        assertEquals(8080, sample.getPort());
        assertTrue(sample.isEnabled());
        assertEquals(9.9, sample.getRatio(), 1e-9);
        assertEquals(1.5f, sample.getWeight(), 1e-6f);
        assertEquals(99L, sample.getParentId());
    }

    @Test
    public void toObjectKeepsDefaultsForValuesItCannotConvert() {
        Sample sample = new Sample();
        Properties properties = PropertyUtil.toProperties("port=not-a-number\nprice=1.23\nunknownKey=x\n");

        PropertyUtil.toObject(properties, sample);

        assertEquals(0, sample.getPort(), "a bad value is swallowed and the field keeps its default");
        assertNull(sample.getPrice(), "a type without a converter is left alone");
        assertNull(sample.getParentId(), "unknown keys do nothing");
    }

    @Test
    public void isPropertiesEqualComparesContents() {
        assertTrue(PropertyUtil.isPropertiesEqual(twoKeys(), twoKeys()));
        assertFalse(PropertyUtil.isPropertiesEqual(twoKeys(), PropertyUtil.toProperties("name=wolf\n")));
    }

    @Test
    public void isPropertyValidAppliesTheValidator() {
        Properties properties = PropertyUtil.toProperties("port=8080\n");

        assertTrue(PropertyUtil.isPropertyValid(properties, "port", v -> v != null && v.matches("\\d+")));
        assertFalse(PropertyUtil.isPropertyValid(properties, "port", v -> v != null && v.matches("[a-z]+")));
        assertFalse(PropertyUtil.isPropertyValid(properties, "missing", v -> v != null), "a missing key yields null");
    }

    private static Properties twoKeys() {
        Properties properties = new Properties();
        properties.setProperty("name", "wolf");
        properties.setProperty("port", "8080");
        return properties;
    }

    @Data
    public static class BaseSample {
        private String parentField = "inherited";
    }

    @Data
    public static class Sample extends BaseSample {
        private String name = "wolf";
        private int port;
        private boolean enabled;
        private Double ratio = 2.5;
        private float weight;
        private Long parentId;
        private java.math.BigDecimal price;
        private static final String KIND = "static";
    }
}
