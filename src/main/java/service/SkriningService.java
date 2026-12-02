package service;

import exception.PendonorTidakLayakException;
import model.Pendonor;
import model.SkriningKesehatan;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/** Layanan evaluasi kelayakan pendonor. */
public class SkriningService {
    public void evaluasi(Pendonor pendonor, SkriningKesehatan skrining, LocalDate hariIni) throws PendonorTidakLayakException {
        List<String> alasan = new ArrayList<>();
        int usia = pendonor.getUsia(hariIni);
        if (usia < 17 || usia > 60) alasan.add("Usia harus 17-60 tahun");
        if (skrining.getBeratKg() < 45) alasan.add("Berat badan minimal 45 kg");
        if (skrining.getHemoglobin() < 12.5 || skrining.getHemoglobin() > 17.0) alasan.add("Hemoglobin harus 12,5-17,0 g/dL");
        if (skrining.getSistolik() < 90 || skrining.getSistolik() > 160) alasan.add("Tekanan sistolik harus 90-160 mmHg");
        if (skrining.getDiastolik() < 60 || skrining.getDiastolik() > 100) alasan.add("Tekanan diastolik harus 60-100 mmHg");
        if (skrining.isPunyaPenyakitMenular()) alasan.add("Memiliki riwayat penyakit menular");
        if (skrining.isSedangSakit()) alasan.add("Sedang sakit");
        if (skrining.isHamilAtauMenyusui()) alasan.add("Sedang hamil atau menyusui");
        if (pendonor.getTanggalDonorTerakhir()!=null &&
            ChronoUnit.DAYS.between(pendonor.getTanggalDonorTerakhir(), hariIni) < 56)
            alasan.add("Interval donor terakhir kurang dari 56 hari");
        if (!alasan.isEmpty()) throw new PendonorTidakLayakException(String.join("; ", alasan));
    }
}
