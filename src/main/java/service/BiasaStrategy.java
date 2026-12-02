package service;

/** Strategi untuk permintaan biasa. */
public class BiasaStrategy implements PrioritasStrategy {
    public int getBobot() { return 10; }
    public int getTargetMenit() { return 240; }
    public String getLabel() { return "Biasa"; }
}
