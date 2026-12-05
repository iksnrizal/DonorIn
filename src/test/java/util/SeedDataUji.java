package util;

import model.*;
import repository.PendonorRepository;
import repository.ProdukDarahRepository;
import repository.RumahSakitRepository;
import repository.StafRepository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Random;

/** Fixture akun dan stok untuk tes; tidak dipakai oleh aplikasi. */
public final class SeedDataUji {
    private SeedDataUji() {}

    public static void buatJikaKosong(PengelolaDatabase database) {
        PendonorRepository pendonor = new PendonorRepository(database);
        RumahSakitRepository rumah = new RumahSakitRepository(database);
        StafRepository staf = new StafRepository(database);
        ProdukDarahRepository produk = new ProdukDarahRepository(database);
        if (!staf.findAll().isEmpty() || !pendonor.findAll().isEmpty()) {
            PembuatId.sinkronkan("DNR", 14);
            PembuatId.sinkronkan("STF", 3);
            PembuatId.sinkronkan("HSP", 4);
            PembuatId.sinkronkan("SES", 1);
            PembuatId.sinkronkan("BAG", 84);
            return;
        }

        for (int i = 1; i <= 4; i++) {
            rumah.save(new RumahSakit(
                "HSP-" + String.format("%04d", i),
                "Rumah Sakit " + i,
                "Jl. Kesehatan " + i,
                "Kota Uji",
                DataUji.nomorPonsel(),
                "Penanggung Jawab Uji",
                true
            ));
        }

        Admin admin = new Admin("STF-0001", "Admin Uji", DataUji.nomorPonsel(),
            LocalDate.of(1985, 4, 12));
        admin.setHashKataSandi(PenghashSandi.buatHash(KredensialUji.ADMIN));
        staf.save(admin);

        PetugasDonor petugas = new PetugasDonor("STF-0002", "Petugas Donor Uji",
            DataUji.nomorPonsel(), LocalDate.of(1992, 8, 20));
        petugas.setHashKataSandi(PenghashSandi.buatHash(KredensialUji.PETUGAS_DONOR));
        staf.save(petugas);

        PetugasRS petugasRs = new PetugasRS("STF-0003", "Petugas RS Uji",
            DataUji.nomorPonsel(), LocalDate.of(1990, 3, 15), "HSP-0001");
        petugasRs.setHashKataSandi(PenghashSandi.buatHash(KredensialUji.PETUGAS_RS));
        staf.save(petugasRs);

        Random acak = new Random(17);
        String[] nama = {"Asep", "Nadia", "Rudi", "Siti", "Bima", "Dewi", "Arif",
            "Lina", "Yoga", "Maya", "Fajar", "Intan", "Rizki", "Putri"};
        GolonganDarah[] golongan = GolonganDarah.values();
        for (int i = 0; i < nama.length; i++) {
            Pendonor p = new Pendonor(
                "DNR-" + String.format("%04d", i + 1),
                nama[i] + " Wibawa",
                DataUji.nomorPonsel(),
                LocalDate.of(1985 + (i % 12), 1 + (i % 12), 1 + (i % 28)),
                golongan[i % golongan.length],
                45 + acak.nextInt(35),
                "Jl. Uji No." + i
            );
            p.setHashKataSandi(PenghashSandi.buatHash(KredensialUji.PENDONOR));
            pendonor.save(p);
        }

        LocalDate sekarang = LocalDate.now();
        try (Connection koneksi = database.getConnection();
             PreparedStatement pernyataan = koneksi.prepareStatement(
                 "INSERT INTO sesi_donasi(id_sesi,id_pendonor,id_petugas,tanggal_sesi) VALUES(?,?,?,?)")) {
            pernyataan.setString(1, "SES-0001");
            pernyataan.setString(2, "DNR-0001");
            pernyataan.setString(3, "STF-0002");
            pernyataan.setString(4, sekarang.toString());
            pernyataan.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membuat fixture sesi donor", e);
        }

        int nomor = 1;
        for (GolonganDarah golonganDarah : golongan) {
            for (JenisProduk jenis : JenisProduk.values()) {
                int jumlah = jenis == JenisProduk.PRC ? 7 : 5;
                if (golonganDarah == GolonganDarah.B_NEGATIF ||
                    golonganDarah == GolonganDarah.AB_NEGATIF) jumlah = 3;
                for (int i = 0; i < jumlah; i++) {
                    LocalDate diambil = sekarang.minusDays(i == 0 ? 28 : i == 1 ? 14 : 5);
                    ProdukDarah kantong = jenis == JenisProduk.PRC
                        ? new SelDarahMerahPekat("BAG-" + String.format("%04d", nomor++),
                            golonganDarah, diambil, 450, StatusKantong.TERSEDIA, "SES-0001")
                        : new Plasma("BAG-" + String.format("%04d", nomor++),
                            golonganDarah, diambil, 250, StatusKantong.TERSEDIA, "SES-0001");
                    produk.save(kantong);
                }
            }
        }

        PembuatId.sinkronkan("DNR", nama.length);
        PembuatId.sinkronkan("STF", 3);
        PembuatId.sinkronkan("HSP", 4);
        PembuatId.sinkronkan("SES", 1);
        PembuatId.sinkronkan("BAG", nomor - 1);
    }
}
