package model;

import service.KritisStrategy;
import service.DaruratStrategy;
import service.BiasaStrategy;

/** Prioritas permintaan dan strateginya. */
public enum PrioritasPermintaan {
    KRITIS("Kritis"), DARURAT("Darurat"), BIASA("Biasa");

    private final String label;
    PrioritasPermintaan(String label) { this.label = label; }
    public String getLabel() { return label; }
    public service.PrioritasStrategy getStrategy() {
        return switch (this) {
            case KRITIS -> new KritisStrategy();
            case DARURAT -> new DaruratStrategy();
            case BIASA -> new BiasaStrategy();
        };
    }
}
