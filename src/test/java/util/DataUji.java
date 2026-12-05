package util;

import java.security.SecureRandom;

/** Data kontak acak untuk fixture pengujian. */
public final class DataUji {
    private static final SecureRandom ACAK = new SecureRandom();

    private DataUji() {}

    public static String nomorPonsel() {
        int panjang = 10 + ACAK.nextInt(4);
        StringBuilder nomor = new StringBuilder("08");
        nomor.append(1 + ACAK.nextInt(9));
        while (nomor.length() < panjang) nomor.append(ACAK.nextInt(10));
        return nomor.toString();
    }
}
