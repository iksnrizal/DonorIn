package model;

/** Hasil skrining kesehatan pendonor. */
public class SkriningKesehatan {
    private String idSkrining;
    private double beratKg;
    private double hemoglobin;
    private int sistolik;
    private int diastolik;
    private boolean punyaPenyakitMenular;
    private boolean sedangSakit;
    private boolean hamilAtauMenyusui;

    public SkriningKesehatan(String idSkrining, double beratKg, double hemoglobin,
                             int sistolik, int diastolik, boolean punyaPenyakitMenular,
                             boolean sedangSakit, boolean hamilAtauMenyusui) {
        this.idSkrining = idSkrining;
        setBeratKg(beratKg);
        setHemoglobin(hemoglobin);
        setSistolik(sistolik);
        setDiastolik(diastolik);
        this.punyaPenyakitMenular = punyaPenyakitMenular;
        this.sedangSakit = sedangSakit;
        this.hamilAtauMenyusui = hamilAtauMenyusui;
    }
    public String getIdSkrining() { return idSkrining; }
    public double getBeratKg() { return beratKg; }
    public void setBeratKg(double beratKg) {
        if (beratKg <= 0 || beratKg > 300) throw new IllegalArgumentException("Berat badan tidak wajar");
        this.beratKg = beratKg;
    }
    public double getHemoglobin() { return hemoglobin; }
    public void setHemoglobin(double hemoglobin) {
        if (hemoglobin < 1 || hemoglobin > 25) throw new IllegalArgumentException("Hemoglobin tidak wajar");
        this.hemoglobin = hemoglobin;
    }
    public int getSistolik() { return sistolik; }
    public void setSistolik(int sistolik) {
        if (sistolik < 50 || sistolik > 250) throw new IllegalArgumentException("Tekanan sistolik tidak wajar");
        this.sistolik = sistolik;
    }
    public int getDiastolik() { return diastolik; }
    public void setDiastolik(int diastolik) {
        if (diastolik < 30 || diastolik > 150) throw new IllegalArgumentException("Tekanan diastolik tidak wajar");
        this.diastolik = diastolik;
    }
    public boolean isPunyaPenyakitMenular() { return punyaPenyakitMenular; }
    public boolean isSedangSakit() { return sedangSakit; }
    public boolean isHamilAtauMenyusui() { return hamilAtauMenyusui; }
}
