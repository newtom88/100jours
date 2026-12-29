package fr.runehollow.desert.monde;

/** Grottes sèches : deux champs de bruit 3D qui se croisent, calculés sur une grille 4x4x4 puis interpolés. */
public final class Grottes {
    private static final int HAUT = 144;
    private final long graine;
    public Grottes(long graine) { this.graine = graine * 17 + 3; }

    private double grad(int x, int y, int z, long s, double dx, double dy, double dz) {
        int h = (int) (Bruit.melange(s + x * 0x9E3779B97F4A7C15L + y * 0xD6E8FEB86659FD93L + z * 0xC2B2AE3D27D4EB4FL) & 15);
        double u = h < 8 ? dx : dy, v = h < 4 ? dy : h == 12 || h == 14 ? dx : dz;
        return ((h & 1) == 0 ? u : -u) + ((h & 2) == 0 ? v : -v);
    }
    private static double f(double t) { return t * t * t * (t * (t * 6 - 15) + 10); }

    double bruit(double x, double y, double z, long s) {
        int i = (int) Math.floor(x), j = (int) Math.floor(y), k = (int) Math.floor(z);
        double a = x - i, b = y - j, c = z - k, u = f(a), v = f(b), w = f(c), r = 0;
        for (int n = 0; n < 8; n++) {
            int p = n & 1, q = n >> 1 & 1, t = n >> 2 & 1;
            r += (p == 1 ? u : 1 - u) * (q == 1 ? v : 1 - v) * (t == 1 ? w : 1 - w) * grad(i + p, j + q, k + t, s, a - p, b - q, c - t);
        }
        return r;
    }

    /** Champ d'un chunk ; lire avec {@link #creux}. */
    public double[][][][] champ(int cx, int cz) {
        int ny = HAUT / 4 + 1;
        double[][][][] g = new double[3][5][ny][5];
        for (int i = 0; i < 5; i++) for (int k = 0; k < 5; k++) for (int j = 0; j < ny; j++) {
            double x = cx * 16 + i * 4, y = Terrain.BAS + j * 4, z = cz * 16 + k * 4;
            g[0][i][j][k] = bruit(x / 62, y / 38, z / 62, graine);
            g[1][i][j][k] = bruit(x / 62, y / 38, z / 62, graine + 1);
            g[2][i][j][k] = bruit(x / 95, y / 42, z / 95, graine + 2);
        }
        return g;
    }

    private static double lire(double[][][] g, int x, int y, int z) {
        int i = x >> 2, j = y >> 2, k = z >> 2;
        double a = (x & 3) / 4.0, b = (y & 3) / 4.0, c = (z & 3) / 4.0, r = 0;
        for (int n = 0; n < 8; n++) {
            int p = n & 1, q = n >> 1 & 1, t = n >> 2 & 1;
            double w = (p == 1 ? a : 1 - a) * (q == 1 ? b : 1 - b) * (t == 1 ? c : 1 - c);
            if (w > 0) r += w * g[i + p][j + q][k + t];
        }
        return r;
    }

    /** x et z de 0 à 15, y absolu, h = hauteur du sol. Laisse un toit épais sous le sable. */
    public static boolean creux(double[][][][] g, int x, int y, int z, int h) {
        int dy = y - Terrain.BAS;
        if (dy < 5 || dy >= HAUT || y > h - 16) return false;
        double s = lire(g[2], x, dy, z);
        if (s > 0.52 && y < 40) return true;
        double a = lire(g[0], x, dy, z);
        return Math.abs(a) < 0.085 && Math.abs(lire(g[1], x, dy, z)) < 0.085;
    }
}
