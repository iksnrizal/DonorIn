package util;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class UjiJsonReader {
    @Test
    void membacaEscapeStandarDanUnicode() {
        char garisMiringTerbalik = '\\';
        String json = "{\"nama\":\"A" + garisMiringTerbalik + "u0042"
            + garisMiringTerbalik + "b" + garisMiringTerbalik + "f"
            + garisMiringTerbalik + "/" + garisMiringTerbalik + "nC\"}";

        Map<?, ?> hasil = (Map<?, ?>) JsonReader.baca(json);

        assertEquals("AB\b\f/\nC", hasil.get("nama"));
    }

    @Test
    void menolakEscapeJsonYangTidakValid() {
        assertThrows(IllegalArgumentException.class, () -> JsonReader.baca("\"\\q\""));
        assertThrows(IllegalArgumentException.class, () -> JsonReader.baca("\"\\u12\""));
    }
}
