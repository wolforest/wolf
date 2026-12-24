package cn.coderule.common.util.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.util.concurrent.TimeUnit;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class KeyStoreUtilTest {

    private static final char[] PASSWORD = "changeit".toCharArray();

    @Test
    public void readPkcs12FromFileRoundTrips(@TempDir Path dir) throws Exception {
        File file = dir.resolve("keystore.p12").toFile();
        writePkcs12(file);

        KeyStore keyStore = KeyStoreUtil.read(file, KeyStoreUtil.PKCS12, PASSWORD);

        assertEquals("PKCS12", keyStore.getType());
        assertNotNull(keyStore.getKey("test", PASSWORD));
    }

    @Test
    public void readPkcs12FromAStreamRoundTrips(@TempDir Path dir) throws Exception {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        writePkcs12(buffer);

        KeyStore keyStore;
        try (InputStream in = new ByteArrayInputStream(buffer.toByteArray())) {
            keyStore = KeyStoreUtil.readPkcs12(in, PASSWORD);
        }

        assertEquals("PKCS12", keyStore.getType());
    }

    @Test
    public void readJksKeystore(@TempDir Path dir) throws Exception {
        Path jks = dir.resolve("keystore.jks");
        Process keytool = new ProcessBuilder(
            Path.of(System.getProperty("java.home"), "bin", "keytool").toString(),
            "-genkeypair", "-keystore", jks.toString(), "-storetype", "JKS",
            "-storepass", "changeit", "-keypass", "changeit",
            "-alias", "test", "-dname", "CN=test", "-keyalg", "RSA", "-keysize", "1024", "-validity", "1")
            .redirectErrorStream(true)
            .start();
        assumeTrue(keytool.waitFor(30, TimeUnit.SECONDS) && keytool.exitValue() == 0, "keytool is available");

        KeyStore keyStore = KeyStoreUtil.read(jks.toFile(), KeyStoreUtil.JKS, PASSWORD);

        assertEquals("JKS", keyStore.getType());
    }

    @Test
    public void readKeepsTheCallersStreamOpen() throws Exception {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        writePkcs12(buffer);
        TrackedInputStream in = new TrackedInputStream(buffer.toByteArray());

        KeyStoreUtil.read("PKCS12", in, PASSWORD);

        assertFalse(in.closed, "the caller's stream is not closed");
    }

    @Test
    public void wrongPasswordReportsAnIOException(@TempDir Path dir) throws Exception {
        File file = dir.resolve("keystore.p12").toFile();
        writePkcs12(file);

        // a wrong password trips the integrity check inside KeyStore.load, which throws a plain IOException
        IOException e = assertThrows(IOException.class,
            () -> KeyStoreUtil.read(file, KeyStoreUtil.PKCS12, "wrong".toCharArray()));

        assertTrue(e.getMessage() != null && !e.getMessage().isBlank(), e.getMessage());
    }

    @Test
    public void nullArgumentsAreRejected() {
        assertThrows(NullPointerException.class, () -> KeyStoreUtil.read((File) null, "PKCS12", null));
        assertThrows(NullPointerException.class, () -> KeyStoreUtil.read("PKCS12", null, null));
    }

    private static void writePkcs12(File file) throws Exception {
        try (OutputStream os = new FileOutputStream(file)) {
            writePkcs12(os);
        }
    }

    private static void writePkcs12(OutputStream os) throws Exception {
        byte[] secret = new byte[16];
        new SecureRandom().nextBytes(secret);
        KeyStore out = KeyStore.getInstance("PKCS12");
        out.load(null, null);
        out.setKeyEntry("test", new SecretKeySpec(secret, "AES"), PASSWORD, null);
        out.store(os, PASSWORD);
    }

    private static class TrackedInputStream extends ByteArrayInputStream {
        private boolean closed;

        TrackedInputStream(byte[] data) {
            super(data);
        }

        @Override
        public void close() throws IOException {
            closed = true;
            super.close();
        }
    }
}
