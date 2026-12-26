package org.goreecloud.appexplorer.tools;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.CodeSigner;
import java.security.MessageDigest;
import java.security.cert.X509Certificate;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/** Offline host reference probe; not the Android trust engine. */
public final class EntryProbe {
    private static final long MAX_ARCHIVE = 8L * 1024 * 1024;
    private static final int MAX_ENTRY = 1024 * 1024;
    private static final int MAX_ENTRIES = 32;
    private EntryProbe() {}

    static byte[] verify(Path path, String fingerprint) throws Exception {
        if (!fingerprint.matches("[0-9a-fA-F]{64}"))
            throw new SecurityException("Expected an independently obtained SHA-256 certificate pin");
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)
                || Files.size(path) > MAX_ARCHIVE)
            throw new SecurityException("Input is not a bounded regular file");
        byte[] expected = HexFormat.of().parseHex(fingerprint);
        try (JarFile jar = new JarFile(path.toFile(), true)) {
            Set<String> seen = new HashSet<>();
            JarEntry payload = null;
            var entries = jar.entries();
            while (entries.hasMoreElements()) {
                JarEntry e = entries.nextElement();
                String name = e.getName();
                if (!seen.add(name) || seen.size() > MAX_ENTRIES)
                    throw new SecurityException("Duplicate or excessive archive entries");
                if (e.getSize() < 0 || e.getSize() > MAX_ENTRY)
                    throw new SecurityException("Unbounded entry");
                if (name.equals("entry.json") && !e.isDirectory()) payload = e;
                else if (!name.equals("META-INF/") &&
                         !name.matches("META-INF/(MANIFEST\\.MF|[A-Za-z0-9_-]{1,32}\\.(SF|RSA|DSA|EC))"))
                    throw new SecurityException("Unexpected archive member");
            }
            if (payload == null) throw new SecurityException("Missing entry.json");
            // JarFile authenticates the payload only after it has been fully read.
            byte[] bytes;
            try (InputStream in = jar.getInputStream(payload)) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] chunk = new byte[8192];
                for (int n; (n = in.read(chunk)) != -1;) {
                    if (out.size() + n > MAX_ENTRY) throw new SecurityException("Payload limit exceeded");
                    out.write(chunk, 0, n);
                }
                bytes = out.toByteArray();
            }
            if (bytes.length == 0 || bytes.length != payload.getSize())
                throw new SecurityException("Unexpected payload size");
            CodeSigner[] signers = payload.getCodeSigners();
            if (signers == null || signers.length != 1)
                throw new SecurityException("Expected exactly one verified signer");
            var certs = signers[0].getSignerCertPath().getCertificates();
            if (certs.isEmpty() || !(certs.get(0) instanceof X509Certificate leaf))
                throw new SecurityException("Missing signer certificate");
            byte[] actual = MessageDigest.getInstance("SHA-256").digest(leaf.getEncoded());
            if (!MessageDigest.isEqual(expected, actual))
                throw new SecurityException("Repository certificate pin mismatch");
            return bytes;
        }
    }

    public static void main(String[] args) {
        boolean payloadMode = args.length == 3 && args[2].equals("--verified-payload");
        if (args.length != 2 && !payloadMode) {
            System.err.println("Usage: EntryProbe LOCAL_ENTRY_JAR EXPECTED_SHA256_CERT_PIN");
            System.exit(2);
        }
        try {
            byte[] verified = verify(Path.of(args[0]), args[1]);
            if (payloadMode) {
                System.out.write(verified);
                System.out.flush();
                return;
            }
            String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(verified));
            // No untrusted JSON is printed or parsed; receipt is integrity only.
            System.out.println("ENTRY_SIGNATURE_VERIFIED bytes=" + verified.length + " sha256=" + digest);
        } catch (Exception rejected) {
            System.err.println("REJECTED: entry authenticity or input policy failed");
            System.exit(1);
        }
    }
}
