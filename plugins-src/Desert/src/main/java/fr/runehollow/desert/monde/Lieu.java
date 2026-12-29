package fr.runehollow.desert.monde;

/** Un point d'intérêt de la carte. L'id renvoie aux textes de histoire.yml. */
public record Lieu(String id, Type type, int x, int y, int z, int rayon) {
    public enum Type { DEPART, PORT, BONDE, EPAVE, SQUELETTE, SOURCE, ATLANTIDE, QUARTIER, RUINE }
    public double distance(double px, double pz) { return Math.hypot(px - x, pz - z); }
}
