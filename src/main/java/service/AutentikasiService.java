package service;

import model.Orang;
import model.Pendonor;
import repository.PendonorRepository;
import repository.StafRepository;

/** Layanan autentikasi pengguna. */
public class AutentikasiService {
    private final StafRepository stafRepository;
    private final PendonorRepository pendonorRepository;
    public AutentikasiService(StafRepository stafRepository,PendonorRepository pendonorRepository){this.stafRepository=stafRepository;this.pendonorRepository=pendonorRepository;}
    public Orang masuk(String id,String kataSandi){
        Orang staf=stafRepository.findById(id).orElse(null);
        if(staf!=null&&staf.verifikasiKataSandi(kataSandi))return staf;
        Pendonor pendonor=pendonorRepository.findById(id).orElse(null);
        if(pendonor!=null&&pendonor.verifikasiKataSandi(kataSandi))return pendonor;
        return null;
    }
}
