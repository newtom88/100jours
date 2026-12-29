package fr.runehollow.desert.survie;

/** Toutes les formules de chaleur et de soif, sans Bukkit, pour pouvoir les tester et les régler. */
public final class Climat {
    public record Reglages(double nuit, double midi, double tempete, double soifParMinute) {
        public static Reglages defaut() { return new Reglages(4, 42, 5, 3.0); }
    }
    /** ciel : lumière du ciel de 0 (sous terre) à 15 (plein air). cuir et metal : pièces d'armure portées. */
    public record Situation(long heure, int y, int ciel, boolean tempete, boolean feu, boolean mouille, int cuir, int metal, boolean casque, boolean court) {}

    private final Reglages r;
    public Climat(Reglages r) { this.r = r; }

    /** 0 au plus froid de la nuit, 1 au plus chaud (vers 13 h). */
    public static double soleil(long heure) {
        double h = Math.floorMod(heure, 24000L);
        double v = 0.5 + 0.5 * Math.cos((h - 7000) / 24000 * 2 * Math.PI);
        return Math.pow(v, 1.15);
    }

    /** Température ressentie, en degrés. */
    public double ambiante(Situation s) {
        double jour = soleil(s.heure);
        double t = r.nuit + (r.midi - r.nuit) * jour;
        if (s.tempete && s.ciel > 9) t += r.tempete;
        if (s.ciel < 12) t -= 9 * jour * (1 - s.ciel / 12.0);
        if (s.ciel <= 2) t += (20 - t) * 0.8;
        // La Fosse garde un peu de l'humidité de la mer : on y respire mieux.
        if (s.y < 40) t += (24 - t) * Math.min(0.5, (40 - s.y) / 120.0);
        if (s.ciel > 9 && jour > 0.45) t += s.metal * 1.1 - (s.casque ? 2.5 : 0);
        if (t < 18) t += s.cuir * 2.2;
        if (s.feu) t += t < 18 ? 14 : 5;
        if (s.mouille) t -= 9;
        return t;
    }

    /** Température vers laquelle tend le corps. */
    public double cible(double t, boolean court) {
        double c = 37;
        if (t > 31) c += (t - 31) * 0.27;
        if (t < 12) c -= (12 - t) * 0.25;
        return court && t > 25 ? c + 0.4 : c;
    }

    /** Corps après une seconde : environ 90 secondes pour s'adapter. */
    public double corps(double actuel, double t, boolean court) { return actuel + (cible(t, court) - actuel) / 90.0; }

    /** Points d'eau perdus en une seconde, sur une jauge de 100. */
    public double perte(double t, double corps, boolean court) {
        double f = 1 + Math.max(0, t - 25) * 0.065;
        if (corps > 39.5) f += 0.4;
        if (court) f *= 1.4;
        return r.soifParMinute / 60 * f;
    }
}
