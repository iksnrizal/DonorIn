package util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/** Pembuatan dan verifikasi hash kata sandi dengan salt. */
public final class PenghashSandi {
    private PenghashSandi() {}
    public static String buatHash(String mentah) {
        try {
            byte[] salt = new byte[16];
            new SecureRandom().nextBytes(salt);
            return buatHashDenganSalt(mentah, salt);
        } catch (Exception e) {
            throw new IllegalStateException("Gagal membuat hash kata sandi", e);
        }
    }
    private static String buatHashDenganSalt(String mentah, byte[] salt) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        digest.update(salt);
        byte[] hasil = digest.digest(mentah.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(salt) + ":" +
                Base64.getEncoder().encodeToString(hasil);
    }
    public static boolean verifikasi(String mentah, String tersimpan) {
        if (mentah == null || tersimpan == null || !tersimpan.contains(":")) return false;
        try {
            String[] bagian = tersimpan.split(":");
            byte[] salt = Base64.getDecoder().decode(bagian[0]);
            byte[] diharapkan = Base64.getDecoder().decode(bagian[1]);
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(salt);
            byte[] aktual = digest.digest(mentah.getBytes(StandardCharsets.UTF_8));
            return MessageDigest.isEqual(diharapkan, aktual);
        } catch (Exception e) {
            return false;
        }
    }
}
