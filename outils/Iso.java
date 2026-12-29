import fr.runehollow.desert.monde.*; import java.awt.image.BufferedImage; import java.io.File; import javax.imageio.ImageIO;
/** Vue isometrique d'une zone. java Iso graine sortie x z demi yBas yHaut */
public class Iso { public static void main(String[] a) throws Exception {
  Carte c = new Carte(Long.parseLong(a[0])); Terrain t = c.terrain; int cx, cz;
  if (a[2].matches("-?\\d+")) { cx = Integer.parseInt(a[2]); cz = Integer.parseInt(a[3]); } else { Lieu l = c.lieu(a[2]); cx = l.x(); cz = l.z(); System.out.println(l); }
  int D = Integer.parseInt(a[4]), y0 = Integer.parseInt(a[5]), y1 = Integer.parseInt(a[6]), N = 2 * D, H = y1 - y0; Bloc[][][] g = new Bloc[N][H][N];
  int[][] h = new int[N + 2][N + 2]; for (int i = 0; i < N + 2; i++) for (int j = 0; j < N + 2; j++) h[i][j] = t.hauteur(cx - D + i - 1, cz - D + j - 1);
  for (int i = 0; i < N; i++) for (int j = 0; j < N; j++) { int x = cx - D + i, z = cz - D + j, q = h[i + 1][j + 1]; int p = Math.max(Math.max(Math.abs(q - h[i][j + 1]), Math.abs(q - h[i + 2][j + 1])), Math.max(Math.abs(q - h[i + 1][j]), Math.abs(q - h[i + 1][j + 2])));
    Terrain.Zone zo = t.zone(x, z); for (int y = 0; y < H; y++) g[i][y][j] = t.bloc(x, y + y0, z, q, zo, p); }
  for (int X = (cx - D) >> 4; X <= (cx + D) >> 4; X++) for (int Z = (cz - D) >> 4; Z <= (cz + D) >> 4; Z++) for (Carte.Pose p : c.poses(X, Z)) { int i = p.x() - cx + D, j = p.z() - cz + D, y = p.y() - y0; if (i >= 0 && j >= 0 && y >= 0 && i < N && j < N && y < H) g[i][y][j] = p.bloc(); }
  int s = 4, W = N * 2 * s + 20, HH = N * s + H * s + 40; BufferedImage im = new BufferedImage(W, HH, 1); for (int x = 0; x < W; x++) for (int y = 0; y < HH; y++) im.setRGB(x, y, 0xa9c4dc);
  for (int y = 0; y < H; y++) for (int i = 0; i < N; i++) for (int j = 0; j < N; j++) { Bloc b = g[i][y][j]; if (b == Bloc.AIR) continue;
    if (i + 1 < N && j + 1 < N && y + 1 < H && g[i + 1][y][j] != Bloc.AIR && g[i][y][j + 1] != Bloc.AIR && g[i][y + 1][j] != Bloc.AIR) continue;
    int px = (i - j + N) * s + 6, py = (i + j) * s / 2 + (H - y) * s + 10;
    for (int u = 0; u < 2 * s; u++) for (int v = 0; v < 2 * s; v++) { double f = v < s ? 1.05 : u < s ? 0.72 : 0.55; int k = b.couleur; int R = (int) Math.min(255, (k >> 16 & 255) * f), G = (int) Math.min(255, (k >> 8 & 255) * f), B = (int) Math.min(255, (k & 255) * f); if (px + u < W && py + v < HH) im.setRGB(px + u, py + v, R << 16 | G << 8 | B); } }
  ImageIO.write(im, "png", new File(a[1])); } }
