package cn.coderule.common.util.security;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.util.Objects;

/**
 * Keystore loading helpers. The type is {@link #JKS} or {@link #PKCS12};
 * {@link KeyStore#getDefaultType()} is PKCS12 on current JDKs.
 */
public class KeyStoreUtil {
    public static final String JKS = "JKS";
    public static final String PKCS12 = "PKCS12";

    public static KeyStore readJks(InputStream in, char[] password) throws IOException {
        return read(JKS, in, password);
    }

    public static KeyStore readPkcs12(InputStream in, char[] password) throws IOException {
        return read(PKCS12, in, password);
    }

    /** the file's stream is opened and closed here */
    public static KeyStore read(File file, String type, char[] password) throws IOException {
        Objects.requireNonNull(file, "file");

        try (InputStream in = new FileInputStream(file)) {
            return read(type, in, password);
        }
    }

    /** the caller's stream is not closed */
    public static KeyStore read(String type, InputStream in, char[] password) throws IOException {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(in, "in");

        try {
            KeyStore keyStore = KeyStore.getInstance(type);
            keyStore.load(in, password);
            return keyStore;
        } catch (IOException e) {
            throw e;
        } catch (GeneralSecurityException e) {
            throw new IOException("load " + type + " keystore failed: " + e.getMessage(), e);
        }
    }
}
