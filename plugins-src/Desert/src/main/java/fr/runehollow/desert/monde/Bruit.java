package fr.runehollow.desert.monde;

/** Bruit de gradient 2D, déterministe : même graine = même carte. */
public final class Bruit {
    private final long graine;

    public Bruit(long graine) { this.graine = graine; }

    static long melange(long h) {
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        return h ^ (h >>> 31);
    }

    long hachage(int x, int z) {
        return melange(graine + x * 0x9E3779B97F4A7C15L + z * 0xC2B2AE3D27D4EB4FL);
    }

    /** Valeur stable entre 0 et 1 pour une case. */
    public double hasard(int x, int z) { return (hachage(x, z) >>> 11) / (double) (1L << 53); }

    private double gradient(int ix, int iz, double dx, double dz) {
        double a = hasard(ix, iz) * Math.PI * 2;
        return Math.cos(a) * dx + Math.sin(a) * dz;
    }

    private static double lisse(double t) { return t * t * t * (t * (t * 6 - 15) + 10); }

    /** Environ -1 à 1. */
    public double simple(double x, double z) {
        int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
        double fx = x - ix, fz = z - iz, u = lisse(fx), v = lisse(fz);
        double a = gradient(ix, iz, fx, fz), b = gradient(ix + 1, iz, fx - 1, fz);
        double c = gradient(ix, iz + 1, fx, fz - 1), d = gradient(ix + 1, iz + 1, fx - 1, fz - 1);
        double n = a + (b - a) * u + (c - a) * v + (a - b - c + d) * u * v;
        return Math.max(-1, Math.min(1, n * 1.5));
    }

    public double fractal(double x, double z, int octaves) {
        double s = 0, amp = 1, tot = 0;
        for (int i = 0; i < octaves; i++) {
            s += amp * simple(x + i * 31.7, z - i * 17.3);
            tot += amp; amp *= 0.5; x *= 2.03; z *= 2.03;
        }
        return s / tot;
    }
}
