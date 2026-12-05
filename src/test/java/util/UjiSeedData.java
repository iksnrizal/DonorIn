package util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import repository.PendonorRepository;
import repository.RumahSakitRepository;
import repository.StafRepository;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UjiSeedData {
    @TempDir
    Path folderSementara;

    @Test
    void seedDemoTidakMembuatAkunAtauKataSandiPengguna() {
        PengelolaDatabase database =
            new PengelolaDatabase(folderSementara.resolve("demo.db").toString());
        database.buatSkema();

        SeedData.buatJikaKosong(database);

        assertEquals(0, new StafRepository(database).findAll().size());
        assertEquals(0, new PendonorRepository(database).findAll().size());
        assertEquals(0, new RumahSakitRepository(database).findAll().size());
    }
}
