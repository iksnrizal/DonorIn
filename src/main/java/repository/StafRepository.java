package repository;

import model.*;
import util.PengelolaDatabase;
import util.UsernamePengguna;
import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Repository pengguna dan staf. */
public class StafRepository implements Repository<Orang> {
    private final PengelolaDatabase database;
    public StafRepository(PengelolaDatabase database){this.database=database;}
    public Orang save(Orang orang){
        if(orang.getUsername()==null)orang.setUsername(UsernamePengguna.buatUnik(database,orang.getNama()));
        String sql="INSERT INTO staf(id_staf,nama,username,telepon,tanggal_lahir,peran,hash_kata_sandi,id_rumah_sakit,wajib_ganti_kata_sandi) VALUES(?,?,?,?,?,?,?,?,?) "+
            "ON CONFLICT(id_staf) DO UPDATE SET nama=excluded.nama,username=excluded.username,telepon=excluded.telepon,tanggal_lahir=excluded.tanggal_lahir,peran=excluded.peran,hash_kata_sandi=excluded.hash_kata_sandi,id_rumah_sakit=excluded.id_rumah_sakit,wajib_ganti_kata_sandi=excluded.wajib_ganti_kata_sandi";
        try(Connection c=database.getConnection();PreparedStatement ps=c.prepareStatement(sql)){
            ps.setString(1,orang.getId());ps.setString(2,orang.getNama());ps.setString(3,orang.getUsername());
            ps.setString(4,orang.getTelepon());ps.setString(5,orang.getTanggalLahir().toString());
            ps.setString(6,orang.getPeran());ps.setString(7,orang.getHashKataSandi());
            ps.setString(8,orang instanceof PetugasRS rs?rs.getIdRumahSakit():null);
            ps.setInt(9,orang.isWajibGantiKataSandi()?1:0);ps.executeUpdate();return orang;
        }catch(SQLException e){throw new IllegalStateException("Gagal menyimpan staf",e);}
    }
    public Optional<Orang> findById(String id){
        try(Connection c=database.getConnection();PreparedStatement ps=c.prepareStatement("SELECT * FROM staf WHERE id_staf=?")){
            ps.setString(1,id);try(ResultSet rs=ps.executeQuery()){return rs.next()?Optional.of(pemetaan(rs)):Optional.empty();}
        }catch(SQLException e){throw new IllegalStateException("Gagal mencari staf",e);}
    }
    public Optional<Orang> findByUsername(String username){
        try(Connection c=database.getConnection();PreparedStatement ps=c.prepareStatement(
                "SELECT * FROM staf WHERE LOWER(username)=LOWER(?)")){
            ps.setString(1,username);try(ResultSet rs=ps.executeQuery()){return rs.next()?Optional.of(pemetaan(rs)):Optional.empty();}
        }catch(SQLException e){throw new IllegalStateException("Gagal mencari username staf",e);}
    }
    public boolean usernameSudahDipakai(String username,String idDikecualikan){
        try(Connection c=database.getConnection();PreparedStatement ps=c.prepareStatement(
                "SELECT 1 FROM staf WHERE LOWER(username)=LOWER(?) AND id_staf<>? LIMIT 1")){
            ps.setString(1,username);ps.setString(2,idDikecualikan==null?"":idDikecualikan);
            try(ResultSet rs=ps.executeQuery()){return rs.next();}
        }catch(SQLException e){throw new IllegalStateException("Gagal memeriksa username staf",e);}
    }
    public List<Orang> findAll(){
        List<Orang> semua=new ArrayList<>();
        try(Connection c=database.getConnection();PreparedStatement ps=c.prepareStatement("SELECT * FROM staf");ResultSet rs=ps.executeQuery()){
            while(rs.next())semua.add(pemetaan(rs));
        }catch(SQLException e){throw new IllegalStateException("Gagal mengambil staf",e);}
        return semua;
    }
    public void delete(String id){try(Connection c=database.getConnection();PreparedStatement ps=c.prepareStatement("DELETE FROM staf WHERE id_staf=?")){ps.setString(1,id);ps.executeUpdate();}catch(SQLException e){throw new IllegalStateException("Gagal menghapus staf",e);}}
    private Orang pemetaan(ResultSet rs)throws SQLException{
        String id=rs.getString("id_staf"),nama=rs.getString("nama"),telepon=rs.getString("telepon");
        LocalDate lahir=LocalDate.parse(rs.getString("tanggal_lahir"));String peran=rs.getString("peran");
        Orang orang=switch(peran){
            case "ADMIN"->new Admin(id,nama,telepon,lahir);
            case "PETUGAS_DONOR"->new PetugasDonor(id,nama,telepon,lahir);
            default->new PetugasRS(id,nama,telepon,lahir,rs.getString("id_rumah_sakit"));
        };
        orang.setHashKataSandi(rs.getString("hash_kata_sandi"));
        String username=rs.getString("username");
        if(username!=null)orang.setUsername(username);
        orang.setWajibGantiKataSandi(rs.getInt("wajib_ganti_kata_sandi")!=0);
        return orang;
    }
}
