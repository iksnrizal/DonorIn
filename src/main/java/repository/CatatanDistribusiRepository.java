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
}
