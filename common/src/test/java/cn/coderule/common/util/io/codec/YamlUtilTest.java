package cn.coderule.common.util.io.codec;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.Data;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * for junit test
 */
public class YamlUtilTest {

    private static final String YAML_CONTENT = "name: wolf\n"
            + "version: 1.0.0\n"
            + "enabled: true\n"
            + "tags:\n"
            + "  - java\n"
            + "  - yaml\n"
            + "server:\n"
            + "  host: 127.0.0.1\n"
            + "  port: 8080\n";

    @Test
    public void loadResource_should_map_resource_yaml_to_object() throws IOException {
        YamlSample sample = YamlUtil.loadResource("yaml_util_test.yaml", YamlSample.class);

        assertNotNull(sample, "YamlUtil.loadResource should not return null");
        assertEquals("wolf", sample.getName(), "YamlUtil.loadResource failed to map name");
        assertEquals("1.0.0", sample.getVersion(), "YamlUtil.loadResource failed to map version");
        assertTrue(sample.isEnabled(), "YamlUtil.loadResource failed to map enabled");
        assertEquals(List.of("java", "yaml"), sample.getTags(), "YamlUtil.loadResource failed to map tags");
        assertNotNull(sample.getServer(), "YamlUtil.loadResource failed to map server");
        assertEquals("127.0.0.1", sample.getServer().getHost(), "YamlUtil.loadResource failed to map server.host");
        assertEquals(8080, sample.getServer().getPort(), "YamlUtil.loadResource failed to map server.port");
    }

    @Test
    public void loadResource_should_throw_when_resource_not_found() {
        assertThrows(FileNotFoundException.class,
                () -> YamlUtil.loadResource("not_exists.yaml", YamlSample.class));
    }

    @Test
    public void load_should_map_file_yaml_to_object() throws IOException {
        Path file = Files.createTempFile("yaml_util_test", ".yaml");
        try {
            Files.writeString(file, YAML_CONTENT);

            YamlSample sample = YamlUtil.load(file.toString(), YamlSample.class);

            assertNotNull(sample, "YamlUtil.load should not return null");
            assertEquals("wolf", sample.getName(), "YamlUtil.load failed to map name");
            assertEquals(8080, sample.getServer().getPort(), "YamlUtil.load failed to map server.port");
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @Test
    public void load_should_throw_when_file_not_found() {
        assertThrows(IOException.class,
                () -> YamlUtil.load("/not/exists/yaml_util_test.yaml", YamlSample.class));
    }

    @Test
    public void parse_should_map_yaml_text_to_object() {
        YamlSample sample = YamlUtil.parse(YAML_CONTENT, YamlSample.class);

        assertNotNull(sample, "YamlUtil.parse should not return null");
        assertEquals("wolf", sample.getName(), "YamlUtil.parse failed to map name");
        assertEquals(List.of("java", "yaml"), sample.getTags(), "YamlUtil.parse failed to map tags");
        assertEquals(8080, sample.getServer().getPort(), "YamlUtil.parse failed to map server.port");
    }

    @Test
    public void load_should_map_a_stream_and_leave_it_to_the_caller() {
        CloseTrackingInputStream in = new CloseTrackingInputStream(YAML_CONTENT);

        YamlSample sample = YamlUtil.load(in, YamlSample.class);

        assertEquals("wolf", sample.getName(), "YamlUtil.load failed to map a stream");
        assertFalse(in.closed, "a stream handed in is not closed");
    }

    @Test
    public void dump_and_parse_should_round_trip() {
        YamlSample sample = new YamlSample();
        sample.setName("wolf");
        sample.setVersion("1.0.0");
        sample.setEnabled(true);
        sample.setTags(List.of("java", "yaml"));
        Server server = new Server();
        server.setHost("127.0.0.1");
        server.setPort(8080);
        sample.setServer(server);

        String yaml = YamlUtil.dump(sample);

        assertTrue(yaml.contains("name: wolf"), yaml);
        assertFalse(yaml.contains("!!"), "no class tags: the default Yaml refuses them when reading, " + yaml);
        assertEquals(sample, YamlUtil.parse(yaml, YamlSample.class), "YamlUtil.dump and parse are inverse");
    }

    @Test
    public void parse_should_report_malformed_yaml() {
        assertThrows(org.yaml.snakeyaml.error.YAMLException.class,
                () -> YamlUtil.parse("name: [unclosed", YamlSample.class));
    }

    private static class CloseTrackingInputStream extends java.io.ByteArrayInputStream {
        private boolean closed;

        CloseTrackingInputStream(String content) {
            super(content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }

        @Override
        public void close() throws IOException {
            closed = true;
            super.close();
        }
    }

    @Data
    public static class YamlSample {
        private String name;
        private String version;
        private boolean enabled;
        private List<String> tags;
        private Server server;
    }

    @Data
    public static class Server {
        private String host;
        private int port;
    }
}
