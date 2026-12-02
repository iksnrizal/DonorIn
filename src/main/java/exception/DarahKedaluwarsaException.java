package exception;

/** Dilempar jika kantong yang diproses sudah kedaluwarsa. */
public class DarahKedaluwarsaException extends Exception {
    public DarahKedaluwarsaException(String idKantong) {
        super("Kantong darah " + idKantong + " sudah kedaluwarsa");
    }
}
