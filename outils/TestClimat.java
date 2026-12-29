import fr.runehollow.desert.survie.Climat;
/** Simule des journees completes pour regler l'equilibrage. */
public class TestClimat {
  static void jour(String nom, boolean tempete, int ciel, int y, int cuir, int metal, boolean feuNuit, double course) {
    Climat c = new Climat(Climat.Reglages.defaut()); double corps = 37, perte = 0, mx = 0, mn = 99, ax = -99, an = 99; int chaud = 0, froid = 0;
    for (int tour = 0; tour < 2; tour++) { perte = 0; mx = 0; mn = 99; chaud = froid = 0;
      for (int s = 0; s < 1200; s++) { long h = s * 20L; boolean nuit = h > 13000; boolean court = !nuit && (s % 100) < course * 100;
        double t = c.ambiante(new Climat.Situation(h, y, ciel, tempete && !nuit, feuNuit && nuit, false, cuir, metal, metal > 0, court));
        corps = c.corps(corps, t, court); perte += c.perte(t, corps, court); mx = Math.max(mx, corps); mn = Math.min(mn, corps); ax = Math.max(ax, t); an = Math.min(an, t);
        if (corps > 40.6) chaud++; if (corps < 34.9) froid++; } }
    System.out.printf("%-34s air %5.1f a %4.1f  corps %4.1f a %4.1f  eau perdue %5.0f  secondes en danger chaud %4d froid %4d%n", nom, an, ax, mn, mx, perte, chaud, froid); }
  public static void main(String[] a) {
    jour("dehors, sans armure", false, 15, 80, 0, 0, false, 0.2);
    jour("dehors, feu la nuit", false, 15, 80, 0, 0, true, 0.2);
    jour("dehors, armure en cuir", false, 15, 80, 4, 0, false, 0.2);
    jour("dehors, armure en fer", false, 15, 80, 0, 4, false, 0.2);
    jour("tempete toute la journee", true, 15, 80, 0, 0, false, 0.2);
    jour("tempete + fer", true, 15, 80, 0, 4, false, 0.2);
    jour("a l'ombre d'une maison", false, 6, 98, 0, 0, false, 0);
    jour("sous terre", false, 0, 30, 0, 0, false, 0.1);
    jour("au fond de la Fosse", false, 15, -33, 0, 0, false, 0.2);
  } }
