package ui;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class UjiAsetMaskot extends PembantuUjiDonorIn {
    private static final List<String> POSE = List.of(
        "maskot-depan.png.png",
        "maskot-sapa.png.png",
        "maskot-senang.png.png",
        "maskot-penasaran.png.png",
        "maskot-tunjuk.png.png",
        "maskot-klik.png.png",
        "maskot-peduli.png.png",
        "maskot-samping depan.png.png",
        "maskot-samping.png.png"
    );

    @Override
    protected boolean gunakanDataDemo() {
        return false;
    }

    @Test
    void semuaPoseYangDirujukScriptTersediaDanDisajikanSebagaiPng() throws Exception {
        String script;
        try (InputStream sumber = getClass().getClassLoader()
                .getResourceAsStream("static/maskot.js")) {
            assertNotNull(sumber, "maskot.js harus tersedia di resources");
            script = new String(sumber.readAllBytes(), StandardCharsets.UTF_8);
        }

        for (String file : POSE) {
            assertTrue(script.contains("file: \"" + file + "\""),
                () -> "maskot.js tidak memetakan " + file);
            String jalur = "/img/maskot/" + file.replace(" ", "%20");
            HttpResponse<String> respons = panggil("GET", jalur, null, "");
            assertEquals(200, respons.statusCode(), file);
            assertEquals("image/png",
                respons.headers().firstValue("Content-Type").orElse(""), file);
            assertEquals("public, max-age=86400",
                respons.headers().firstValue("Cache-Control").orElse(""), file);
        }
    }

    @Test
    void hanyaScriptDanStylesheetYangDiberiNoStore() throws Exception {
        HttpResponse<String> script = panggil("GET", "/maskot.js", null, "");
        HttpResponse<String> gaya = panggil("GET", "/maskot.css", null, "");
        assertEquals("no-store", script.headers().firstValue("Cache-Control").orElse(""));
        assertEquals("no-store", gaya.headers().firstValue("Cache-Control").orElse(""));
    }
}
