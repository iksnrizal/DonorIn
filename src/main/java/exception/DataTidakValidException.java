package exception;

/** Dilempar saat data model atau masukan API tidak valid. */
public class DataTidakValidException extends Exception {
    public DataTidakValidException(String bidang) {
        super("Data tidak valid pada bidang: " + bidang);
    }
}
