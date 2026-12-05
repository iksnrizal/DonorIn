package repository;

import model.GolonganDarah;
import model.Pendonor;
import util.PengelolaDatabase;
import util.UsernamePengguna;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class PendonorRepository implements Repository<Pendonor> {
    private final PengelolaDatabase database;
    public PendonorRepository(PengelolaDatabase database) { this.database = database; }

    public Pendonor save(Pendonor p) {
        if(p.getUsername()==null)p.setUsername(UsernamePengguna.buatUnik(database,p.getNama()));
        String sql = """
            INSERT INTO pendonor(id_pendonor,nama,telepon,tanggal_lahir,golongan_darah,berat_kg,
              tanggal_donor_terakhir,jumlah_donor,alamat,tanggal_jadwal,status_jadwal,catatan_jadwal,
              hash_kata_sandi,id_rumah_sakit,jenis_kelamin,username)
            VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
            ON CONFLICT(id_pendonor) DO UPDATE SET nama=excluded.nama,telepon=excluded.telepon,
              tanggal_lahir=excluded.tanggal_lahir,golongan_darah=excluded.golongan_darah,
              berat_kg=excluded.berat_kg,tanggal_donor_terakhir=excluded.tanggal_donor_terakhir,
              jumlah_donor=excluded.jumlah_donor,alamat=excluded.alamat,tanggal_jadwal=excluded.tanggal_jadwal,
              status_jadwal=excluded.status_jadwal,catatan_jadwal=excluded.catatan_jadwal,
              hash_kata_sandi=excluded.hash_kata_sandi,id_rumah_sakit=excluded.id_rumah_sakit,
              jenis_kelamin=excluded.jenis_kelamin,username=excluded.username
        """;
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1,p.getId()); ps.setString(2,p.getNama()); ps.setString(3,p.getTelepon());
            ps.setString(4,p.getTanggalLahir().toString());
            ps.setString(5,p.getGolonganDarah()==null?null:p.getGolonganDarah().name());
            if(p.getBeratKg()==null)ps.setNull(6,Types.REAL);else ps.setDouble(6,p.getBeratKg());
            ps.setString(7,p.getTanggalDonorTerakhir()==null?null:p.getTanggalDonorTerakhir().toString());
            ps.setInt(8,p.getJumlahDonor()); ps.setString(9,p.getAlamat());
            ps.setString(10,p.getTanggalJadwal()==null?null:p.getTanggalJadwal().toString());
            ps.setString(11,p.getStatusJadwal()==null?null:p.getStatusJadwal().name());
            ps.setString(12,p.getCatatanJadwal());
            ps.setString(13,p.getHashKataSandi());ps.setString(14,p.getIdRumahSakit());
            ps.setString(15,p.getJenisKelamin());ps.setString(16,p.getUsername());ps.executeUpdate();
            return p;
        } catch (SQLException e) { throw new IllegalStateException("Gagal menyimpan pendonor", e); }
    }
    public Optional<Pendonor> findById(String id) {
        try (Connection c=database.getConnection(); PreparedStatement ps=c.prepareStatement("SELECT * FROM pendonor WHERE id_pendonor=?")) {
            ps.setString(1,id);
            try (ResultSet rs=ps.executeQuery()) { return rs.next()?Optional.of(pemetaan(rs)):Optional.empty(); }
        } catch(SQLException e){throw new IllegalStateException("Gagal mencari pendonor",e);}
    }
    public Optional<Pendonor> findByUsername(String username) {
        try (Connection c=database.getConnection(); PreparedStatement ps=c.prepareStatement(
                "SELECT * FROM pendonor WHERE LOWER(username)=LOWER(?)")) {
            ps.setString(1,username);
            try (ResultSet rs=ps.executeQuery()) { return rs.next()?Optional.of(pemetaan(rs)):Optional.empty(); }
        } catch(SQLException e){throw new IllegalStateException("Gagal mencari username pendonor",e);}
    }
    public boolean usernameSudahDipakai(String username) {
        return usernameSudahDipakai(username, null);
    }
    public boolean usernameSudahDipakai(String username, String idDikecualikan) {
        try (Connection c=database.getConnection(); PreparedStatement ps=c.prepareStatement(
                "SELECT 1 FROM pendonor WHERE LOWER(username)=LOWER(?) AND id_pendonor<>? LIMIT 1")) {
            ps.setString(1,username);
            ps.setString(2,idDikecualikan==null?"":idDikecualikan);
            try (ResultSet rs=ps.executeQuery()) { return rs.next(); }
        } catch(SQLException e){throw new IllegalStateException("Gagal memeriksa username pendonor",e);}
    }
    public List<Pendonor> findAll() {
        List<Pendonor> semua=new ArrayList<>();
        try(Connection c=database.getConnection(); PreparedStatement ps=c.prepareStatement("SELECT * FROM pendonor ORDER BY nama"); ResultSet rs=ps.executeQuery()){
            while(rs.next()) semua.add(pemetaan(rs));
        }catch(SQLException e){throw new IllegalStateException("Gagal mengambil pendonor",e);}
        return semua;
    }
    public void delete(String id) {
        try(Connection c=database.getConnection(); PreparedStatement ps=c.prepareStatement("DELETE FROM pendonor WHERE id_pendonor=?")){
            ps.setString(1,id); ps.executeUpdate();
        }catch(SQLException e){throw new IllegalStateException("Gagal menghapus pendonor",e);}
    }
    private Pendonor pemetaan(ResultSet rs)throws SQLException{
        Pendonor p=new Pendonor(rs.getString("id_pendonor"),rs.getString("nama"),rs.getString("telepon"),
            LocalDate.parse(rs.getString("tanggal_lahir")),rs.getString("jenis_kelamin"),
            rs.getString("alamat"));
        String golonganDarah=rs.getString("golongan_darah");
        if(golonganDarah!=null)p.setGolonganDarah(GolonganDarah.valueOf(golonganDarah));
        double beratKg=rs.getDouble("berat_kg");
        if(!rs.wasNull())p.setBeratKg(beratKg);
        String terakhir=rs.getString("tanggal_donor_terakhir"); if(terakhir!=null)p.setTanggalDonorTerakhir(LocalDate.parse(terakhir));
        p.setJumlahDonor(rs.getInt("jumlah_donor"));
        String jadwal=rs.getString("tanggal_jadwal"); if(jadwal!=null)p.setTanggalJadwal(LocalDate.parse(jadwal));
        String statusJadwal=rs.getString("status_jadwal");
        if(statusJadwal!=null)p.setStatusJadwal(model.StatusJadwal.valueOf(statusJadwal));
        p.setCatatanJadwal(rs.getString("catatan_jadwal"));
        p.setIdRumahSakit(rs.getString("id_rumah_sakit"));
        p.setHashKataSandi(rs.getString("hash_kata_sandi"));
        String username=rs.getString("username");
        if(username!=null)p.setUsername(username);
        return p;
    }
}
