package service;

/** Strategi untuk permintaan darurat. */
public class DaruratStrategy implements PrioritasStrategy {
    public int getBobot() { return 20; }
    public int getTargetMenit() { return 60; }
    public String getLabel() { return "Darurat"; }
}
