package util;

import model.*;
import repository.*;
import java.time.LocalDate;
import java.util.Random;

/** Inisialisasi akun, pendonor, rumah sakit, dan stok demo. */
public final class SeedData {
    private SeedData(){}
    public static void buatJikaKosong(PengelolaDatabase database){
        PendonorRepository pendonor=new PendonorRepository(database);
        RumahSakitRepository rumah=new RumahSakitRepository(database);
        StafRepository staf=new StafRepository(database);
        ProdukDarahRepository produk=new ProdukDarahRepository(database);
        if(!pendonor.findAll().isEmpty()) return;
        Admin admin=new Admin("STF-0001","Admin Utama","081200000001",LocalDate.of(1985,4,12));admin.setHashKataSandi(PenghashSandi.buatHash("admin123"));staf.save(admin);
        PetugasDonor pet=new PetugasDonor("STF-0002","Petugas Donor","081200000002",LocalDate.of(1992,8,20));pet.setHashKataSandi(PenghashSandi.buatHash("petugas123"));staf.save(pet);
        Pendonor akun=new Pendonor("DNR-0001","Pendonor Demo","081200000003",LocalDate.of(1998,5,10),GolonganDarah.O_POSITIF,60,"Bandung");akun.setHashKataSandi(PenghashSandi.buatHash("pendonor123"));pendonor.save(akun);
        PetugasRS rs=new PetugasRS("STF-0003","Petugas Rumah Sakit","081200000004",LocalDate.of(1990,3,15),"HSP-0001");rs.setHashKataSandi(PenghashSandi.buatHash("rs123"));staf.save(rs);
        Random acak=new Random(17);
        String[] nama={"Asep","Nadia","Rudi","Siti","Bima","Dewi","Arif","Lina","Yoga","Maya","Fajar","Intan","Rizki","Putri"};
        GolonganDarah[] golongan=GolonganDarah.values();
        for(int i=0;i<nama.length;i++){
            Pendonor p=new Pendonor("DNR-"+String.format("%04d",i+2),nama[i]+" Wibawa","0812"+String.format("%08d",100000+i),LocalDate.of(1985+(i%12),1+(i%12),1+(i%28)),golongan[i%golongan.length],45+acak.nextInt(35),"Jl. Demo No."+i);
            p.setHashKataSandi(PenghashSandi.buatHash("pendonor123"));pendonor.save(p);
        }
        for(int i=1;i<=4;i++)rumah.save(new RumahSakit("HSP-"+String.format("%04d",i),"Rumah Sakit "+i,"Jl. Kesehatan "+i,"022-"+String.format("%07d",100000+i)));
        LocalDate sekarang=LocalDate.now();
        try(java.sql.Connection koneksi=database.getConnection();
            java.sql.PreparedStatement ps=koneksi.prepareStatement(
                "INSERT INTO sesi_donasi(id_sesi,id_pendonor,id_petugas,tanggal_sesi) VALUES(?,?,?,?)")){
            ps.setString(1,"SES-0001");ps.setString(2,"DNR-0001");ps.setString(3,"STF-0002");
            ps.setString(4,sekarang.toString());ps.executeUpdate();
        }catch(java.sql.SQLException e){throw new IllegalStateException("Gagal membuat sesi stok demo",e);}
        int nomor=1;
        for(GolonganDarah g:golongan){
            for(JenisProduk jenis:JenisProduk.values()){
                int jumlah=jenis==JenisProduk.PRC?7:5;
                if(g==GolonganDarah.B_NEGATIF||g==GolonganDarah.AB_NEGATIF)jumlah=3;
                for(int i=0;i<jumlah;i++){
                    LocalDate ambil=sekarang.minusDays(i==0?36: (i==1?14:5));
                    ProdukDarah p=jenis==JenisProduk.PRC?new SelDarahMerahPekat("BAG-"+String.format("%04d",nomor++),g,ambil,450,StatusKantong.TERSEDIA,"SES-0001"):new Plasma("BAG-"+String.format("%04d",nomor++),g,ambil,250,StatusKantong.TERSEDIA,"SES-0001");
                    produk.save(p);
                }
            }
        }
        PembuatId.sinkronkan("DNR",15);PembuatId.sinkronkan("STF",3);PembuatId.sinkronkan("HSP",4);PembuatId.sinkronkan("BAG",nomor-1);PembuatId.sinkronkan("SES",1);
    }
}
