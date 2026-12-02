package model;

import java.util.HashSet;
import java.util.Set;

/** Golongan darah dan kompatibilitas transfusi. */
public enum GolonganDarah {
    A_POSITIF("A+"), A_NEGATIF("A-"), B_POSITIF("B+"), B_NEGATIF("B-"),
    AB_POSITIF("AB+"), AB_NEGATIF("AB-"), O_POSITIF("O+"), O_NEGATIF("O-");

    private final String label;
    GolonganDarah(String label) { this.label = label; }
    public String getLabel() { return label; }

    public boolean bisaMemberiSelMerahKe(GolonganDarah penerima) {
        return switch (this) {
            case O_NEGATIF -> true;
            case O_POSITIF -> penerima == O_POSITIF || penerima == A_POSITIF || penerima == B_POSITIF || penerima == AB_POSITIF;
            case A_NEGATIF -> penerima == A_NEGATIF || penerima == A_POSITIF || penerima == AB_NEGATIF || penerima == AB_POSITIF;
            case A_POSITIF -> penerima == A_POSITIF || penerima == AB_POSITIF;
            case B_NEGATIF -> penerima == B_NEGATIF || penerima == B_POSITIF || penerima == AB_NEGATIF || penerima == AB_POSITIF;
            case B_POSITIF -> penerima == B_POSITIF || penerima == AB_POSITIF;
            case AB_NEGATIF -> penerima == AB_NEGATIF || penerima == AB_POSITIF;
            case AB_POSITIF -> penerima == AB_POSITIF;
        };
    }

    public boolean bisaMemberiPlasmaKe(GolonganDarah penerima) {
        GolonganDarah utama = switch (this) {
            case A_POSITIF, A_NEGATIF -> A_POSITIF;
            case B_POSITIF, B_NEGATIF -> B_POSITIF;
            case AB_POSITIF, AB_NEGATIF -> AB_POSITIF;
            case O_POSITIF, O_NEGATIF -> O_POSITIF;
        };
        GolonganDarah penerimaUtama = switch (penerima) {
            case A_POSITIF, A_NEGATIF -> A_POSITIF;
            case B_POSITIF, B_NEGATIF -> B_POSITIF;
            case AB_POSITIF, AB_NEGATIF -> AB_POSITIF;
            case O_POSITIF, O_NEGATIF -> O_POSITIF;
        };
        return switch (utama) {
            case AB_POSITIF -> true;
            case A_POSITIF -> penerimaUtama == A_POSITIF || penerimaUtama == O_POSITIF;
            case B_POSITIF -> penerimaUtama == B_POSITIF || penerimaUtama == O_POSITIF;
            case O_POSITIF -> penerimaUtama == O_POSITIF;
            default -> false;
        };
    }
}
