package ui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import repository.PendonorRepository;
import repository.RumahSakitRepository;
import repository.StafRepository;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class UjiInisialisasiDatabase {
    @TempDir
    Path folderSementara;

    @Test
    void databaseBaruLangsungBerisiDataContohTanpaAdminBawaan() {
        var database = AplikasiDonorIn.siapkanDatabase(
            folderSementara.resolve("baru.db").toString());

        assertEquals(20, new PendonorRepository(database).findAll().size());
        assertEquals(10, new RumahSakitRepository(database).findAll().size());
        assertTrue(new StafRepository(database).findById("STF-0001").isEmpty());
    }
}
