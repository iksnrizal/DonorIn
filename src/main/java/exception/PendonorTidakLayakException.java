package exception;

/** Dilempar jika pendonor tidak memenuhi syarat skrining. */
public class PendonorTidakLayakException extends Exception {
    public PendonorTidakLayakException(String alasan) { super(alasan); }
}
