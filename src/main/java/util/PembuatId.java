package util;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Pembuat ID berformat prefix dan nomor berurutan. */
public final class PembuatId {
    private static final Map<String, Integer> penghitung = new ConcurrentHashMap<>();
    private PembuatId() {}
    public static String buat(String prefix) {
        int berikutnya = penghitung.merge(prefix, 1, Integer::sum);
        return prefix + "-" + String.format("%04d", berikutnya);
    }
    public static void sinkronkan(String prefix, int nilai) {
        penghitung.put(prefix, nilai);
    }
}
