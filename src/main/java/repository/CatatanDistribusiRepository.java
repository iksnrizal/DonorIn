package repository;

import util.PengelolaDatabase;
import java.sql.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
public class CatatanDistribusiRepository{
    private final PengelolaDatabase database;
    public CatatanDistribusiRepository(PengelolaDatabase database){this.database=database;}
    public List<Map<String,Object>> findAll(){
        String sql="""
            SELECT d.id_catatan,d.id_permintaan,d.id_kantong,d.diproses_oleh,d.waktu_distribusi,
                   r.id_rumah_sakit,r.golongan_darah,r.jenis_produk
            FROM catatan_distribusi d
            JOIN permintaan_darah r ON r.id_permintaan=d.id_permintaan
            ORDER BY d.waktu_distribusi DESC
            """;
        List<Map<String,Object>> data=new ArrayList<>();
        try(Connection c=database.getConnection();PreparedStatement ps=c.prepareStatement(sql);ResultSet rs=ps.executeQuery()){
            while(rs.next()){
                Map<String,Object> catatan=new LinkedHashMap<>();
                catatan.put("idCatatan",rs.getString("id_catatan"));
                catatan.put("idPermintaan",rs.getString("id_permintaan"));
                catatan.put("idKantong",rs.getString("id_kantong"));
                catatan.put("diprosesOleh",rs.getString("diproses_oleh"));
                catatan.put("waktuDistribusi",rs.getString("waktu_distribusi"));
                catatan.put("idRumahSakit",rs.getString("id_rumah_sakit"));
                catatan.put("golonganDarah",rs.getString("golongan_darah"));
                catatan.put("jenisProduk",rs.getString("jenis_produk"));
                data.add(catatan);
            }
        }catch(SQLException e){throw new IllegalStateException("Gagal mengambil riwayat distribusi",e);}
        return data;
    }
    public List<Map<String,Object>> findPerjalananPendonor(String idPendonor){
        String sql="""
            SELECT s.tanggal_sesi,p.id_kantong,p.golongan_darah,p.jenis_produk,
                   p.volume_ml,p.status,d.waktu_distribusi,d.id_permintaan,
                   r.id_rumah_sakit,rs.nama AS nama_rumah_sakit,rs.kota
            FROM sesi_donasi s
            JOIN produk_darah p ON p.id_sesi=s.id_sesi
            LEFT JOIN catatan_distribusi d ON d.id_kantong=p.id_kantong
            LEFT JOIN permintaan_darah r ON r.id_permintaan=d.id_permintaan
            LEFT JOIN rumah_sakit rs ON rs.id_rumah_sakit=r.id_rumah_sakit
            WHERE s.id_pendonor=?
            ORDER BY s.tanggal_sesi DESC,p.id_kantong
            """;
        List<Map<String,Object>> data=new ArrayList<>();
        try(Connection c=database.getConnection();PreparedStatement ps=c.prepareStatement(sql)){
            ps.setString(1,idPendonor);
            try(ResultSet rs=ps.executeQuery()){
                while(rs.next()){
                    Map<String,Object> kantong=new LinkedHashMap<>();
                    kantong.put("tanggalDonasi",rs.getString("tanggal_sesi"));
                    kantong.put("idKantong",rs.getString("id_kantong"));
                    kantong.put("golonganDarah",rs.getString("golongan_darah"));
                    kantong.put("jenisProduk",rs.getString("jenis_produk"));
                    kantong.put("volumeMl",rs.getInt("volume_ml"));
                    kantong.put("status",rs.getString("status"));
                    kantong.put("waktuDistribusi",rs.getString("waktu_distribusi"));
                    kantong.put("idPermintaan",rs.getString("id_permintaan"));
                    kantong.put("idRumahSakit",rs.getString("id_rumah_sakit"));
                    kantong.put("namaRumahSakit",rs.getString("nama_rumah_sakit"));
                    kantong.put("kota",rs.getString("kota"));
                    data.add(kantong);
                }
            }
        }catch(SQLException e){throw new IllegalStateException("Gagal mengambil perjalanan kantong pendonor",e);}
        return data;
    }
}
