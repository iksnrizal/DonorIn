package util;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.Normalizer;
import java.util.Locale;

/** Membuat username yang tidak berbenturan dengan akun lain. */
public final class UsernamePengguna {
    private UsernamePengguna() {}

    public static String buatUnik(PengelolaDatabase database, String nama) {
        String dasar = slug(nama);
        for (int nomor = 1; ; nomor++) {
            String akhiran = nomor == 1 ? "" : "." + nomor;
            String awalan = dasar.substring(0, Math.min(dasar.length(), 30 - akhiran.length()));
            String kandidat = awalan + akhiran;
            if (!sudahDipakai(database, kandidat)) return kandidat;
        }
    }

    public static boolean sudahDipakai(PengelolaDatabase database, String username) {
        String sql = """
            SELECT 1 FROM staf WHERE LOWER(username)=LOWER(?)
            UNION ALL
            SELECT 1 FROM pendonor WHERE LOWER(username)=LOWER(?)
            LIMIT 1
            """;
        try (Connection koneksi = database.getConnection();
             PreparedStatement pernyataan = koneksi.prepareStatement(sql)) {
            pernyataan.setString(1, username);
            pernyataan.setString(2, username);
            try (ResultSet hasil = pernyataan.executeQuery()) {
                return hasil.next();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal memeriksa username", e);
        }
    }

    static String slug(String nama) {
        String slug = Normalizer.normalize(nama, Normalizer.Form.NFD)
            .replaceAll("\\p{M}+", "")
            .toLowerCase(Locale.ROOT)
            .replaceAll("[^a-z0-9]+", ".")
            .replaceAll("^\\.+|\\.+$", "");
        if (slug.length() < 3) slug = "akun." + slug;
        slug = slug.substring(0, Math.min(slug.length(), 30));
        return slug.replaceAll("\\.+$", "");
    }
}
