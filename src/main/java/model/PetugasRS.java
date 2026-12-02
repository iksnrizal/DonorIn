package model;

import java.time.LocalDate;
import java.util.List;

/** Petugas rumah sakit pemohon darah. */
public class PetugasRS extends Orang {
    private String idRumahSakit;
    public PetugasRS(String id, String nama, String telepon, LocalDate tanggalLahir, String idRumahSakit) {
        super(id, nama, telepon, tanggalLahir);
        this.idRumahSakit = idRumahSakit;
    }
    public String getIdRumahSakit() { return idRumahSakit; }
    public void setIdRumahSakit(String idRumahSakit) { this.idRumahSakit = idRumahSakit; }
    public String getPeran() { return "PETUGAS_RS"; }
    public List<String> getMenuAkses() {
        return List.of("Permintaan Rumah Sakit", "Riwayat/Laporan");
    }
}
