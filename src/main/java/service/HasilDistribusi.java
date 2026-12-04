package service;

import model.PermintaanDarah;
import java.util.List;

/** Rincian kantong yang dialokasikan untuk satu permintaan. */
public record HasilDistribusi(PermintaanDarah permintaan, int jumlahDialokasikan,
                              List<String> idKantong) {
    public HasilDistribusi {
        idKantong = List.copyOf(idKantong);
    }
}
