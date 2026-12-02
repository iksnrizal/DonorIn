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
        return List.of("Dashboard", "Data Pendonor", "Screening dan Donasi", "Stok Darah",
                "Permintaan Rumah Sakit", "Distribusi", "Riwayat/Laporan");
    }
}
