package repository;

import util.PengelolaDatabase;
import java.sql.*;import java.util.ArrayList;import java.util.List;
public class CatatanDistribusiRepository{
    private final PengelolaDatabase database;
    public CatatanDistribusiRepository(PengelolaDatabase database){this.database=database;}
    public List<String> findAll(){List<String> data=new ArrayList<>();try(Connection c=database.getConnection();PreparedStatement ps=c.prepareStatement("SELECT id_catatan,id_permintaan,id_kantong,diproses_oleh,waktu_distribusi FROM catatan_distribusi");ResultSet rs=ps.executeQuery()){while(rs.next())data.add(rs.getString("id_catatan")+"|"+rs.getString("id_permintaan")+"|"+rs.getString("id_kantong")+"|"+rs.getString("diproses_oleh")+"|"+rs.getString("waktu_distribusi"));}catch(SQLException e){throw new IllegalStateException("Gagal mengambil riwayat distribusi",e);}return data;}
}
