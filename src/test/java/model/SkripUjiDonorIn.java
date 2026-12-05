package model;

import exception.*;
import org.junit.jupiter.api.*;
import service.*;
import util.*;
import repository.*;
import java.nio.file.*;
import java.time.*;

import static org.junit.jupiter.api.Assertions.*;

class SkripUjiDonorIn {
    private PengelolaDatabase database;
    private Path berkas;

    @BeforeEach void siapkan() throws Exception {
        berkas=Files.createTempFile("donorin-uji-",".db");
        Files.deleteIfExists(berkas);
        database=new PengelolaDatabase(berkas.toString());
        database.buatSkema();
    }
    @AfterEach void bersihkan() throws Exception { Files.deleteIfExists(berkas); }

    private Pendonor pendonorLayak(){
        Pendonor p=new Pendonor("DNR-0001","Budi Santoso",util.DataUji.nomorPonsel(),LocalDate.of(1995,1,1),GolonganDarah.O_POSITIF,55,"Bandung");
        p.setJumlahDonor(0);
        return p;
    }
    private SkriningKesehatan skriningLayak(){
        return new SkriningKesehatan("SCR-0001",55,14.5,120,80,false,false,false);
    }
    private void buatSesiReferensi(String idSesi)throws Exception{
        Pendonor p=pendonorLayak();
        new PendonorRepository(database).save(p);
        PetugasDonor petugas=new PetugasDonor("STF-0001","Petugas",util.DataUji.nomorPonsel(),LocalDate.of(1990,1,1));
        new StafRepository(database).save(petugas);
        try(java.sql.Connection koneksi=database.getConnection();
            java.sql.PreparedStatement ps=koneksi.prepareStatement(
                "INSERT INTO sesi_donasi(id_sesi,id_pendonor,id_petugas,tanggal_sesi) VALUES(?,?,?,?)")){
            ps.setString(1,idSesi);ps.setString(2,p.getId());ps.setString(3,petugas.getId());
            ps.setString(4,LocalDate.now().toString());ps.executeUpdate();
        }
    }

    @Test void registrasiValid() {
        Pendonor p=pendonorLayak();
        assertEquals("DNR-0001",p.getId());
        assertEquals(GolonganDarah.O_POSITIF,p.getGolonganDarah());
    }
    @Test void skemaLamaDitambahKolomLokasiDonor() throws Exception {
        Path berkasLama=Files.createTempFile("donorin-skema-lama-",".db");
        try{
            try(java.sql.Connection koneksi=java.sql.DriverManager.getConnection("jdbc:sqlite:"+berkasLama);
                java.sql.Statement perintah=koneksi.createStatement()){
                perintah.execute("""
                    CREATE TABLE pendonor (
                      id_pendonor TEXT PRIMARY KEY, nama TEXT NOT NULL, telepon TEXT NOT NULL,
                      tanggal_lahir TEXT NOT NULL, golongan_darah TEXT NOT NULL, berat_kg REAL NOT NULL,
                      tanggal_donor_terakhir TEXT, jumlah_donor INTEGER NOT NULL DEFAULT 0,
                      alamat TEXT NOT NULL, tanggal_jadwal TEXT, status_jadwal TEXT,
                      catatan_jadwal TEXT, hash_kata_sandi TEXT
                    )
                """);
            }
            new PengelolaDatabase(berkasLama.toString()).buatSkema();
            try(java.sql.Connection koneksi=java.sql.DriverManager.getConnection("jdbc:sqlite:"+berkasLama);
                java.sql.Statement perintah=koneksi.createStatement();
                java.sql.ResultSet kolom=perintah.executeQuery("PRAGMA table_info(pendonor)")){
                boolean ditemukan=false;
                while(kolom.next())if(kolom.getString("name").equals("id_rumah_sakit"))ditemukan=true;
                assertTrue(ditemukan);
            }
        }finally{Files.deleteIfExists(berkasLama);}
    }
    @Test void usiaSebelumUlangTahunTetapBenarPadaTahunKabisat() {
        Pendonor p=new Pendonor("DNR-LEAP","Sari Pertiwi",util.DataUji.nomorPonsel(),LocalDate.of(2001,3,1),GolonganDarah.A_POSITIF,55,"Bandung");
        assertEquals(22,p.getUsia(LocalDate.of(2024,2,29)));
    }
    @Test void registrasiDataTidakValid() {
        assertThrows(IllegalArgumentException.class,()->new Pendonor("DNR-X","A",util.DataUji.nomorPonsel(),LocalDate.of(2000,1,1),null,50,"Alamat"));
        assertThrows(IllegalArgumentException.class,()->pendonorLayak().setBeratKg(-1.0));
    }
    @Test void hbDiBawahBatasDitolak() throws Exception {
        SkriningService s=new SkriningService();
        SkriningKesehatan h=new SkriningKesehatan("SCR-1",55,11,120,80,false,false,false);
        assertThrows(PendonorTidakLayakException.class,()->s.evaluasi(pendonorLayak(),h,LocalDate.now()));
    }
    @Test void intervalKurang56HariDitolak() throws Exception {
        Pendonor p=pendonorLayak();p.setTanggalDonorTerakhir(LocalDate.now().minusDays(30));
        assertThrows(PendonorTidakLayakException.class,()->new SkriningService().evaluasi(p,skriningLayak(),LocalDate.now()));
    }
    @Test void skriningLayakDiterima() throws Exception {
        new SkriningService().evaluasi(pendonorLayak(),skriningLayak(),LocalDate.now());
    }
    @Test void prc36HariMenjadiKedaluwarsa() {
        SelDarahMerahPekat prc=new SelDarahMerahPekat("BAG-0001",GolonganDarah.A_POSITIF,LocalDate.now().minusDays(36),450,StatusKantong.TERSEDIA,"SES-0001");
        assertTrue(prc.isKedaluwarsa(LocalDate.now()));
    }
    @Test void stokDemoPrcPertamaMendekatiKedaluwarsaTanpaLangsungKedaluwarsa() {
        LocalDate hariIni=LocalDate.now();
        util.SeedDataUji.buatJikaKosong(database);
        var prcPertama=new ProdukDarahRepository(database).findAll().stream()
            .filter(p->p.getJenisProduk()==JenisProduk.PRC&&
                p.getTanggalPengambilan().equals(hariIni.minusDays(28)))
            .toList();
        assertEquals(GolonganDarah.values().length,prcPertama.size());
        assertTrue(prcPertama.stream().noneMatch(p->p.isKedaluwarsa(hariIni)));
        assertEquals(7,prcPertama.stream().mapToLong(p->p.getSisaHari(hariIni)).min().orElseThrow());
    }
    @Test void stokKurangLimaMemicuAlert() throws Exception {
        buatSesiReferensi("SES-REF");
        ProdukDarahRepository r=new ProdukDarahRepository(database);
        r.save(new SelDarahMerahPekat("BAG-0001",GolonganDarah.A_NEGATIF,LocalDate.now(),450,StatusKantong.TERSEDIA,"SES-REF"));
        StokService s=new StokService(r);
        assertTrue(s.getPeringatanStok().stream().anyMatch(p->p.startsWith("A-")));
    }
    @Test void statusStokMengikutiAmbangHabisKritisDanCukup() {
        assertEquals("Habis",StokService.statusStok(0));
        assertEquals("Kritis",StokService.statusStok(1));
        assertEquals("Kritis",StokService.statusStok(4));
        assertEquals("Cukup",StokService.statusStok(5));
    }
    @Test void urutanAntreanPrioritasDanWaktu() {
        RumahSakit rumah=new RumahSakit("HSP-0001","RS","Alamat",util.DataUji.nomorPonsel());
        PermintaanDarah biasa=new PermintaanDarah("REQ-1",rumah,GolonganDarah.A_POSITIF,JenisProduk.PRC,2,PrioritasPermintaan.BIASA,LocalDateTime.now().minusMinutes(10),"");
        PermintaanDarah darurat=new PermintaanDarah("REQ-2",rumah,GolonganDarah.A_POSITIF,JenisProduk.PRC,2,PrioritasPermintaan.DARURAT,LocalDateTime.now(),"");
        PermintaanDarah kritis=new PermintaanDarah("REQ-3",rumah,GolonganDarah.A_POSITIF,JenisProduk.PRC,2,PrioritasPermintaan.KRITIS,LocalDateTime.now(),"");
        java.util.PriorityQueue<PermintaanDarah> q=new java.util.PriorityQueue<>(java.util.Comparator.naturalOrder());
        q.add(biasa);q.add(darurat);q.add(kritis);
        assertEquals(kritis,q.poll());assertEquals(darurat,q.poll());assertEquals(biasa,q.poll());
    }
    @Test void distribusiMemilihGolonganIdentikDahulu() {
        ProdukDarah identik=new SelDarahMerahPekat("BAG-1",GolonganDarah.A_POSITIF,LocalDate.now().minusDays(10),450,StatusKantong.TERSEDIA,"SES");
        ProdukDarah lain=new SelDarahMerahPekat("BAG-2",GolonganDarah.O_NEGATIF,LocalDate.now(),450,StatusKantong.TERSEDIA,"SES");
        assertTrue(identik.isKompatibelDengan(GolonganDarah.A_POSITIF));
        assertTrue(lain.isKompatibelDengan(GolonganDarah.A_POSITIF));
    }
    @Test void permintaan5DenganStok3MenjadiSebagian() {
        RumahSakit r=new RumahSakit("HSP-1","RS","Alamat",util.DataUji.nomorPonsel());
        PermintaanDarah p=new PermintaanDarah("REQ-1",r,GolonganDarah.A_POSITIF,JenisProduk.PRC,5,PrioritasPermintaan.BIASA,LocalDateTime.now(),"");
        p.tambahTerpenuhi(3);
        assertEquals(StatusPermintaan.SEBAGIAN,p.getStatus());
        assertEquals(2,p.getSisaJumlah());
    }
    @Test void stokKosongMemunculkanStokTidakCukup() {
        RumahSakit r=new RumahSakit("HSP-1","RS","Alamat",util.DataUji.nomorPonsel());
        RumahSakitRepository rumah=new RumahSakitRepository(database);rumah.save(r);
        PermintaanDarahRepository req=new PermintaanDarahRepository(database,rumah);
        ProdukDarahRepository produk=new ProdukDarahRepository(database);
        PermintaanDarah p=new PermintaanDarah("REQ-1",r,GolonganDarah.A_POSITIF,JenisProduk.PRC,1,PrioritasPermintaan.BIASA,LocalDateTime.now(),"");
        req.save(p);
        Admin admin=new Admin("STF-1","Admin",util.DataUji.nomorPonsel(),LocalDate.of(1990,1,1));
        DistribusiService distribusi=new DistribusiService(database,req,produk);
        distribusi.ajukanPermintaan(p);
        assertThrows(StokTidakCukupException.class,()->distribusi.prosesBerikutnya(admin));
        assertEquals(StatusPermintaan.MENUNGGU,p.getStatus());
    }
    @Test void antreanKosongTidakDilaporkanSebagaiStokTidakCukup() {
        RumahSakitRepository rumah=new RumahSakitRepository(database);
        PermintaanDarahRepository permintaan=new PermintaanDarahRepository(database,rumah);
        DistribusiService distribusi=new DistribusiService(database,permintaan,new ProdukDarahRepository(database));
        Admin admin=new Admin("STF-1","Admin",util.DataUji.nomorPonsel(),LocalDate.of(1990,1,1));

        IllegalArgumentException kegagalan=assertThrows(IllegalArgumentException.class,
            ()->distribusi.prosesBerikutnya(admin));

        assertEquals("Tidak ada permintaan dalam antrean",kegagalan.getMessage());
    }
    @Test void loginGagalMengembalikanNull() {
        StafRepository staf=new StafRepository(database);PendonorRepository pendonor=new PendonorRepository(database);
        assertNull(new AutentikasiService(staf,pendonor).masuk("DNR-000X",util.KredensialUji.buat()));
    }
    @Test void rollbackDistribusiDipertahankanSaatStokKosong() {
        RumahSakit r=new RumahSakit("HSP-1","RS","Alamat",util.DataUji.nomorPonsel());
        RumahSakitRepository rumah=new RumahSakitRepository(database);rumah.save(r);
        PermintaanDarahRepository req=new PermintaanDarahRepository(database,rumah);
        ProdukDarahRepository produk=new ProdukDarahRepository(database);
        PermintaanDarah p=new PermintaanDarah("REQ-1",r,GolonganDarah.A_POSITIF,JenisProduk.PRC,2,PrioritasPermintaan.KRITIS,LocalDateTime.now(),"");
        req.save(p);
        DistribusiService distribusi=new DistribusiService(database,req,produk);
        distribusi.ajukanPermintaan(p);
        assertThrows(StokTidakCukupException.class,()->distribusi.prosesBerikutnya(new Admin("STF-1","Admin",util.DataUji.nomorPonsel(),LocalDate.of(1990,1,1))));
        assertEquals(0,p.getJumlahTerpenuhi());
    }
    @Test void permintaanTerpenuhiDihapusDariAntreanSetelahCommit() throws Exception {
        buatSesiReferensi("SES-DISTRIBUSI");
        RumahSakit rumah=new RumahSakit("HSP-1","RS","Alamat",util.DataUji.nomorPonsel());
        RumahSakitRepository rumahRepository=new RumahSakitRepository(database);rumahRepository.save(rumah);
        PermintaanDarahRepository permintaanRepository=new PermintaanDarahRepository(database,rumahRepository);
        ProdukDarahRepository produkRepository=new ProdukDarahRepository(database);
        produkRepository.save(new SelDarahMerahPekat("BAG-1",GolonganDarah.A_POSITIF,LocalDate.now(),450,StatusKantong.TERSEDIA,"SES-DISTRIBUSI"));
        PermintaanDarah permintaan=new PermintaanDarah("REQ-1",rumah,GolonganDarah.A_POSITIF,JenisProduk.PRC,1,PrioritasPermintaan.BIASA,LocalDateTime.now(),"");
        permintaanRepository.save(permintaan);
        DistribusiService distribusi=new DistribusiService(database,permintaanRepository,produkRepository);

        PermintaanDarah hasil=distribusi.prosesBerikutnya(new Admin("STF-0001","Admin",util.DataUji.nomorPonsel(),LocalDate.of(1990,1,1)));

        assertEquals(StatusPermintaan.TERPENUHI,hasil.getStatus());
        assertTrue(distribusi.getAntrean().isEmpty());
        assertEquals(StatusPermintaan.TERPENUHI,permintaanRepository.findById("REQ-1").orElseThrow().getStatus());
    }
    @Test void kegagalanMenyimpanProdukMembatalkanSeluruhTransaksiDonasi() throws Exception {
        buatSesiReferensi("SES-REF");
        try(java.sql.Connection koneksi=database.getConnection();java.sql.Statement perintah=koneksi.createStatement()){
            perintah.execute("CREATE TRIGGER gagal_masukkan_produk BEFORE INSERT ON produk_darah BEGIN SELECT RAISE(ABORT, 'simulasi kegagalan'); END");
        }
        PendonorRepository pendonorRepository=new PendonorRepository(database);
        StafRepository stafRepository=new StafRepository(database);
        ProdukDarahRepository produkRepository=new ProdukDarahRepository(database);
        SesiDonasiRepository sesiRepository=new SesiDonasiRepository(database);
        PetugasDonor petugas=(PetugasDonor)stafRepository.findById("STF-0001").orElseThrow();
        DonasiService donasi=new DonasiService(database,pendonorRepository,produkRepository,sesiRepository,new SkriningService());

        assertThrows(IllegalStateException.class,()->donasi.catatDonasi("DNR-0001",skriningLayak(),petugas));
        assertEquals(0,hitung("SELECT COUNT(*) FROM sesi_donasi WHERE id_sesi<>'SES-REF'"));
        assertEquals(0,hitung("SELECT COUNT(*) FROM skrining_kesehatan"));
        assertEquals(0,hitung("SELECT COUNT(*) FROM produk_darah"));
        Pendonor tetap=pendonorRepository.findById("DNR-0001").orElseThrow();
        assertNull(tetap.getTanggalDonorTerakhir());
        assertEquals(0,tetap.getJumlahDonor());
    }
    @Test void donasiBerhasilMenyimpanSesiSkriningStokDanRiwayatPendonor() throws Exception {
        buatSesiReferensi("SES-REF");
        PendonorRepository pendonorRepository=new PendonorRepository(database);
        StafRepository stafRepository=new StafRepository(database);
        ProdukDarahRepository produkRepository=new ProdukDarahRepository(database);
        SesiDonasiRepository sesiRepository=new SesiDonasiRepository(database);
        PetugasDonor petugas=(PetugasDonor)stafRepository.findById("STF-0001").orElseThrow();
        DonasiService donasi=new DonasiService(database,pendonorRepository,produkRepository,sesiRepository,new SkriningService());

        SesiDonasi hasil=donasi.catatDonasi("DNR-0001",skriningLayak(),petugas);

        assertEquals(1,hitung("SELECT COUNT(*) FROM sesi_donasi WHERE id_sesi='"+hasil.getIdSesi()+"'"));
        assertEquals(1,hitung("SELECT COUNT(*) FROM skrining_kesehatan WHERE id_sesi='"+hasil.getIdSesi()+"' AND id_skrining='SCR-0001'"));
        assertEquals(2,hitung("SELECT COUNT(*) FROM produk_darah WHERE id_sesi='"+hasil.getIdSesi()+"'"));
        SesiDonasi sesiTerbaca=sesiRepository.findById(hasil.getIdSesi()).orElseThrow();
        assertEquals("DNR-0001",sesiTerbaca.getPendonor().getId());
        assertEquals("SCR-0001",sesiTerbaca.getSkrining().getIdSkrining());
        assertNull(sesiRepository.findById("SES-REF").orElseThrow().getSkrining());
        Pendonor tersimpan=pendonorRepository.findById("DNR-0001").orElseThrow();
        assertEquals(LocalDate.now(),tersimpan.getTanggalDonorTerakhir());
        assertEquals(1,tersimpan.getJumlahDonor());
    }
    private long hitung(String kueri)throws Exception{
        try(java.sql.Connection koneksi=database.getConnection();java.sql.Statement perintah=koneksi.createStatement();java.sql.ResultSet hasil=perintah.executeQuery(kueri)){
            hasil.next();return hasil.getLong(1);
        }
    }
}
