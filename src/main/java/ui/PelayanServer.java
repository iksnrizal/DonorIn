package ui;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import exception.*;
import model.*;
import repository.*;
import service.*;
import util.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.SecureRandom;
import java.sql.*;
import java.time.*;
import java.util.*;

/** Handler API JSON dan autentikasi sesi. */
public class PelayanServer implements HttpHandler {
    private static final long MAKS_HARI_BOOKING = 60;
    private static final String ID_ADMIN_AWAL = "STF-0001";
    private final PengelolaDatabase database;
    private final PendonorRepository pendonorRepository;
    private final StafRepository stafRepository;
    private final RumahSakitRepository rumahSakitRepository;
    private final ProdukDarahRepository produkRepository;
    private final SesiDonasiRepository sesiRepository;
    private final PermintaanDarahRepository permintaanRepository;
    private final CatatanDistribusiRepository distribusiRepository;
    private final SkriningPendonorRepository skriningPendonorRepository;
    private final SkriningService skriningService;
    private final StokService stokService;
    private final DonasiService donasiService;
    private final DistribusiService distribusiService;
    private final AutentikasiService autentikasiService;
    private final Map<String,SesiPengguna> sesi=new java.util.concurrent.ConcurrentHashMap<>();

    public PelayanServer(PengelolaDatabase database){
        this.database=database;
        pendonorRepository=new PendonorRepository(database);
        stafRepository=new StafRepository(database);
        rumahSakitRepository=new RumahSakitRepository(database);
        produkRepository=new ProdukDarahRepository(database);
        sesiRepository=new SesiDonasiRepository(database);
        permintaanRepository=new PermintaanDarahRepository(database,rumahSakitRepository);
        distribusiRepository=new CatatanDistribusiRepository(database);
        skriningPendonorRepository=new SkriningPendonorRepository(database);
        skriningService=new SkriningService();
        stokService=new StokService(produkRepository);
        donasiService=new DonasiService(database,pendonorRepository,produkRepository,sesiRepository,skriningService);
        distribusiService=new DistribusiService(database,permintaanRepository,produkRepository);
        autentikasiService=new AutentikasiService(stafRepository,pendonorRepository);
    }

    public void handle(HttpExchange exchange) throws IOException {
        String method=exchange.getRequestMethod();
        String path=exchange.getRequestURI().getPath();
        try{
            Map<String,Object> hasil;
            if(method.equals("GET")&&path.equals("/api/setup/status"))hasil=statusSetup(exchange);
            else if(method.equals("POST")&&(path.equals("/api/setup")||path.equals("/api/setup/admin")))hasil=buatAdminAwal(exchange);
            else if(method.equals("POST")&&path.equals("/api/login"))hasil=login(exchange);
            else if(method.equals("POST")&&path.equals("/api/account/password"))hasil=gantiKataSandi(exchange);
            else if(method.equals("POST")&&path.equals("/api/donors/register"))hasil=daftarPendonor(exchange);
            else if(method.equals("GET")&&path.equals("/api/session"))hasil=detailSesi(exchange);
            else if(method.equals("GET")&&path.equals("/api/dashboard"))hasil=dasbor(exchange);
            else if(method.equals("GET")&&path.equals("/api/lokasi-donor"))hasil=lokasiDonor(exchange);
            else if(path.startsWith("/api/schedules"))hasil=jadwal(exchange);
            else if(path.startsWith("/api/donors"))hasil=pendonor(exchange);
            else if(method.equals("POST")&&path.equals("/api/screening"))hasil=skrining(exchange);
            else if(method.equals("POST")&&path.equals("/api/donations"))hasil=donasi(exchange);
            else if(path.startsWith("/api/stock"))hasil=stok(exchange);
            else if(path.startsWith("/api/hospitals"))hasil=rumahSakit(exchange);
            else if(path.startsWith("/api/staff"))hasil=staf(exchange);
            else if(path.startsWith("/api/requests"))hasil=permintaan(exchange);
            else if(method.equals("GET")&&path.startsWith("/api/distribution/requests/"))hasil=kandidatDistribusi(exchange);
            else if(method.equals("POST")&&path.equals("/api/distribution/process"))hasil=prosesDistribusi(exchange);
            else if(method.equals("GET")&&path.equals("/api/history"))hasil=riwayat(exchange);
            else throw new ApiException(404,"Endpoint tidak ditemukan");
            balas(exchange,200,hasil);
        }catch(ApiException e){balas(exchange,e.kode,Map.of("pesan",e.getMessage()));}
        catch(StokTidakCukupException e){balas(exchange,400,Map.of("pesan",e.getMessage()));}
        catch(IllegalArgumentException e){balas(exchange,400,Map.of("pesan","Data tidak valid: "+e.getMessage()));}
        catch(Exception e){balas(exchange,500,Map.of("pesan","Terjadi kesalahan server: "+e.getMessage()));}
    }

    private Map<String,Object> statusSetup(HttpExchange exchange){
        boolean setupRequired=!adaAdmin();
        return Map.of("setupRequired",setupRequired,
            "setupAllowed",setupRequired&&permintaanDariLoopback(exchange));
    }

    private synchronized Map<String,Object> buatAdminAwal(HttpExchange exchange) throws Exception {
        if(!permintaanDariLoopback(exchange))
            throw new ApiException(403,"Pembuatan akun pengelola awal hanya tersedia dari komputer ini");
        if(adaAdmin())
            throw new ApiException(403,"Setup akun pengelola awal hanya tersedia sebelum akun pengelola pertama dibuat");
        if(stafRepository.findById(ID_ADMIN_AWAL).isPresent())
            throw new ApiException(403,"ID akun pengelola awal sudah digunakan dan setup tidak dapat dilanjutkan");

        Map<String,Object> data=bacaObjek(exchange);
        LocalDate tanggalLahir;
        try{
            tanggalLahir=LocalDate.parse(teks(data,"tanggalLahir"));
        }catch(DateTimeException e){
            throw new ApiException(400,"Tanggal lahir tidak valid. Pilih tanggal lengkap.");
        }
        if(tanggalLahir.isAfter(LocalDate.now()))
            throw new ApiException(400,"Tanggal lahir tidak boleh di masa depan");
        if(tanggalLahir.isAfter(LocalDate.now().minusYears(17)))
            throw new ApiException(400,"Pengelola harus berusia sekurang-kurangnya 17 tahun");
        String telepon=normalisasiTeleponIndonesia(teks(data,"telepon"));
        String username=teks(data,"username");
        if(usernameSudahDipakai(username,null))
            throw new ApiException(409,"Username sudah digunakan. Pilih username lain.");
        String kataSandi=teks(data,"password");
        if(kataSandi.length()<8)
            throw new ApiException(400,"Kata sandi harus terdiri dari sedikitnya 8 karakter");
        if(!kataSandi.equals(teks(data,"konfirmasiPassword")))
            throw new ApiException(400,"Konfirmasi kata sandi tidak cocok");

        Admin admin=new Admin(ID_ADMIN_AWAL,teks(data,"nama"),telepon,tanggalLahir);
        admin.setUsername(username);
        admin.setHashKataSandi(PenghashSandi.buatHash(kataSandi));
        stafRepository.save(admin);
        return Map.of("id",admin.getId(),"nama",admin.getNama(),"username",admin.getUsername());
    }

    private boolean adaAdmin(){
        return stafRepository.findAll().stream().anyMatch(orang->"ADMIN".equals(orang.getPeran()));
    }

    private boolean permintaanDariLoopback(HttpExchange exchange){
        return exchange.getRemoteAddress()!=null&&exchange.getRemoteAddress().getAddress()!=null&&
            exchange.getRemoteAddress().getAddress().isLoopbackAddress();
    }

    private SesiPengguna autentikasi(HttpExchange exchange) throws ApiException{
        String token=exchange.getRequestHeaders().getFirst("Authorization");
        if(token!=null&&token.startsWith("Bearer "))token=token.substring(7);
        SesiPengguna pengguna=token==null?null:sesi.get(token);
        if(pengguna==null||pengguna.kedaluwarsa.isBefore(Instant.now())){
            if(token!=null)sesi.remove(token);
            throw new ApiException(401,"Sesi tidak valid atau sudah kedaluwarsa");
        }
        if(pengguna.orang.isWajibGantiKataSandi()&&
            !exchange.getRequestURI().getPath().equals("/api/account/password"))
            throw new ApiException(403,"Ganti kata sandi sebelum menggunakan aplikasi");
        return pengguna;
    }
    private void periksaPeran(SesiPengguna pengguna,String... peran) throws ApiException{
        if(Arrays.stream(peran).noneMatch(p->p.equals(pengguna.orang.getPeran())))throw new ApiException(403,"Anda tidak memiliki hak akses untuk operasi ini");
    }
    private Map<String,Object> login(HttpExchange exchange) throws Exception{
        Map<String,Object> body=bacaObjek(exchange);
        String username=teks(body,"username","");
        if(username.isBlank())throw new ApiException(401,"Username atau kata sandi salah");
        Orang orang=autentikasiService.masuk(username,String.valueOf(body.get("password")));
        if(orang==null)throw new ApiException(401,"Username atau kata sandi salah");
        String token=Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes(24));
        sesi.put(token,new SesiPengguna(orang,Instant.now().plus(Duration.ofHours(2))));
        Map<String,Object> hasil=new LinkedHashMap<>();
        hasil.put("token",token);hasil.put("id",orang.getId());hasil.put("nama",orang.getNama());
        hasil.put("username",orang.getUsername());
        hasil.put("peran",orang.getPeran());hasil.put("menu",orang.getMenuAkses());
        hasil.put("wajibGantiKataSandi",orang.isWajibGantiKataSandi());
        return hasil;
    }
    private Map<String,Object> gantiKataSandi(HttpExchange exchange)throws Exception{
        SesiPengguna pengguna=autentikasi(exchange);
        Map<String,Object> body=bacaObjek(exchange);
        String lama=teks(body,"kataSandiLama");
        String baru=teks(body,"kataSandiBaru");
        if(!pengguna.orang.verifikasiKataSandi(lama))
            throw new ApiException(400,"Kata sandi lama tidak sesuai");
        if(baru.length()<8)
            throw new ApiException(400,"Kata sandi baru harus terdiri dari sedikitnya 8 karakter");
        if(!baru.equals(teks(body,"konfirmasiKataSandi")))
            throw new ApiException(400,"Konfirmasi kata sandi tidak cocok");
        pengguna.orang.setHashKataSandi(PenghashSandi.buatHash(baru));
        pengguna.orang.setWajibGantiKataSandi(false);
        if(pengguna.orang instanceof Pendonor pendonor)pendonorRepository.save(pendonor);
        else stafRepository.save(pengguna.orang);
        return Map.of("pesan","Kata sandi berhasil diperbarui");
    }
    private Map<String,Object> detailSesi(HttpExchange exchange)throws ApiException{
        Orang orang=autentikasi(exchange).orang;
        return Map.of("id",orang.getId(),"nama",orang.getNama(),"username",orang.getUsername(),
            "peran",orang.getPeran(),"menu",orang.getMenuAkses());
    }
    private Map<String,Object> dasbor(HttpExchange exchange) throws ApiException{
        SesiPengguna pengguna=autentikasi(exchange);periksaPeran(pengguna,"ADMIN","PETUGAS_DONOR");
        List<ProdukDarah> daftarProduk=stokService.periksaKedaluwarsaDanAmbil(LocalDate.now());
        Map<String,Object> data=new LinkedHashMap<>();
        EnumMap<GolonganDarah,EnumMap<JenisProduk,Long>> jumlahTersedia=new EnumMap<>(GolonganDarah.class);
        for(GolonganDarah g:GolonganDarah.values()){
            EnumMap<JenisProduk,Long> jumlahPerJenis=new EnumMap<>(JenisProduk.class);
            for(JenisProduk jenis:JenisProduk.values())jumlahPerJenis.put(jenis,0L);
            jumlahTersedia.put(g,jumlahPerJenis);
        }
        for(ProdukDarah produk:daftarProduk)if(produk.getStatus()==StatusKantong.TERSEDIA){
            EnumMap<JenisProduk,Long> jumlahPerJenis=jumlahTersedia.get(produk.getGolonganDarah());
            JenisProduk jenis=produk.getJenisProduk();
            jumlahPerJenis.put(jenis,jumlahPerJenis.get(jenis)+1);
        }
        Map<String,Object> rekap=new LinkedHashMap<>();
        for(GolonganDarah g:GolonganDarah.values()){
            Map<String,Object> jumlahPerJenis=new LinkedHashMap<>();
            for(JenisProduk jenis:JenisProduk.values())jumlahPerJenis.put(jenis.name(),jumlahTersedia.get(g).get(jenis));
            rekap.put(g.name(),jumlahPerJenis);
        }
        data.put("rekap",rekap);data.put("alerts",stokService.getPeringatanStok(daftarProduk));
        data.put("mendekatiKedaluwarsa",stokService.cariMendekatiKedaluwarsa(14,daftarProduk).stream().map(this::ringkasProduk).toList());
        return data;
    }
    private Map<String,Object> pendonor(HttpExchange exchange) throws Exception{
        SesiPengguna pengguna=autentikasi(exchange);
        String path=exchange.getRequestURI().getPath();
        String method=exchange.getRequestMethod();
        String[] bagian=path.split("/");
        boolean koleksi=path.equals("/api/donors")||path.equals("/api/donors/");

        if(method.equals("GET")){
            periksaPeran(pengguna,"ADMIN","PETUGAS_DONOR","PENDONOR");
            if(koleksi){
                if(pengguna.orang instanceof Pendonor p){
                    Pendonor terbaru=pendonorRepository.findById(p.getId()).orElseThrow(()->new ApiException(404,"Pendonor tidak ditemukan"));
                    return Map.of("pendonor",List.of(ringkasPendonor(terbaru,
                        sesiRepository.findPendonorSudahDonor().contains(terbaru.getId()),
                        skriningPendonorRepository.findPendonorSudahSkrining().contains(terbaru.getId()))));
                }
                Set<String> sudahDonor=sesiRepository.findPendonorSudahDonor();
                Set<String> sudahSkrining=skriningPendonorRepository.findPendonorSudahSkrining();
                return Map.of("pendonor",pendonorRepository.findAll().stream()
                    .map(p->ringkasPendonor(p,sudahDonor.contains(p.getId()),
                        sudahSkrining.contains(p.getId()))).toList());
            }
            if(bagian.length==4&&bagian[3].startsWith("DNR-")){
                String id=bagian[3];
                if(pengguna.orang instanceof Pendonor&& !pengguna.orang.getId().equals(id))
                    throw new ApiException(403,"Pendonor hanya dapat melihat profilnya sendiri");
                Pendonor p=pendonorRepository.findById(id).orElseThrow(()->new ApiException(404,"Pendonor tidak ditemukan"));
                return ringkasPendonor(p,sesiRepository.findPendonorSudahDonor().contains(id),
                    skriningPendonorRepository.findPendonorSudahSkrining().contains(id));
            }
        }
        if(method.equals("POST")&&koleksi){
            periksaPeran(pengguna,"ADMIN","PETUGAS_DONOR");
            Map<String,Object>b=bacaObjek(exchange);
            Pendonor p=new Pendonor(PembuatId.buat("DNR"),teks(b,"nama"),normalisasiTeleponIndonesia(teks(b,"telepon")),LocalDate.parse(teks(b,"tanggalLahir")),GolonganDarah.valueOf(teks(b,"golonganDarah")),Double.parseDouble(teks(b,"beratKg")),teks(b,"alamat"));
            int usia=p.getUsia(LocalDate.now());
            if(usia<17||usia>60)throw new ApiException(400,"Usia pendonor saat pendaftaran harus 17-60 tahun");
            String kataSandi=teks(b,"password");
            if(kataSandi.length()<8)throw new ApiException(400,"Kata sandi awal harus terdiri dari sedikitnya 8 karakter");
            p.setHashKataSandi(PenghashSandi.buatHash(kataSandi));
            pendonorRepository.save(p);
            return ringkasPendonor(p);
        }
        if(method.equals("POST")&&bagian.length==5&&(bagian[4].equals("schedule")||bagian[4].equals("jadwal"))){
            periksaPeran(pengguna,"ADMIN","PETUGAS_DONOR","PENDONOR");
            String id=bagian[3];
            if(pengguna.orang instanceof Pendonor&& !pengguna.orang.getId().equals(id))
                throw new ApiException(403,"Pendonor hanya dapat menjadwalkan donasi untuk dirinya sendiri");
            Pendonor p=pendonorRepository.findById(id).orElseThrow(()->new ApiException(404,"Pendonor tidak ditemukan"));
            Map<String,Object> data=bacaObjek(exchange);
            LocalDate tanggalJadwal=LocalDate.parse(teks(data,"tanggalJadwal"));
            LocalDate hariIni=LocalDate.now();
            if(tanggalJadwal.isBefore(hariIni))
                throw new ApiException(400,"Tanggal booking tidak boleh berada di masa lalu");
            if(tanggalJadwal.isAfter(hariIni.plusDays(MAKS_HARI_BOOKING)))
                throw new ApiException(400,"Tanggal booking maksimal 60 hari dari hari ini");
            if(p.memilikiJadwalAktif(LocalDate.now()))
                throw new ApiException(400,"Anda sudah memiliki jadwal aktif. Silakan batalkan jadwal terlebih dahulu.");
            if(!p.isIntervalTerpenuhi(tanggalJadwal))
                throw new ApiException(400,"Interval donor terakhir 56 hari belum terpenuhi pada tanggal yang dipilih");
            p.jadwalkanDonor(tanggalJadwal);
            p.setIdRumahSakit(null);
            pendonorRepository.save(p);
            return ringkasPendonor(p);
        }
        if(method.equals("POST")&&bagian.length==6&&bagian[4].equals("schedule")&&bagian[5].equals("cancel")){
            periksaPeran(pengguna,"PENDONOR");
            String id=bagian[3];
            if(!pengguna.orang.getId().equals(id))
                throw new ApiException(403,"Pendonor hanya dapat membatalkan jadwalnya sendiri");
            Pendonor p=pendonorRepository.findById(id).orElseThrow(()->new ApiException(404,"Pendonor tidak ditemukan"));
            if(!p.memilikiJadwalAktif(LocalDate.now()))
                throw new ApiException(400,"Tidak ada jadwal aktif yang dapat dibatalkan");
            p.batalkanJadwal();
            pendonorRepository.save(p);
            return ringkasPendonor(p);
        }
        if(method.equals("PUT")&&bagian.length==4){
            periksaPeran(pengguna,"ADMIN","PETUGAS_DONOR");
            Pendonor lama=pendonorRepository.findById(bagian[3]).orElseThrow(()->new ApiException(404,"Pendonor tidak ditemukan"));
            Map<String,Object>b=bacaObjek(exchange);
            if(b.containsKey("nama"))lama.setNama(teks(b,"nama"));
            if(b.containsKey("telepon"))lama.setTelepon(normalisasiTeleponIndonesia(teks(b,"telepon")));
            if(b.containsKey("golonganDarah"))lama.setGolonganDarah(GolonganDarah.valueOf(teks(b,"golonganDarah")));
            if(b.containsKey("beratKg"))lama.setBeratKg(Double.parseDouble(teks(b,"beratKg")));
            if(b.containsKey("alamat"))lama.setAlamat(teks(b,"alamat"));
            if(b.containsKey("username")){
                String username=teks(b,"username");
                lama.setUsername(username);
                if(usernameSudahDipakai(username,lama.getId()))
                    throw new ApiException(409,"Username sudah digunakan. Pilih username lain.");
            }
            pendonorRepository.save(lama);
            return ringkasPendonor(lama);
        }
        if(method.equals("DELETE")&&bagian.length==4){
            periksaPeran(pengguna,"ADMIN");
            try{
                pendonorRepository.delete(bagian[3]);
            }catch(IllegalStateException e){
                if(e.getCause() instanceof java.sql.SQLException sql&&sql.getErrorCode()==19&&
                    sql.getMessage()!=null&&sql.getMessage().toLowerCase(Locale.ROOT).contains("foreign key"))
                    throw new ApiException(409,"Pendonor tidak dapat dihapus karena sudah memiliki riwayat donasi");
                throw e;
            }
            return Map.of("pesan","Data pendonor dihapus");
        }
        throw new ApiException(405,"Operasi pendonor tidak tersedia untuk peran atau alamat ini");
    }
    private Map<String,Object> daftarPendonor(HttpExchange exchange)throws Exception{
        Map<String,Object> body=bacaObjek(exchange);
        LocalDate tanggalLahir=LocalDate.parse(teks(body,"tanggalLahir"));
        String jenisKelamin=teks(body,"jenisKelamin");
        if(!Set.of("LAKI_LAKI","PEREMPUAN").contains(jenisKelamin))
            throw new ApiException(400,"Jenis kelamin harus laki-laki atau perempuan");
        Pendonor pendonor=new Pendonor(buatIdPendonorBaru(),teks(body,"nama"),
            normalisasiTeleponIndonesia(teks(body,"telepon")),tanggalLahir,
            jenisKelamin,teks(body,"alamat"));
        String username=teks(body,"username");
        pendonor.setUsername(username);
        if(usernameSudahDipakai(username,null))
            throw new ApiException(409,"Username sudah digunakan. Pilih username lain.");
        int usia=pendonor.getUsia(LocalDate.now());
        if(usia<17||usia>60)
            throw new ApiException(400,"Usia pendonor saat pendaftaran harus 17-60 tahun");
        String kataSandi=teks(body,"password");
        if(kataSandi.length()<8)
            throw new ApiException(400,"Kata sandi harus terdiri dari sedikitnya 8 karakter");
        pendonor.setHashKataSandi(PenghashSandi.buatHash(kataSandi));
        pendonorRepository.save(pendonor);
        return ringkasPendonor(pendonor);
    }
    private Map<String,Object> jadwal(HttpExchange exchange)throws Exception{
        SesiPengguna pengguna=autentikasi(exchange);
        String path=exchange.getRequestURI().getPath();
        String method=exchange.getRequestMethod();
        if(method.equals("GET")&&path.equals("/api/schedules")){
            periksaPeran(pengguna,"ADMIN","PETUGAS_DONOR");
            List<Map<String,Object>> daftar=pendonorRepository.findAll().stream()
                .filter(p->p.getTanggalJadwal()!=null&&
                    (p.getStatusJadwal()==StatusJadwal.DIAJUKAN||p.getStatusJadwal()==StatusJadwal.DIKONFIRMASI))
                .sorted(Comparator.comparing(Pendonor::getTanggalJadwal))
                .map(this::ringkasPendonor).toList();
            return Map.of("jadwal",daftar);
        }
        String[] bagian=path.split("/");
        if(method.equals("POST")&&bagian.length==5&&
            (bagian[4].equals("confirm")||bagian[4].equals("reject"))){
            periksaPeran(pengguna,"ADMIN","PETUGAS_DONOR");
            Pendonor p=pendonorRepository.findById(bagian[3])
                .orElseThrow(()->new ApiException(404,"Pendonor tidak ditemukan"));
            if(p.getStatusJadwal()!=StatusJadwal.DIAJUKAN||p.getTanggalJadwal()==null)
                throw new ApiException(400,"Jadwal tidak berstatus DIAJUKAN");
            Map<String,Object> data=bacaObjek(exchange);
            p.setStatusJadwal(bagian[4].equals("confirm")?StatusJadwal.DIKONFIRMASI:StatusJadwal.DITOLAK);
            p.setCatatanJadwal(teks(data,"catatan",""));
            pendonorRepository.save(p);
            return ringkasPendonor(p);
        }
        throw new ApiException(405,"Operasi jadwal tidak tersedia untuk peran atau alamat ini");
    }
    private Map<String,Object> lokasiDonor(HttpExchange exchange)throws ApiException{
        SesiPengguna pengguna=autentikasi(exchange);
        periksaPeran(pengguna,"ADMIN","PETUGAS_DONOR","PENDONOR");
        return Map.of("lokasiDonor",List.of());
    }
    private Map<String,Object> skrining(HttpExchange exchange)throws Exception{
        SesiPengguna pengguna=autentikasi(exchange);periksaPeran(pengguna,"ADMIN","PETUGAS_DONOR");
        Map<String,Object>b=bacaObjek(exchange);Pendonor p=pendonorRepository.findById(teks(b,"pendonorId")).orElseThrow(()->new ApiException(404,"Pendonor tidak ditemukan"));
        SkriningKesehatan h=new SkriningKesehatan(PembuatId.buat("SCR"),Double.parseDouble(teks(b,"beratKg")),Double.parseDouble(teks(b,"hemoglobin")),Integer.parseInt(teks(b,"sistolik")),Integer.parseInt(teks(b,"diastolik")),Boolean.parseBoolean(teks(b,"punyaPenyakitMenular","false")),Boolean.parseBoolean(teks(b,"sedangSakit","false")),Boolean.parseBoolean(teks(b,"hamilAtauMenyusui","false")));
        try{
            skriningService.evaluasi(p,h,LocalDate.now());
            skriningPendonorRepository.simpan(p.getId(),LocalDateTime.now());
            return Map.of("layak",true,"pesan","Pendonor dinyatakan layak.");
        }catch(PendonorTidakLayakException e){
            skriningPendonorRepository.simpan(p.getId(),LocalDateTime.now());
            return Map.of("layak",false,"pesan",e.getMessage());
        }
    }
    private Map<String,Object> donasi(HttpExchange exchange)throws Exception{
        SesiPengguna pengguna=autentikasi(exchange);periksaPeran(pengguna,"ADMIN","PETUGAS_DONOR");
        Map<String,Object>b=bacaObjek(exchange);PetugasDonor petugas;
        if(pengguna.orang instanceof PetugasDonor p)petugas=p;else petugas=new PetugasDonor(pengguna.orang.getId(),pengguna.orang.getNama(),pengguna.orang.getTelepon(),pengguna.orang.getTanggalLahir());
        SkriningKesehatan h=new SkriningKesehatan(PembuatId.buat("SCR"),Double.parseDouble(teks(b,"beratKg")),Double.parseDouble(teks(b,"hemoglobin")),Integer.parseInt(teks(b,"sistolik")),Integer.parseInt(teks(b,"diastolik")),Boolean.parseBoolean(teks(b,"punyaPenyakitMenular","false")),Boolean.parseBoolean(teks(b,"sedangSakit","false")),Boolean.parseBoolean(teks(b,"hamilAtauMenyusui","false")));
        try{SesiDonasi s=donasiService.catatDonasi(teks(b,"pendonorId"),h,petugas);return Map.of("pesan","Donasi berhasil dicatat","idSesi",s.getIdSesi());}
        catch(PendonorTidakLayakException e){skriningPendonorRepository.simpan(teks(b,"pendonorId"),LocalDateTime.now());return Map.of("layak",false,"pesan",e.getMessage());}
        catch(DataTidakValidException e){throw new ApiException(400,e.getMessage());}
    }
    private Map<String,Object> stok(HttpExchange exchange)throws Exception{
        SesiPengguna pengguna=autentikasi(exchange);periksaPeran(pengguna,"ADMIN");
        String path=exchange.getRequestURI().getPath();String method=exchange.getRequestMethod();
        if(method.equals("POST")&&path.equals("/api/stock/discard-expired")){stokService.periksaKedaluwarsaDanAmbil(LocalDate.now());int n=stokService.buangKedaluwarsa();return Map.of("pesan",n+" kantong dibuang");}
        String[] bagian=path.split("/");
        if(method.equals("DELETE")&&bagian.length==4&&bagian[1].equals("api")&&bagian[2].equals("stock")){
            String idKantong=bagian[3];
            ProdukDarah produk=produkRepository.findById(idKantong)
                .orElseThrow(()->new ApiException(404,"Kantong darah tidak ditemukan"));
            if(produk.getStatus()==StatusKantong.TERDISTRIBUSI)
                throw new ApiException(409,"Kantong yang sudah didistribusikan tidak dapat dihapus");
            try(Connection c=database.getConnection();
                PreparedStatement ps=c.prepareStatement("DELETE FROM produk_darah WHERE id_kantong=? AND status<>?")){
                ps.setString(1,idKantong);
                ps.setString(2,StatusKantong.TERDISTRIBUSI.name());
                if(ps.executeUpdate()!=1)
                    throw new ApiException(409,"Kantong tidak dapat dihapus karena status atau riwayatnya");
            }catch(SQLException e){
                throw new ApiException(409,"Kantong tidak dapat dihapus karena masih memiliki riwayat distribusi");
            }
            return Map.of("pesan","Kantong darah berhasil dihapus");
        }
        if(method.equals("POST")&&bagian.length==5&&bagian[1].equals("api")
                &&bagian[2].equals("stock")){
            if(bagian[4].equals("reserve"))return ubahCadanganKantong(bagian[3],true);
            if(bagian[4].equals("release-reservation"))return ubahCadanganKantong(bagian[3],false);
        }
        if(method.equals("GET")&&path.equals("/api/stock/export")){
            StringBuilder csv=new StringBuilder("idKantong,golonganDarah,jenisProduk,tanggalPengambilan,tanggalKedaluwarsa,volumeMl,status\n");
            for(ProdukDarah p:produkRepository.findAll())csv.append(p.getIdKantong()).append(',').append(p.getGolonganDarah().getLabel()).append(',').append(p.getJenisProduk()).append(',').append(p.getTanggalPengambilan()).append(',').append(p.getTanggalKedaluwarsa()).append(',').append(p.getVolumeMl()).append(',').append(p.getStatus()).append('\n');
            exchange.getResponseHeaders().set("Content-Type","text/csv; charset=UTF-8");exchange.sendResponseHeaders(200,csv.length());try(OutputStream o=exchange.getResponseBody()){o.write(csv.toString().getBytes(StandardCharsets.UTF_8));}return null;
        }
        if(method.equals("GET")&&path.equals("/api/stock")){
            List<ProdukDarah> produk=stokService.periksaKedaluwarsaDanAmbil(LocalDate.now());
            Map<String,String> pemilik=produkRepository.findNamaPendonorByIdKantong();
            List<Map<String,Object>> data=new ArrayList<>();
            for(ProdukDarah p:produk)data.add(ringkasProduk(p,pemilik.get(p.getIdKantong())));
            return Map.of("produk",data);
        }
        throw new ApiException(400,"Operasi stok tidak didukung");
    }
    private Map<String,Object> ubahCadanganKantong(String idKantong,boolean cadangkan)throws ApiException{
        LocalDate hariIni=LocalDate.now();
        stokService.periksaKedaluwarsaDanAmbil(hariIni);
        ProdukDarah produk=produkRepository.findById(idKantong)
            .orElseThrow(()->new ApiException(404,"Kantong darah tidak ditemukan"));
        boolean berhasil=cadangkan
            ?produkRepository.cadangkan(idKantong,hariIni)
            :produkRepository.lepaskanCadangan(idKantong,hariIni);
        if(!berhasil){
            produk=produkRepository.findById(idKantong)
                .orElseThrow(()->new ApiException(404,"Kantong darah tidak ditemukan"));
            if(cadangkan&&produk.getStatus()!=StatusKantong.TERSEDIA)
                throw new ApiException(409,"Kantong hanya dapat dicadangkan jika statusnya tersedia");
            if(!cadangkan&&produk.getStatus()!=StatusKantong.DICADANGKAN)
                throw new ApiException(409,"Kantong tidak sedang dicadangkan");
            throw new ApiException(409,"Kantong kedaluwarsa tidak dapat diubah statusnya");
        }
        produk=produkRepository.findById(idKantong)
            .orElseThrow(()->new ApiException(404,"Kantong darah tidak ditemukan"));
        return Map.of("pesan",cadangkan?"Kantong berhasil dicadangkan":"Cadangan kantong berhasil dilepas",
            "produk",ringkasProduk(produk));
    }
    private Map<String,Object> rumahSakit(HttpExchange exchange)throws Exception{
        SesiPengguna pengguna=autentikasi(exchange);periksaPeran(pengguna,"ADMIN");
        String path=exchange.getRequestURI().getPath();
        String[] bagian=path.split("/");
        boolean koleksi=path.equals("/api/hospitals")||path.equals("/api/hospitals/");
        String method=exchange.getRequestMethod();
        if(method.equals("GET")&&koleksi)
            return Map.of("rumahSakit",rumahSakitRepository.findAll().stream().map(this::ringkasRumahSakit).toList());
        if(method.equals("POST")&&koleksi){
            Map<String,Object>b=bacaObjek(exchange);
            String nama=teks(b,"nama").trim();
            if(rumahSakitRepository.namaSudahDipakai(nama,""))
                throw new ApiException(409,"Nama rumah sakit sudah digunakan");
            RumahSakit r=new RumahSakit(PembuatId.buat("HSP"),nama,teks(b,"alamat"),
                teks(b,"kota"),normalisasiNomorTeleponIndonesia(teks(b,"telepon")),
                teks(b,"namaPenanggungJawab"),true);
            rumahSakitRepository.save(r);
            return ringkasRumahSakit(r);
        }
        if(bagian.length==4){
            RumahSakit rumah=rumahSakitRepository.findById(bagian[3]).orElseThrow(()->new ApiException(404,"Rumah sakit tidak ditemukan"));
            if(method.equals("GET"))return ringkasRumahSakit(rumah);
            if(method.equals("PUT")){
                Map<String,Object>b=bacaObjek(exchange);
                String nama=teks(b,"nama").trim();
                if(rumahSakitRepository.namaSudahDipakai(nama,rumah.getIdRumahSakit()))
                    throw new ApiException(409,"Nama rumah sakit sudah digunakan");
                rumah.setNama(nama);
                rumah.setAlamat(teks(b,"alamat"));
                rumah.setKota(teks(b,"kota"));
                rumah.setTelepon(normalisasiNomorTeleponIndonesia(teks(b,"telepon")));
                rumah.setNamaPenanggungJawab(teks(b,"namaPenanggungJawab"));
                if(b.containsKey("aktif"))rumah.setAktif(booleanWajib(b,"aktif"));
                rumahSakitRepository.save(rumah);
                return ringkasRumahSakit(rumah);
            }
            if(method.equals("DELETE")){
                if(!rumahSakitRepository.deleteIfUnused(rumah.getIdRumahSakit()))
                    throw new ApiException(409,
                        "Rumah sakit memiliki data pendonor, staf, atau permintaan. Nonaktifkan untuk menyimpan data terkait.");
                return Map.of("pesan","Rumah sakit berhasil dihapus");
            }
        }
        throw new ApiException(405,"Operasi rumah sakit tidak tersedia");
    }
    private Map<String,Object> staf(HttpExchange exchange)throws Exception{
        SesiPengguna pengguna=autentikasi(exchange);periksaPeran(pengguna,"ADMIN");
        String path=exchange.getRequestURI().getPath();
        boolean koleksi=path.equals("/api/staff")||path.equals("/api/staff/");
        String method=exchange.getRequestMethod();
        if(method.equals("GET")&&koleksi)
            return Map.of("staf",stafRepository.findAll().stream().map(this::ringkasStaf).toList());
        if(method.equals("POST")&&koleksi){
            Map<String,Object> body=bacaObjek(exchange);
            String peran=peranStafBaru(teks(body,"peran"));
            String idRumahSakit=idRumahSakitStaf(body,peran,null);
            Orang staf=buatObjekStaf(buatIdStafBaru(),teks(body,"nama"),normalisasiTeleponIndonesia(teks(body,"telepon")),
                tanggalLahirStaf(body,null),peran,idRumahSakit);
            Object nilaiUsername=body.get("username");
            if(nilaiUsername!=null&&!nilaiUsername.toString().isBlank()){
                String username=teks(body,"username");
                staf.setUsername(username);
                if(usernameSudahDipakai(username,null))
                    throw new ApiException(409,"Username sudah digunakan. Pilih username lain.");
            }
            String password=kataSandiStaf(body);
            if(password.length()<8)throw new ApiException(400,"Kata sandi harus terdiri dari sedikitnya 8 karakter");
            staf.setHashKataSandi(PenghashSandi.buatHash(password));
            staf.setWajibGantiKataSandi(body.containsKey("wajibGantiKataSandi")
                ?booleanWajib(body,"wajibGantiKataSandi"):true);
            stafRepository.save(staf);
            return ringkasStaf(staf);
        }
        String[] bagian=path.split("/");
        if(method.equals("PUT")&&bagian.length==4){
            Orang lama=stafRepository.findById(bagian[3])
                .orElseThrow(()->new ApiException(404,"Akun staf tidak ditemukan"));
            Map<String,Object> body=bacaObjek(exchange);
            String peran=peranStaf(body.containsKey("peran")?teks(body,"peran"):lama.getPeran());
            if(!peran.equals(lama.getPeran()))
                throw new ApiException(400,"Peran akun tidak dapat diubah setelah dibuat");
            String nama=body.containsKey("nama")?teks(body,"nama"):lama.getNama();
            String telepon=body.containsKey("telepon")?normalisasiTeleponIndonesia(teks(body,"telepon")):lama.getTelepon();
            String idRumahSakit=idRumahSakitStaf(body,peran,lama);
            Orang terbaru=buatObjekStaf(lama.getId(),nama,telepon,tanggalLahirStaf(body,lama),
                peran,idRumahSakit);
            String username=body.containsKey("username")&&!teks(body,"username","").isBlank()
                ?teks(body,"username"):lama.getUsername();
            terbaru.setUsername(username);
            if(usernameSudahDipakai(username,lama.getId()))
                throw new ApiException(409,"Username sudah digunakan. Pilih username lain.");
            boolean reset=memintaResetKataSandi(body);
            if(reset){
                String password=kataSandiStaf(body);
                if(password.length()<8)throw new ApiException(400,"Kata sandi harus terdiri dari sedikitnya 8 karakter");
                terbaru.setHashKataSandi(PenghashSandi.buatHash(password));
            }else terbaru.setHashKataSandi(lama.getHashKataSandi());
            terbaru.setWajibGantiKataSandi(body.containsKey("wajibGantiKataSandi")
                ?booleanWajib(body,"wajibGantiKataSandi"):reset||lama.isWajibGantiKataSandi());
            stafRepository.save(terbaru);
            return ringkasStaf(terbaru);
        }
        if(method.equals("DELETE")&&bagian.length==4){
            if(bagian[3].equals(pengguna.orang.getId()))
                throw new ApiException(409,"Akun yang sedang digunakan tidak dapat dihapus");
            Orang lama=stafRepository.findById(bagian[3])
                .orElseThrow(()->new ApiException(404,"Akun staf tidak ditemukan"));
            try{
                stafRepository.delete(lama.getId());
            }catch(IllegalStateException e){
                throw new ApiException(409,"Akun staf tidak dapat dihapus karena masih memiliki riwayat donasi atau distribusi");
            }
            return Map.of("pesan","Akun staf berhasil dihapus");
        }
        throw new ApiException(405,"Operasi akun staf tidak tersedia");
    }
    private Map<String,Object> permintaan(HttpExchange exchange)throws Exception{
        SesiPengguna pengguna=autentikasi(exchange);String path=exchange.getRequestURI().getPath();String method=exchange.getRequestMethod();
        if(path.equals("/api/requests/queue")){
            if(!method.equals("GET"))throw new ApiException(405,"Antrean hanya dapat dilihat dengan GET");
            periksaPeran(pengguna,"ADMIN","PETUGAS_RS");
            List<Map<String,Object>> antrean=new ArrayList<>();
            List<PermintaanDarah> terurut=new ArrayList<>(distribusiService.getAntrean());
            terurut.sort(Comparator.naturalOrder());
            if(pengguna.orang instanceof PetugasRS rs)
                terurut.removeIf(r->!r.getRumahSakit().getIdRumahSakit().equals(rs.getIdRumahSakit()));
            int jumlahAntrean=terurut.size();
            for(int i=0;i<terurut.size();i++){
                PermintaanDarah r=terurut.get(i);
                Map<String,Object> ringkasan=ringkasPermintaan(r);
                ringkasan.put("posisiAntrean",i+1);
                ringkasan.put("totalAntrean",jumlahAntrean);
                antrean.add(ringkasan);
            }
            return Map.of("antrean",antrean);
        }
        String[] bagian=path.split("/");
        if(method.equals("DELETE")&&bagian.length==4&&bagian[1].equals("api")&&bagian[2].equals("requests")){
            periksaPeran(pengguna,"ADMIN");
            PermintaanDarah permintaan=permintaanRepository.findById(bagian[3])
                .orElseThrow(()->new ApiException(404,"Permintaan tidak ditemukan"));
            if(permintaan.getJumlahTerpenuhi()>0||permintaan.getStatus()==StatusPermintaan.TERPENUHI
                    ||permintaan.getStatus()==StatusPermintaan.SEBAGIAN)
                throw new ApiException(409,"Permintaan yang sudah diproses atau sebagian terpenuhi tidak dapat dihapus");
            distribusiService.hapusPermintaanManual(bagian[3]);
            return Map.of("pesan","Permintaan berhasil dihapus");
        }
        if(method.equals("POST")&&bagian.length==5&&bagian[4].equals("reject")){
            periksaPeran(pengguna,"ADMIN");
            Map<String,Object> body=bacaObjek(exchange);
            String alasan=teks(body,"alasan");
            Admin admin=pengguna.orang instanceof Admin a?a:new Admin(pengguna.orang.getId(),
                pengguna.orang.getNama(),pengguna.orang.getTelepon(),pengguna.orang.getTanggalLahir());
            return ringkasPermintaan(distribusiService.tolakPermintaan(bagian[3],alasan,admin));
        }
        if(!path.equals("/api/requests"))throw new ApiException(404,"Endpoint permintaan tidak ditemukan");
        if(method.equals("POST")){
            periksaPeran(pengguna,"PETUGAS_RS");Map<String,Object>b=bacaObjek(exchange);
            String idRumah=((PetugasRS)pengguna.orang).getIdRumahSakit();
            RumahSakit rumah=rumahSakitRepository.findById(idRumah).orElseThrow(()->new ApiException(404,"Rumah sakit tidak ditemukan"));
            if(!rumah.isAktif())throw new ApiException(403,"Rumah sakit akun ini sedang nonaktif");
            String prioritas=teks(b,"prioritas","BIASA").toUpperCase(Locale.ROOT);
            if(!Set.of("KRITIS","DARURAT","BIASA").contains(prioritas))
                throw new ApiException(400,"Prioritas harus KRITIS, DARURAT, atau BIASA");
            int jumlah;
            try{jumlah=Integer.parseInt(teks(b,"jumlah"));}catch(Exception e){throw new ApiException(400,"Jumlah kantong harus berupa angka");}
            if(jumlah<=0)throw new ApiException(400,"Jumlah kantong harus lebih dari nol");
            PermintaanDarah r=new PermintaanDarah(PembuatId.buat("REQ"),rumah,GolonganDarah.valueOf(teks(b,"golonganDarah")),JenisProduk.valueOf(teks(b,"jenisProduk")),jumlah,PrioritasPermintaan.valueOf(prioritas),LocalDateTime.now(),teks(b,"catatanKlinis",""));
            distribusiService.ajukanPermintaan(r);return ringkasPermintaan(r);
        }
        if(method.equals("GET")){
            periksaPeran(pengguna,"PETUGAS_RS");
            PetugasRS rs=(PetugasRS)pengguna.orang;
            List<Map<String,Object>> data=new ArrayList<>();
            for(PermintaanDarah r:permintaanRepository.findAll())
                if(r.getRumahSakit().getIdRumahSakit().equals(rs.getIdRumahSakit()))data.add(ringkasPermintaan(r));
            return Map.of("permintaan",data);
        }
        throw new ApiException(405,"Operasi permintaan tidak tersedia untuk peran atau alamat ini");
    }
    private Map<String,Object> kandidatDistribusi(HttpExchange exchange)throws ApiException{
        SesiPengguna pengguna=autentikasi(exchange);periksaPeran(pengguna,"ADMIN");
        String[] bagian=exchange.getRequestURI().getPath().split("/");
        if(bagian.length!=6||!bagian[5].equals("candidates"))
            throw new ApiException(404,"Alamat daftar kantong kompatibel tidak ditemukan");
        List<ProdukDarah> produk=distribusiService.cariKantongKompatibel(bagian[4]);
        Map<String,String> pemilik=produkRepository.findNamaPendonorByIdKantong();
        return Map.of("kantong",produk.stream()
            .map(p->ringkasProduk(p,pemilik.get(p.getIdKantong()))).toList());
    }
    private Map<String,Object> prosesDistribusi(HttpExchange exchange)throws Exception{
        SesiPengguna pengguna=autentikasi(exchange);periksaPeran(pengguna,"ADMIN");
        Admin admin=pengguna.orang instanceof Admin a?a:new Admin(pengguna.orang.getId(),pengguna.orang.getNama(),pengguna.orang.getTelepon(),pengguna.orang.getTanggalLahir());
        Map<String,Object> body=bacaObjekOpsional(exchange);
        HasilDistribusi hasil;
        if(body.containsKey("idKantong")){
            if(!body.containsKey("idPermintaan"))
                throw new ApiException(400,"ID permintaan wajib untuk distribusi manual");
            Object nilai=body.get("idKantong");
            if(!(nilai instanceof List<?> daftar))
                throw new ApiException(400,"Daftar ID kantong untuk distribusi manual tidak valid");
            List<String> idKantong=new ArrayList<>();
            for(Object item:daftar){
                if(!(item instanceof String id)||id.isBlank())
                    throw new ApiException(400,"Setiap ID kantong harus berupa teks yang valid");
                idKantong.add(id);
            }
            hasil=distribusiService.prosesPermintaanDenganKantong(
                teks(body,"idPermintaan"),idKantong,admin);
        }else if(body.containsKey("idPermintaan")){
            hasil=distribusiService.prosesPermintaan(teks(body,"idPermintaan"),admin);
        }else{
            hasil=distribusiService.prosesBerikutnyaDenganHasil(admin);
        }
        return ringkasHasilDistribusi(hasil);
    }
    private Map<String,Object> riwayat(HttpExchange exchange)throws ApiException{
        Orang orang=autentikasi(exchange).orang;
        String query=exchange.getRequestURI().getRawQuery();
        String jenis="donation";
        if(query!=null)for(String bagian:query.split("&")){
            String[] pasangan=bagian.split("=",2);
            if(pasangan.length==2&&pasangan[0].equals("type"))jenis=java.net.URLDecoder.decode(pasangan[1],StandardCharsets.UTF_8);
        }
        if(!jenis.equals("donation")&&!jenis.equals("distribution"))throw new ApiException(400,"Jenis riwayat harus donation atau distribution");
        if(jenis.equals("distribution")){
            if(orang instanceof Pendonor)return Map.of("riwayat",distribusiRepository.findPerjalananPendonor(orang.getId()));
            List<Map<String,Object>> data=distribusiRepository.findAll();
            if(orang instanceof PetugasRS rs)data=data.stream()
                .filter(item->rs.getIdRumahSakit().equals(item.get("idRumahSakit"))).toList();
            return Map.of("riwayat",data);
        }
        List<Map<String,Object>> data=new ArrayList<>();
        for(SesiDonasi s:sesiRepository.findAll()){
            if(orang instanceof Pendonor&&!s.getPendonor().getId().equals(orang.getId()))continue;
            data.add(Map.of("idSesi",s.getIdSesi(),"tanggalSesi",s.getTanggalSesi().toString(),
                "idPendonor",s.getPendonor().getId(),"pendonor",s.getPendonor().getNama()));
        }
        if(orang instanceof PetugasRS)data.clear();
        return Map.of("riwayat",data);
    }

    public void layaniStatis(HttpExchange exchange)throws IOException{
        String path=exchange.getRequestURI().getPath();
        if(path.equals("/")||path.isBlank())path="/index.html";
        String jalurRelatif=path.substring(1).replace('\\','/');
        Path nama;
        try{nama=Path.of(jalurRelatif).normalize();}
        catch(InvalidPathException e){balasString(exchange,404,"Tidak ditemukan","text/plain");return;}
        if(nama.isAbsolute()||nama.startsWith("..")){balasString(exchange,404,"Tidak ditemukan","text/plain");return;}
        String sumber="static/"+nama.toString().replace('\\','/');
        String pathKecil=path.toLowerCase(Locale.ROOT);
        String mime=pathKecil.endsWith(".html")?"text/html":pathKecil.endsWith(".css")?"text/css":pathKecil.endsWith(".js")?"text/javascript":pathKecil.endsWith(".svg")?"image/svg+xml":pathKecil.endsWith(".png")?"image/png":pathKecil.endsWith(".webp")?"image/webp":pathKecil.endsWith(".jpg")||pathKecil.endsWith(".jpeg")?"image/jpeg":pathKecil.endsWith(".json")?"application/json":pathKecil.endsWith(".woff2")?"font/woff2":"application/octet-stream";
        String charset=mime.startsWith("text/")||mime.equals("application/json")?"; charset=UTF-8":"";
        exchange.getResponseHeaders().set("Content-Type",mime+charset);
        if(pathKecil.endsWith(".js")||pathKecil.endsWith(".css"))
            exchange.getResponseHeaders().set("Cache-Control","no-store");
        else if(mime.startsWith("image/"))
            exchange.getResponseHeaders().set("Cache-Control","public, max-age=86400");
        try(InputStream berkas=getClass().getClassLoader().getResourceAsStream(sumber)){
            if(berkas==null){balasString(exchange,404,"Tidak ditemukan","text/plain");return;}
            byte[] data=berkas.readAllBytes();exchange.sendResponseHeaders(200,data.length);
            try(OutputStream o=exchange.getResponseBody()){o.write(data);}
        }
    }
    private Map<String,Object>bacaObjek(HttpExchange exchange)throws IOException,ApiException{
        return bacaObjek(exchange,false);
    }
    private Map<String,Object>bacaObjekOpsional(HttpExchange exchange)throws IOException,ApiException{
        return bacaObjek(exchange,true);
    }
    private Map<String,Object>bacaObjek(HttpExchange exchange,boolean bolehKosong)throws IOException,ApiException{
        InputStream input=exchange.getRequestBody();byte[] data=input.readNBytes(128*1024);
        if(data.length==0&&bolehKosong)return new LinkedHashMap<>();
        if(data.length==128*1024)throw new ApiException(413,"Ukuran permintaan terlalu besar");
        Object value=JsonReader.baca(new String(data,StandardCharsets.UTF_8));if(!(value instanceof Map<?,?>m))throw new ApiException(400,"Body harus berupa objek JSON");
        Map<String,Object> out=new LinkedHashMap<>();m.forEach((k,v)->out.put(String.valueOf(k),v));return out;
    }
    private void balas(HttpExchange exchange,int status,Map<String,Object> hasil)throws IOException{
        if(hasil==null)return;
        byte[] data=JsonWriter.tulis(hasil).getBytes(StandardCharsets.UTF_8);exchange.getResponseHeaders().set("Content-Type","application/json; charset=UTF-8");exchange.sendResponseHeaders(status,data.length);try(OutputStream o=exchange.getResponseBody()){o.write(data);}
    }
    private void balasString(HttpExchange exchange,int status,String teks,String tipe)throws IOException{byte[]d=teks.getBytes(StandardCharsets.UTF_8);exchange.getResponseHeaders().set("Content-Type",tipe+"; charset=UTF-8");exchange.sendResponseHeaders(status,d.length);try(OutputStream o=exchange.getResponseBody()){o.write(d);}}
    private static String teks(Map<String,Object>b,String k){Object v=b.get(k);if(v==null||v.toString().isBlank())throw new IllegalArgumentException(k+" wajib diisi");return v.toString();}
    private static String teks(Map<String,Object>b,String k,String fallback){Object v=b.get(k);return v==null?fallback:v.toString();}
    private String peranStaf(String peran){
        if(!Set.of("ADMIN","PETUGAS_DONOR","PETUGAS_RS").contains(peran))
            throw new IllegalArgumentException("Peran staf harus ADMIN, PETUGAS_DONOR, atau PETUGAS_RS");
        return peran;
    }
    private String peranStafBaru(String peran){
        if(!Set.of("ADMIN","PETUGAS_DONOR","PETUGAS_RS").contains(peran))
            throw new IllegalArgumentException("Peran akun baru harus ADMIN, PETUGAS_DONOR, atau PETUGAS_RS");
        return peran;
    }
    private boolean memintaResetKataSandi(Map<String,Object> body){
        return body.containsKey("password")||body.containsKey("kataSandi");
    }
    private String kataSandiStaf(Map<String,Object> body){
        return teks(body,body.containsKey("password")?"password":"kataSandi");
    }
    private boolean usernameSudahDipakai(String username,String idDikecualikan){
        return stafRepository.usernameSudahDipakai(username,idDikecualikan)||
            pendonorRepository.usernameSudahDipakai(username,idDikecualikan);
    }
    private String idRumahSakitStaf(Map<String,Object> body,String peran,Orang lama)throws ApiException{
        if(!peran.equals("PETUGAS_RS"))return null;
        String idRumahSakit;
        if(body.containsKey("idRumahSakit"))idRumahSakit=teks(body,"idRumahSakit");
        else if(lama instanceof PetugasRS rs)idRumahSakit=rs.getIdRumahSakit();
        else throw new IllegalArgumentException("idRumahSakit wajib diisi untuk PETUGAS_RS");
        RumahSakit rumah=rumahSakitRepository.findById(idRumahSakit)
            .orElseThrow(()->new ApiException(400,"Rumah sakit PETUGAS_RS tidak ditemukan"));
        boolean memakaiRumahSakitSama=lama instanceof PetugasRS petugasRs&&
            petugasRs.getIdRumahSakit().equals(idRumahSakit);
        if(!rumah.isAktif()&&!memakaiRumahSakitSama)
            throw new ApiException(400,"Pilih rumah sakit yang masih aktif");
        return idRumahSakit;
    }
    private LocalDate tanggalLahirStaf(Map<String,Object> body,Orang lama){
        if(!body.containsKey("tanggalLahir")){
            if(lama!=null)return lama.getTanggalLahir();
            throw new IllegalArgumentException("tanggalLahir wajib diisi");
        }
        LocalDate tanggalLahir=LocalDate.parse(teks(body,"tanggalLahir"));
        if(tanggalLahir.isAfter(LocalDate.now()))
            throw new IllegalArgumentException("Tanggal lahir tidak boleh di masa depan");
        if(tanggalLahir.isAfter(LocalDate.now().minusYears(17)))
            throw new IllegalArgumentException("Staf harus berusia sekurang-kurangnya 17 tahun");
        return tanggalLahir;
    }
    private Orang buatObjekStaf(String id,String nama,String telepon,LocalDate tanggalLahir,
                                String peran,String idRumahSakit){
        return switch(peran){
            case "ADMIN"->new Admin(id,nama,telepon,tanggalLahir);
            case "PETUGAS_DONOR"->new PetugasDonor(id,nama,telepon,tanggalLahir);
            case "PETUGAS_RS"->new PetugasRS(id,nama,telepon,tanggalLahir,idRumahSakit);
            default->throw new IllegalArgumentException("Peran staf tidak valid");
        };
    }
    private String buatIdStafBaru(){
        String id;
        do{id=PembuatId.buat("STF");}
        while(stafRepository.findById(id).isPresent());
        return id;
    }
    private String buatIdPendonorBaru(){
        String id;
        do{id=PembuatId.buat("DNR");}
        while(pendonorRepository.findById(id).isPresent());
        return id;
    }
    private boolean booleanWajib(Map<String,Object> body,String kunci){
        Object nilai=body.get(kunci);
        if(!(nilai instanceof Boolean hasil))
            throw new IllegalArgumentException(kunci+" harus berupa nilai boolean");
        return hasil;
    }
    private String normalisasiTeleponIndonesia(String input){
        String nomor=normalisasiNomorTeleponIndonesia(input);
        if(!nomor.matches("08[1-9][0-9]{7,10}"))
            throw new IllegalArgumentException("Nomor HP harus memakai format Indonesia yang valid");
        return nomor;
    }
    private String normalisasiNomorTeleponIndonesia(String input){
        if(input==null||input.isBlank())throw new IllegalArgumentException("Nomor telepon wajib diisi");
        String nomor=input.trim();
        if(!nomor.matches("[+0-9\\s()\\-]+"))
            throw new IllegalArgumentException("Nomor telepon hanya boleh berisi angka, spasi, tanda +, tanda kurung, atau strip");
        nomor=nomor.replaceAll("[\\s()\\-]","");
        if(nomor.startsWith("+62"))nomor="0"+nomor.substring(3);
        else if(nomor.startsWith("62"))nomor="0"+nomor.substring(2);
        if(!nomor.matches("0[0-9]{7,14}"))
            throw new IllegalArgumentException("Nomor telepon Indonesia tidak valid");
        return nomor;
    }
    private static byte[] randomBytes(int n){byte[]b=new byte[n];new SecureRandom().nextBytes(b);return b;}
    private Map<String,Object>ringkasRumahSakit(RumahSakit rumah){
        Map<String,Object> ringkasan=new LinkedHashMap<>();
        ringkasan.put("idRumahSakit",rumah.getIdRumahSakit());
        ringkasan.put("nama",rumah.getNama());
        ringkasan.put("alamat",rumah.getAlamat());
        ringkasan.put("kota",rumah.getKota());
        ringkasan.put("telepon",rumah.getTelepon());
        ringkasan.put("namaPenanggungJawab",rumah.getNamaPenanggungJawab());
        ringkasan.put("aktif",rumah.isAktif());
        return ringkasan;
    }
    private Map<String,Object>ringkasPendonor(Pendonor p){
        return ringkasPendonor(p,sesiRepository.findPendonorSudahDonor().contains(p.getId()),
            skriningPendonorRepository.findPendonorSudahSkrining().contains(p.getId()));
    }
    private Map<String,Object>ringkasPendonor(Pendonor p,boolean sudahDonor,boolean sudahSkrining){
        Map<String,Object>m=new LinkedHashMap<>();
        m.put("id",p.getId());m.put("nama",p.getNama());m.put("telepon",p.getTelepon());
        m.put("username",p.getUsername());
        m.put("tanggalLahir",p.getTanggalLahir().toString());m.put("jenisKelamin",p.getJenisKelamin());
        m.put("golonganDarah",p.getGolonganDarah()==null?null:p.getGolonganDarah().name());
        m.put("beratKg",p.getBeratKg());m.put("tanggalDonorTerakhir",p.getTanggalDonorTerakhir()==null?null:p.getTanggalDonorTerakhir().toString());
        m.put("jumlahDonor",p.getJumlahDonor());
        m.put("statusDonor",sudahDonor?"SUDAH_DONOR":"BELUM_DONOR");
        m.put("statusSkrining",sudahSkrining?"SUDAH_SCREENING":"BELUM_SCREENING");
        m.put("pernahSkrining",sudahSkrining);
        m.put("interval56Terpenuhi",p.isIntervalTerpenuhi(LocalDate.now()));
        m.put("alamat",p.getAlamat());m.put("tanggalJadwal",p.getTanggalJadwal()==null?null:p.getTanggalJadwal().toString());
        m.put("statusJadwal",p.getStatusJadwal()==null?null:p.getStatusJadwal().name());
        m.put("catatanJadwal",p.getCatatanJadwal());m.put("idRumahSakit",p.getIdRumahSakit());
        return m;
    }
    private Map<String,Object>ringkasStaf(Orang orang){
        Map<String,Object> ringkasan=new LinkedHashMap<>();
        ringkasan.put("idStaf",orang.getId());
        ringkasan.put("nama",orang.getNama());
        ringkasan.put("username",orang.getUsername());
        ringkasan.put("telepon",orang.getTelepon());
        ringkasan.put("tanggalLahir",orang.getTanggalLahir().toString());
        ringkasan.put("peran",orang.getPeran());
        ringkasan.put("idRumahSakit",orang instanceof PetugasRS rs?rs.getIdRumahSakit():null);
        ringkasan.put("wajibGantiKataSandi",orang.isWajibGantiKataSandi());
        return ringkasan;
    }
    private Map<String,Object>ringkasProduk(ProdukDarah p){return ringkasProduk(p,null);}
    private Map<String,Object>ringkasProduk(ProdukDarah p,String namaPendonor){
        Map<String,Object>m=new LinkedHashMap<>();
        m.put("idKantong",p.getIdKantong());m.put("namaPendonor",namaPendonor);
        m.put("golonganDarah",p.getGolonganDarah().name());m.put("jenisProduk",p.getJenisProduk().name());
        m.put("tanggalPengambilan",p.getTanggalPengambilan().toString());
        m.put("tanggalKedaluwarsa",p.getTanggalKedaluwarsa().toString());
        m.put("volumeMl",p.getVolumeMl());m.put("status",p.getStatus().name());
        m.put("sisaHari",p.getSisaHari(LocalDate.now()));return m;
    }
    private Map<String,Object>ringkasHasilDistribusi(HasilDistribusi hasil){PermintaanDarah r=hasil.permintaan();Map<String,Object>m=new LinkedHashMap<>();m.put("idPermintaan",r.getIdPermintaan());m.put("jumlahDialokasikan",hasil.jumlahDialokasikan());m.put("jumlahTerpenuhi",r.getJumlahTerpenuhi());m.put("jumlah",r.getJumlah());m.put("status",r.getStatus().name());m.put("idKantong",hasil.idKantong());return m;}
    private Map<String,Object>ringkasPermintaan(PermintaanDarah r){Map<String,Object>m=new LinkedHashMap<>();m.put("idPermintaan",r.getIdPermintaan());m.put("rumahSakit",r.getRumahSakit().getNama());m.put("golonganDarah",r.getGolonganDarah().name());m.put("jenisProduk",r.getJenisProduk().name());m.put("jumlah",r.getJumlah());m.put("jumlahTerpenuhi",r.getJumlahTerpenuhi());m.put("prioritas",r.getPrioritas().name());m.put("status",r.getStatus().name());m.put("alasanPenolakan",r.getAlasanPenolakan());m.put("waktuPermintaan",r.getWaktuPermintaan().toString());m.put("catatanKlinis",r.getCatatanKlinis());return m;}
    private record SesiPengguna(Orang orang,Instant kedaluwarsa){}
    private static class ApiException extends Exception{final int kode;ApiException(int kode,String pesan){super(pesan);this.kode=kode;}}
}
