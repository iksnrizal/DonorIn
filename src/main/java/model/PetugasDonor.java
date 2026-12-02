package model;

import java.time.LocalDate;
import java.util.List;

/** Petugas yang melayani pendonor. */
public class PetugasDonor extends Orang {
    public PetugasDonor(String id, String nama, String telepon, LocalDate tanggalLahir) {
        super(id, nama, telepon, tanggalLahir);
    }
    public String getPeran() { return "PETUGAS_DONOR"; }
    public List<String> getMenuAkses() {
        return List.of("Dashboard", "Data Pendonor", "Screening dan Donasi", "Riwayat/Laporan");
    }
}
