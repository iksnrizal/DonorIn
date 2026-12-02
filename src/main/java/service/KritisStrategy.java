package service;

/** Strategi untuk permintaan kritis. */
public class KritisStrategy implements PrioritasStrategy {
    public int getBobot() { return 30; }
    public int getTargetMenit() { return 30; }
    public String getLabel() { return "Kritis"; }
}
