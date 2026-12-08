package tools.cryptography;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;

public final class CryptoService {

    public static final int MIN_PASSWORD_LENGTH = 1;
    public static final int MAX_PASSWORD_LENGTH = 80;

    private static final SecureRandom RANDOM = new SecureRandom();

    private CryptoService() {}

    public static String sha256Hex(String text) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available in this JVM", e);
        }
    }

    public static String generatePassword(int length, PasswordLevel level) {
        if (length < MIN_PASSWORD_LENGTH || length > MAX_PASSWORD_LENGTH) {
            throw new IllegalArgumentException("Password length must be between "
                    + MIN_PASSWORD_LENGTH + " and " + MAX_PASSWORD_LENGTH + ", got " + length);
        }
        String pool = level.charPool();
        StringBuilder password = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            password.append(pool.charAt(RANDOM.nextInt(pool.length())));
        }
        return password.toString();
    }
}
