package util;

import java.util.UUID;

/** Kata sandi acak yang hanya dipakai untuk fixture pengujian. */
public final class KredensialUji {
    public static final String ADMIN = buat();
    public static final String PETUGAS_DONOR = buat();
    public static final String PETUGAS_RS = buat();
    public static final String PENDONOR = buat();
    public static final String AKUN_BARU = buat();
    public static final String AKUN_BARU_DIPERBARUI = buat();
    public static final String ADMIN_SETUP = buat();

    private KredensialUji() {}

    public static String buat() {
        return UUID.randomUUID().toString();
    }
}
