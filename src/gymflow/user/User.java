package gymflow.user;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public abstract class User {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String HASH_VERSION = "pbkdf2-sha256-v1";

    protected final String id;
    protected final String name;
    protected final String email;
    private final String passwordHash;

    protected User(String name, String email, String password) {
        this(UUID.randomUUID().toString(), validateName(name), normalizeEmail(email), hashPassword(password));
    }

    protected User(String id, String name, String email, String passwordHash) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.passwordHash = passwordHash;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public boolean verifyPassword(String rawPassword) {
        if (rawPassword == null) {
            return false;
        }
        String[] parts = passwordHash.split("\\$", -1);
        if (parts.length != 3 || !HASH_VERSION.equals(parts[0])) {
            return false;
        }
        try {
            Base64.Decoder decoder = Base64.getDecoder();
            byte[] salt = decoder.decode(parts[1]);
            byte[] expected = decoder.decode(parts[2]);
            return salt.length == 16 && expected.length == 32
                    && MessageDigest.isEqual(expected, deriveHash(rawPassword, salt));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public static String normalizeEmail(String email) {
        if (email == null) {
            throw new IllegalArgumentException("Email wajib diisi.");
        }
        String normalized = email.strip().toLowerCase(Locale.ROOT);
        if (normalized.length() > 100 || !normalized.matches("[^\\s@]+@[^\\s@]+")) {
            throw new IllegalArgumentException("Format email tidak valid.");
        }
        return normalized;
    }

    private static String validateName(String name) {
        if (name == null || name.isBlank() || name.strip().length() > 100) {
            throw new IllegalArgumentException("Nama harus berisi 1–100 karakter.");
        }
        return name.strip();
    }

    private static String hashPassword(String password) {
        if (password == null || password.isBlank() || password.length() < 8) {
            throw new IllegalArgumentException("Password minimal 8 karakter.");
        }
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        Base64.Encoder encoder = Base64.getEncoder();
        return HASH_VERSION + "$" + encoder.encodeToString(salt)
                + "$" + encoder.encodeToString(deriveHash(password, salt));
    }

    private static byte[] deriveHash(String password, byte[] salt) {
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, 600_000, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Password tidak bisa diproses.", e);
        } finally {
            spec.clearPassword();
        }
    }

    public abstract void showDashboard();
}
