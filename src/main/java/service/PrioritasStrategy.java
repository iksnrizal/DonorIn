package service;

/** Kontrak strategi prioritas permintaan. */
public interface PrioritasStrategy {
    int getBobot();
    int getTargetMenit();
    String getLabel();
}
