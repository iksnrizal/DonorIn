package repository;

import model.*;
import util.PengelolaDatabase;
import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;import java.util.List;import java.util.Optional;
public class SesiDonasiRepository implements Repository<SesiDonasi>{
    private final PengelolaDatabase database;
    private final PendonorRepository pendonorRepository;
    private final StafRepository stafRepository;
    public SesiDonasiRepository(PengelolaDatabase database,PendonorRepository pendonorRepository,StafRepository stafRepository){this.database=database;this.pendonorRepository=pendonorRepository;this.stafRepository=stafRepository;}
    public SesiDonasi save(SesiDonasi s){
        try(Connection c=database.getConnection();PreparedStatement ps=c.prepareStatement("INSERT INTO sesi_donasi(id_sesi,id_pendonor,id_petugas,tanggal_sesi) VALUES(?,?,?,?) ON CONFLICT(id_sesi) DO NOTHING")){
            ps.setString(1,s.getIdSesi());ps.setString(2,s.getPendonor().getId());ps.setString(3,s.getPetugas().getId());ps.setString(4,s.getTanggalSesi().toString());ps.executeUpdate();
        }catch(SQLException e){throw new IllegalStateException("Gagal menyimpan sesi donasi",e);}
        try(Connection c=database.getConnection();PreparedStatement ps=c.prepareStatement("INSERT INTO skrining_kesehatan(id_skrining,id_sesi,berat_kg,hemoglobin,sistolik,diastolik,punya_penyakit_menular,sedang_sakit,hamil_atau_menyusui) VALUES(?,?,?,?,?,?,?,?,?)")){
            SkriningKesehatan h=s.getSkrining();ps.setString(1,h.getIdSkrining());ps.setString(2,s.getIdSesi());ps.setDouble(3,h.getBeratKg());ps.setDouble(4,h.getHemoglobin());ps.setInt(5,h.getSistolik());ps.setInt(6,h.getDiastolik());ps.setInt(7,h.isPunyaPenyakitMenular()?1:0);ps.setInt(8,h.isSedangSakit()?1:0);ps.setInt(9,h.isHamilAtauMenyusui()?1:0);ps.executeUpdate();
        }catch(SQLException e){throw new IllegalStateException("Gagal menyimpan skrining",e);}
        return s;
    }
    public Optional<SesiDonasi> findById(String id){for(SesiDonasi s:findAll())if(s.getIdSesi().equals(id))return Optional.of(s);return Optional.empty();}
    public List<SesiDonasi> findAll(){List<SesiDonasi> semua=new ArrayList<>();try(Connection c=database.getConnection();PreparedStatement ps=c.prepareStatement("SELECT * FROM sesi_donasi");ResultSet rs=ps.executeQuery()){while(rs.next()){Pendonor p=pendonorRepository.findById(rs.getString("id_pendonor")).orElseThrow();Orang o=stafRepository.findById(rs.getString("id_petugas")).orElseThrow();PetugasDonor pet=(PetugasDonor)o;SkriningKesehatan h=null;try(Connection c2=database.getConnection();PreparedStatement ps2=c2.prepareStatement("SELECT * FROM skrining_kesehatan WHERE id_sesi=?")){ps2.setString(1,rs.getString("id_sesi"));try(ResultSet r2=ps2.executeQuery()){if(r2.next())h=new SkriningKesehatan(r2.getString("id_skrining"),r2.getDouble("berat_kg"),r2.getDouble("hemoglobin"),r2.getInt("sistolik"),r2.getInt("diastolik"),r2.getInt("punya_penyakit_menular")==1,r2.getInt("sedang_sakit")==1,r2.getInt("hamil_atau_menyusui")==1);}}SesiDonasi s=new SesiDonasi(rs.getString("id_sesi"),LocalDate.parse(rs.getString("tanggal_sesi")),p,pet,h);semua.add(s);}}catch(SQLException e){throw new IllegalStateException("Gagal mengambil riwayat donasi",e);}return semua;}
    public void delete(String id){try(Connection c=database.getConnection();PreparedStatement ps=c.prepareStatement("DELETE FROM skrining_kesehatan WHERE id_sesi=?")){ps.setString(1,id);ps.executeUpdate();}catch(SQLException e){throw new IllegalStateException("Gagal menghapus sesi",e);}}
}
