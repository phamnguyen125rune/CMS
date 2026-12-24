package IVS.CMS.security;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Encrypts and decrypts TOTP secrets at rest using AES-256-GCM.
 */
@Service
public class SecretEncryptionService {

    private static final String PREFIX = "v1:";
    private static final int IV_LENGTH_BYTES = 12;
    private static final int TAG_LENGTH_BITS = 128;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final String configuredKey;

    public SecretEncryptionService(@Value("${TOTP_ENCRYPTION_KEY:}") String configuredKey) {
        this.configuredKey = configuredKey != null ? configuredKey.trim() : "";
    }

    public boolean isConfigured() {
        return !configuredKey.isEmpty();
    }

    public String encrypt(String plaintext) {
        SecretKey key = resolveSecretKey();
        try {
            byte[] iv = new byte[IV_LENGTH_BYTES];
            SECURE_RANDOM.nextBytes(iv);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH_BITS, iv));
            byte[] encrypted = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));

            ByteBuffer combined = ByteBuffer.allocate(iv.length + encrypted.length);
            combined.put(iv);
            combined.put(encrypted);
            return PREFIX + Base64.getEncoder().encodeToString(combined.array());
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Không thể mã hóa khóa bí mật 2FA", ex);
        }
    }

    public String decrypt(String payload) {
        if (payload == null || !payload.startsWith(PREFIX)) {
            throw new IllegalStateException("Định dạng khóa bí mật 2FA không hợp lệ");
        }
        SecretKey key = resolveSecretKey();
        try {
            byte[] combined = Base64.getDecoder().decode(payload.substring(PREFIX.length()));
            if (combined.length <= IV_LENGTH_BYTES) {
                throw new IllegalStateException("Dữ liệu khóa bí mật 2FA bị hỏng");
            }
            byte[] iv = new byte[IV_LENGTH_BYTES];
            byte[] ciphertext = new byte[combined.length - IV_LENGTH_BYTES];
            System.arraycopy(combined, 0, iv, 0, IV_LENGTH_BYTES);
            System.arraycopy(combined, IV_LENGTH_BYTES, ciphertext, 0, ciphertext.length);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH_BITS, iv));
            return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException ex) {
            throw new IllegalStateException("Không thể giải mã khóa bí mật 2FA. Kiểm tra lại TOTP_ENCRYPTION_KEY.", ex);
        }
    }

    private SecretKey resolveSecretKey() {
        if (!isConfigured()) {
            throw new IllegalStateException("Chưa cấu hình TOTP_ENCRYPTION_KEY trong biến môi trường .env");
        }
        byte[] keyBytes = null;
        try {
            byte[] decoded = Base64.getDecoder().decode(configuredKey);
            if (decoded.length == 32) {
                keyBytes = decoded;
            }
        } catch (IllegalArgumentException ignored) {
            // Fall through to hex/SHA-256 derivation.
        }
        if (keyBytes == null && configuredKey.matches("^[0-9a-fA-F]{64}$")) {
            keyBytes = hexToBytes(configuredKey);
        }
        if (keyBytes == null) {
            try {
                keyBytes = MessageDigest.getInstance("SHA-256")
                        .digest(configuredKey.getBytes(StandardCharsets.UTF_8));
            } catch (GeneralSecurityException ex) {
                throw new IllegalStateException("Không thể tạo khóa mã hóa AES-256", ex);
            }
        }
        return new SecretKeySpec(keyBytes, "AES");
    }

    private byte[] hexToBytes(String hex) {
        byte[] out = new byte[hex.length() / 2];
        for (int i = 0; i < out.length; i++) {
            int high = Character.digit(hex.charAt(i * 2), 16);
            int low = Character.digit(hex.charAt(i * 2 + 1), 16);
            out[i] = (byte) ((high << 4) + low);
        }
        return out;
    }
}
