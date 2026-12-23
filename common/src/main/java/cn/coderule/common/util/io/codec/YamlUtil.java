package cn.coderule.common.util.io.codec;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.nodes.Tag;

public class YamlUtil {

    public static <T> T loadResource(String fileName, Class<T> clazz) throws IOException {
        ClassLoader classLoader = clazz.getClassLoader();

        try (InputStream inputStream = classLoader.getResourceAsStream(fileName)) {
            if (inputStream == null) {
                throw new FileNotFoundException(fileName);
            }

            Yaml yaml = new Yaml();
            return yaml.loadAs(inputStream, clazz);
        }
    }

    public static <T> T load(String fileName, Class<T> clazz) throws IOException {
        try (InputStream is = Files.newInputStream(Path.of(fileName))) {
            Yaml yaml = new Yaml();
            return yaml.loadAs(is, clazz);
        }
    }

    /** the stream is left to the caller */
    public static <T> T load(InputStream in, Class<T> clazz) {
        Yaml yaml = new Yaml();
        return yaml.loadAs(in, clazz);
    }

    /** parses YAML held in a String; load(String, Class) takes the path of a file */
    public static <T> T parse(String content, Class<T> clazz) {
        Yaml yaml = new Yaml();
        return yaml.loadAs(content, clazz);
    }

    /**
     * Writes the object as a plain YAML mapping, read back with {@link #parse(String, Class)}.
     * No class tag is written: the default Yaml refuses global tags when reading, so a tagged
     * document would not load.
     */
    public static String dump(Object object) {
        Yaml yaml = new Yaml();
        return yaml.dumpAs(object, Tag.MAP, DumperOptions.FlowStyle.BLOCK);
    }
}
