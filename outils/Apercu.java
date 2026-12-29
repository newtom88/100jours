import fr.runehollow.desert.monde.*;
import java.awt.*; import java.awt.image.BufferedImage; import java.io.File; import javax.imageio.ImageIO;
/** Dessine la carte vue du ciel avec le code du plugin. java Apercu <graine> <sortie> [x z demi-largeur] */
public class Apercu {
  public static void main(String[] a) throws Exception {
    Carte c = new Carte(Long.parseLong(a[0])); Terrain t = c.terrain;
    boolean zoom = a.length > 2; int cx = zoom ? Integer.parseInt(a[2]) : 0, cz = zoom ? Integer.parseInt(a[3]) : 0, demi = zoom ? Integer.parseInt(a[4]) : 5000;
    int S = zoom ? 1000 : 2000; double pas = 2.0 * demi / S;
    int[][] h = new int[S + 1][S + 1]; 
    java.util.stream.IntStream.range(0, S + 1).parallel().forEach(i -> { for (int j = 0; j <= S; j++) h[i][j] = t.hauteur((int) Math.floor(cx - demi + i * pas), (int) Math.floor(cz - demi + j * pas)); });
    BufferedImage im = new BufferedImage(S, S, 1);
    int[][] top = new int[S][S]; int[][] col = new int[S][S];
    java.util.stream.IntStream.range(0, S).parallel().forEach(i -> { for (int j = 0; j < S; j++) {
      int x = (int) Math.floor(cx - demi + i * pas), z = (int) Math.floor(cz - demi + j * pas), y = h[i][j];
      int pente = Math.max(Math.abs(t.hauteur(x + 1, z) - y), Math.abs(t.hauteur(x, z + 1) - y));
      Bloc b = t.bloc(x, y, z, y, t.zone(x, z), pente); top[i][j] = y; col[i][j] = b.couleur;
      if (zoom) for (Carte.Pose p : c.poses(x >> 4, z >> 4)) if (p.x() == x && p.z() == z) {
        if (p.bloc() != Bloc.AIR && p.y() >= top[i][j]) { top[i][j] = p.y(); col[i][j] = p.bloc().couleur; } } } });
    for (int i = 0; i < S; i++) for (int j = 0; j < S; j++) {
      double o = i > 0 && j > 0 ? (top[i][j] - top[i - 1][j] + top[i][j] - top[i][j - 1]) / Math.max(1, pas * 0.9) : 0;
      double l = Math.max(0.35, Math.min(1.35, 0.78 + 0.0022 * (top[i][j] - 60) + 0.16 * o)); int q = col[i][j];
      int R = (int) Math.min(255, ((q >> 16) & 255) * l), G = (int) Math.min(255, ((q >> 8) & 255) * l), B = (int) Math.min(255, (q & 255) * l);
      im.setRGB(i, j, R << 16 | G << 8 | B); }
    if (!zoom) { Graphics2D g = im.createGraphics(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
      String[] noms = {"Port-Blanc", "Port-Brique", "Port-Cuivre", "Port-Verre"};
      for (Lieu l : c.lieux) { int x = (l.x() + 5000) / 5, z = (l.z() + 5000) / 5;
        Color k = switch (l.type()) { case SOURCE -> new Color(0x1c6fe0); case EPAVE -> new Color(0x5a3515); case SQUELETTE -> Color.WHITE; case PORT -> new Color(0xb3201a); case BONDE -> new Color(0x12c2a0); case DEPART -> new Color(0x7a1fd1); case ATLANTIDE, QUARTIER -> new Color(0xf2b705); case RUINE -> new Color(0x2f8f7a); };
        int d = switch (l.type()) { case PORT, BONDE, DEPART, ATLANTIDE -> 26; case QUARTIER -> 20; case SOURCE -> 16; default -> 10; };
        g.setColor(Color.BLACK); g.fillOval(x - d / 2 - 2, z - d / 2 - 2, d + 4, d + 4); g.setColor(k); g.fillOval(x - d / 2, z - d / 2, d, d);
        String s = l.type() == Lieu.Type.PORT ? noms[java.util.List.of(Carte.PORTS).indexOf(l.id())] : l.type() == Lieu.Type.BONDE ? "La Bonde" : l.type() == Lieu.Type.DEPART ? "Départ" : l.type() == Lieu.Type.ATLANTIDE ? "Atlantide" : l.type() == Lieu.Type.QUARTIER ? (l.x() < 0 ? "Ruines de l'Ouest" : "Ruines de l'Est") : null;
        if (s != null) { g.setFont(new Font("DejaVu Sans", Font.BOLD, 30)); int w = g.getFontMetrics().stringWidth(s), tx = Math.max(6, Math.min(S - w - 6, x - w / 2)), ty = z < 80 ? z + 48 : z - 24;
          g.setColor(new Color(0, 0, 0, 170)); g.fillRoundRect(tx - 8, ty - 30, w + 16, 40, 12, 12); g.setColor(Color.WHITE); g.drawString(s, tx, ty); } } }
    ImageIO.write(im, "png", new File(a[1]));
    int mn = 999, mx = -999; for (int[] r : h) for (int v : r) { mn = Math.min(mn, v); mx = Math.max(mx, v); }
    System.out.println("hauteurs " + mn + " a " + mx + ", lieux " + c.lieux.size() + ", coffres " + c.coffres.size());
    if (!zoom) for (Lieu l : c.lieux) if (l.type() != Lieu.Type.EPAVE && l.type() != Lieu.Type.SQUELETTE) System.out.println(l);
  }
}
