package model;

import java.time.LocalDate;
import java.util.List;

/** Pengguna administrator. */
public class Admin extends Orang {
    public Admin(String id, String nama, String telepon, LocalDate tanggalLahir) {
        super(id, nama, telepon, tanggalLahir);
    }
    public String getPeran() { return "ADMIN"; }
    public List<String> getMenuAkses() {
        return List.of("Dasbor", "Data Pendonor", "Jadwal Donor", "Skrining dan Donasi", "Stok Darah",
                "Rumah Sakit", "Akun Staf", "Antrean & Distribusi", "Riwayat/Laporan");
    }
}
