package fr.runehollow.desert.monde;

/**
 * Relief de la carte : un ancien océan de 10 000 x 10 000 blocs, vidé.
 * Du bord vers le centre : continent, ancien rivage, récifs morts, talus, plaine abyssale, puis la Fosse.
 * Classe sans dépendance à Bukkit : l'aperçu et le vrai monde partagent exactement ce code.
 */
public final class Terrain {
    public static final int DEMI = 5000;
    public static final int BAS = -64;
    /** Hauteur du sol des ports ; l'eau revenait autrefois juste dessous. */
    public static final int QUAI = 97;
    public static final int NIVEAU_MER = 95;

    public enum Zone { CONTINENT, RIVAGE, RECIF, TALUS, DUNES, SALINE, ILE, FOSSE }

    /** x, z, rayon, hauteur ajoutée. */
    static final int[][] ILES = {
        {-1500, -1250, 430, 62}, {1750, -1150, 380, 54}, {950, 1600, 460, 66}, {-1900, 1350, 400, 57},
        {-250, -2250, 330, 50}, {2500, 700, 300, 46}, {-2700, 100, 290, 44}, {-450, 2450, 320, 52}
    };

    final Bruit a, b, c;
    /** Ports : centre x, centre z, direction vers les terres (dx, dz). Ordre : nord, est, sud, ouest. */
    public final int[][] ports = new int[4][];
    /** Terrains plats : x, z, rayon plat, rayon de raccord, hauteur. */
    private int[][] plats = new int[0][];

    public Terrain(long graine) {
        a = new Bruit(graine); b = new Bruit(graine * 31 + 7); c = new Bruit(graine * 131 + 99);
        int[][] dir = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
        for (int i = 0; i < 4; i++) {
            int r = 2400;
            while (r < 4700 && rivage(dir[i][0] * r, dir[i][1] * r) < 0) r += 4;
            ports[i] = new int[]{dir[i][0] * r, dir[i][1] * r, dir[i][0], dir[i][1]};
        }
    }

    void definirPlats(int[][] p) { plats = p; }

    static double doux(double bas, double haut, double v) {
        double t = Math.max(0, Math.min(1, (v - bas) / (haut - bas)));
        return t * t * (3 - 2 * t);
    }
    static double mix(double x, double y, double t) { return x + (y - x) * t; }

    /** Distance signée au rivage : positive dans les terres, négative vers l'ancien large. */
    public double rivage(double x, double z) {
        double wx = x + 110 * b.fractal(x / 700, z / 700, 3), wz = z + 110 * c.fractal(x / 700, z / 700, 3);
        double r = Math.hypot(wx / 1.05, wz), t = Math.atan2(wz, wx);
        double rc = 3600 + 520 * a.simple(Math.cos(t) * 1.7 + 5, Math.sin(t) * 1.7 + 5)
            + 430 * c.simple(Math.cos(t) * 3.6 + 9, Math.sin(t) * 3.6 + 9) + 150 * a.fractal(x / 420, z / 420, 3);
        return r - rc;
    }

    public double axeFosse(double x) { return 260 * Math.sin(x / 640) + 90 * b.simple(x / 500, 3.3); }

    /** 0 hors de la Fosse, 1 au fond. */
    double fosse(double x, double z) {
        if (Math.abs(x) >= 2050) return 0;
        double env = Math.sqrt(1 - (x / 2050) * (x / 2050));
        double pente = (axeFosse(x + 4) - axeFosse(x - 4)) / 8;
        double d = Math.abs(z - axeFosse(x)) / Math.sqrt(1 + pente * pente) + 16 * a.fractal(x / 70, z / 70, 3);
        double p = 1 - Math.max(0, Math.min(1, (d - 42 * env) / (165 * env + 1)));
        double marches = p * 7, e = Math.floor(marches), f = marches - e;
        p = (e + doux(0.45, 1, f)) / 7;
        return p * doux(0, 0.55, env);
    }

    double masqueSaline(double x, double z) { return doux(0.22, 0.34, c.fractal(x / 1500 + 9, z / 1500, 2)); }

    double dune(double x, double z) {
        double u = (x * 0.86 + z * 0.51) / 95 + 1.5 * a.fractal(x / 330, z / 330, 2);
        double t = u - Math.floor(u);
        double crete = t < 0.72 ? doux(0, 0.72, t) : 1 - doux(0.72, 1, t);
        return crete * (0.35 + 0.65 * doux(-0.4, 0.5, b.simple(x / 210, z / 210)));
    }

    double ile(double x, double z) {
        double s = 0;
        for (int[] i : ILES) {
            double d = Math.hypot(x - i[0], z - i[1]) * (1 + 0.28 * b.fractal(x / 130, z / 130, 3)) / i[2];
            if (d < 1) s = Math.max(s, i[3] * Math.pow(1 - d, 1.35) * 1.15);
        }
        return s;
    }

    double brut(double x, double z) {
        double d = rivage(x, z), h;
        if (d >= 0) {
            h = 98 + 15 * doux(0, 520, d) + 8 * a.fractal(x / 300, z / 300, 4) * doux(0, 200, d);
            double m = b.fractal(x / 430, z / 430, 3), zoneMesa = doux(260, 620, d);
            h += zoneMesa * (22 * doux(0.10, 0.15, m) + 17 * doux(0.27, 0.32, m));
        } else {
            h = d > -620 ? mix(98, 84, doux(0, 620, -d)) : mix(84, 61, doux(620, 1250, -d));
            h += 3 * a.fractal(x / 160, z / 160, 3) * doux(0, 150, -d);
            if (d < -60 && d > -640 && recif(x, z)) h += 3 + 5 * a.hasard((int) x >> 2, (int) z >> 2);
            double fond = doux(700, 1300, -d), sel = masqueSaline(x, z) * fond;
            h += fond * 6 * b.fractal(x / 800, z / 800, 2) + doux(450, 1000, -d) * 15 * dune(x, z) * (1 - doux(4, 22, ile(x, z)));
            h = mix(h, 60, sel);
            h += ile(x, z);
            double f = fosse(x, z);
            if (f > 0) h = mix(h, -34, f);
        }
        return h;
    }

    boolean recif(double x, double z) {
        return c.fractal(x / 46, z / 46, 3) > 0.30 && b.simple(x / 380, z / 380) > -0.15;
    }

    public int hauteur(int x, int z) {
        double h = brut(x, z);
        for (int[] p : ports) {
            double u = (x - p[0]) * p[2] + (z - p[1]) * p[3], v = Math.abs((x - p[0]) * p[3] - (z - p[1]) * p[2]);
            double d = Math.max(Math.abs(u), v);
            if (d < 130) h = mix(u >= -1 ? QUAI : 84, h, doux(68, 130, d));
        }
        for (int[] p : plats) {
            double d = Math.hypot(x - p[0], z - p[1]);
            if (d < p[3]) h = mix(p[4], h, doux(p[2], p[3], d));
        }
        return (int) Math.round(Math.max(BAS + 6, Math.min(250, h)));
    }

    public Zone zone(int x, int z) {
        double d = rivage(x, z);
        if (d >= 60) return Zone.CONTINENT;
        if (d >= -60) return Zone.RIVAGE;
        if (fosse(x, z) > 0.12) return Zone.FOSSE;
        if (ile(x, z) > 9) return Zone.ILE;
        if (d > -640) return recif(x, z) ? Zone.RECIF : Zone.RIVAGE;
        if (masqueSaline(x, z) * doux(700, 1300, -d) > 0.6) return Zone.SALINE;
        return d > -1100 ? Zone.TALUS : Zone.DUNES;
    }

    static final Bloc[] BANDES = {Bloc.TERRACOTTA, Bloc.ORANGE_TERRACOTTA, Bloc.TERRACOTTA, Bloc.YELLOW_TERRACOTTA,
        Bloc.ORANGE_TERRACOTTA, Bloc.BROWN_TERRACOTTA, Bloc.TERRACOTTA, Bloc.WHITE_TERRACOTTA, Bloc.ORANGE_TERRACOTTA};

    /** Bloc naturel à la hauteur y d'une colonne dont le sol est à h. pente = dénivelé maximal avec les voisins. */
    public Bloc bloc(int x, int y, int z, int h, Zone zone, int pente) {
        if (y > h) return Bloc.AIR;
        int p = h - y;
        boolean raide = pente > 2;
        Bloc roche = y < 0 ? Bloc.DEEPSLATE : Bloc.STONE;
        switch (zone) {
            case CONTINENT:
                if (y >= 108 || raide) {
                    if (p == 0 && !raide) return Bloc.RED_SAND;
                    if (p < 40) return BANDES[Math.floorMod(y + (int) (2 * a.simple(x / 90.0, z / 90.0)), BANDES.length)];
                    return roche;
                }
                return p < 4 ? Bloc.RED_SAND : p < 9 ? Bloc.RED_SANDSTONE : roche;
            case RECIF:
                if (p < 9) {
                    double k = a.hasard(x >> 1, z >> 1);
                    return k < 0.4 ? Bloc.DEAD_BRAIN_CORAL_BLOCK : k < 0.7 ? Bloc.DEAD_FIRE_CORAL_BLOCK : Bloc.DEAD_TUBE_CORAL_BLOCK;
                }
                return p < 14 ? Bloc.SANDSTONE : roche;
            case SALINE:
                return p < 2 ? Bloc.CALCITE : p < 5 ? Bloc.CLAY : p < 12 ? Bloc.SANDSTONE : roche;
            case ILE:
                if (p > 30) return roche;
                if (h > 78 || raide) return p < 1 && !raide ? Bloc.GRAVEL : b.simple(x / 14.0, (z + y) / 14.0) > 0.15 ? Bloc.TUFF : Bloc.SMOOTH_BASALT;
                return p < 4 ? Bloc.SAND : p < 9 ? Bloc.SANDSTONE : roche;
            case FOSSE:
                if (y < -8) return p < 2 && !raide ? Bloc.GRAVEL : Bloc.DEEPSLATE;
                if (y < 14) return p < 6 ? Bloc.SMOOTH_BASALT : roche;
                if (y < 34) return p < 6 ? Bloc.TUFF : roche;
                if (y < 50) return p < 6 ? Bloc.DRIPSTONE_BLOCK : roche;
                return !raide && p < 3 ? Bloc.SAND : p < 14 ? Bloc.SANDSTONE : roche;
            default:
                if (raide) return p < 14 ? Bloc.SANDSTONE : roche;
                return p < 5 ? Bloc.SAND : p < 12 ? Bloc.SANDSTONE : roche;
        }
    }
}
