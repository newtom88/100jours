package fr.runehollow.desert.monde;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Place les lieux sur le relief et prépare les blocs de chaque construction, rangés par chunk. */
public final class Carte {
    public record Pose(int x, int y, int z, Bloc bloc) {}
    /** table : epave, port, depart, recit, bonde, atlantide, ruine. lieu : id du lieu, ou null. */
    public record Coffre(int x, int y, int z, String table, String lieu) {}

    public final Terrain terrain;
    public final List<Lieu> lieux = new ArrayList<>();
    public final List<Coffre> coffres = new ArrayList<>();
    private final Map<Long, List<Pose>> poses = new HashMap<>();
    private final Map<Long, List<Coffre>> coffresParChunk = new HashMap<>();
    private final Random r;
    public Lieu depart, bonde;

    public static final String[] PORTS = {"port_nord", "port_est", "port_sud", "port_ouest"};
    static final int EPAVES_RECIT = 6;

    public Carte(long graine) {
        terrain = new Terrain(graine);
        r = new Random(graine ^ 0x5EA);
        placer();
        construire();
        for (Coffre c : coffres) coffresParChunk.computeIfAbsent(cle(c.x >> 4, c.z >> 4), k -> new ArrayList<>()).add(c);
    }

    public static long cle(int cx, int cz) { return ((long) cx << 32) ^ (cz & 0xffffffffL); }
    public List<Pose> poses(int cx, int cz) { return poses.getOrDefault(cle(cx, cz), List.of()); }
    public List<Coffre> coffres(int cx, int cz) { return coffresParChunk.getOrDefault(cle(cx, cz), List.of()); }
    public Lieu lieu(String id) { return lieux.stream().filter(l -> l.id().equals(id)).findFirst().orElse(null); }

    private boolean libre(int x, int z, double marge) {
        for (Lieu l : lieux) if (l.distance(x, z) < marge) return false;
        return true;
    }

    private void placer() {
        List<int[]> plats = new ArrayList<>();
        int zb = (int) Math.round(terrain.axeFosse(0));
        plats.add(new int[]{0, zb, 34, 60, -34});
        bonde = new Lieu("bonde", Lieu.Type.BONDE, 0, -34, zb, 45);
        lieux.add(bonde);
        for (int i = 0; i < 4; i++) {
            int[] p = terrain.ports[i];
            lieux.add(new Lieu(PORTS[i], Lieu.Type.PORT, p[0], Terrain.QUAI, p[1], 70));
        }
        // Départ : une épave au pied des récifs, entre les ports sud et ouest.
        int rd = 2200;
        while (terrain.rivage(-rd * 0.7071, rd * 0.7071) < -430) rd += 5;
        int xd = (int) (-rd * 0.7071), zd = (int) (rd * 0.7071), hd = terrain.hauteur(xd, zd);
        plats.add(new int[]{xd, zd, 22, 48, hd});
        depart = new Lieu("depart", Lieu.Type.DEPART, xd, hd, zd, 40);
        lieux.add(depart);
        Atlantide.placer(this, plats);
        // Sources : la première à portée du départ, puis une par île, puis dispersées.
        source(plats, xd + 150, zd - 120, 1);
        int n = 2;
        for (int[] i : Terrain.ILES) source(plats, i[0] + i[2] / 2, i[1] + i[2] / 3, n++);
        for (int essai = 0; essai < 4000 && n <= 20; essai++) {
            int x = r.nextInt(8800) - 4400, z = r.nextInt(8800) - 4400;
            if (terrain.zone(x, z) != Terrain.Zone.FOSSE && libre(x, z, 850)) source(plats, x, z, n++);
        }
        disperser(Lieu.Type.EPAVE, "epave", 46, 330);
        disperser(Lieu.Type.SQUELETTE, "squelette", 14, 300);
        disperser(Lieu.Type.RUINE, "ruine", 34, 230);
        terrain.definirPlats(plats.toArray(new int[0][]));
    }

    private void source(List<int[]> plats, int x, int z, int n) {
        int h = terrain.hauteur(x, z);
        plats.add(new int[]{x, z, 9, 24, h});
        lieux.add(new Lieu("source_" + n, Lieu.Type.SOURCE, x, h, z, 18));
    }

    void disperser(Lieu.Type type, String nom, int combien, double marge) {
        int n = 1;
        for (int essai = 0; essai < 30000 && n <= combien; essai++) {
            int x = r.nextInt(8000) - 4000, z = r.nextInt(8000) - 4000;
            Terrain.Zone zo = terrain.zone(x, z);
            double d = terrain.rivage(x, z);
            if (zo == Terrain.Zone.FOSSE || zo == Terrain.Zone.ILE || d > -150 || !libre(x, z, marge)) continue;
            lieux.add(new Lieu(nom + "_" + n++, type, x, terrain.hauteur(x, z), z, 28));
        }
    }

    // ---------------------------------------------------------------- constructions

    void set(int x, int y, int z, Bloc b) {
        poses.computeIfAbsent(cle(x >> 4, z >> 4), k -> new ArrayList<>()).add(new Pose(x, y, z, b));
    }

    void coffre(int x, int y, int z, String table, String lieu) {
        set(x, y, z, Bloc.CHEST);
        set(x, y + 1, z, Bloc.AIR);
        coffres.add(new Coffre(x, y, z, table, lieu));
    }

    private void construire() {
        int i = 0;
        for (Lieu l : List.copyOf(lieux)) {
            switch (l.type()) {
                case DEPART -> epave(l, 34, 6, true, "depart");
                case EPAVE -> epave(l, 18 + r.nextInt(18), 4 + r.nextInt(3), r.nextBoolean(), ++i <= EPAVES_RECIT ? "recit" : "epave");
                case SQUELETTE -> squelette(l);
                case SOURCE -> etang(l);
                case PORT -> port(l, List.of(PORTS).indexOf(l.id()));
                case BONDE -> bonde(l);
                case ATLANTIDE -> new Atlantide(this, l).cite();
                case QUARTIER -> new Atlantide(this, l).quartier();
                case RUINE -> new Atlantide(this, l).ruine();
            }
        }
    }

    private void etang(Lieu l) {
        for (int dx = -7; dx <= 7; dx++) for (int dz = -7; dz <= 7; dz++) {
            double d = Math.hypot(dx, dz) + r.nextDouble() * 0.8;
            int x = l.x() + dx, z = l.z() + dz;
            if (d < 4) {
                set(x, l.y() - 3, z, Bloc.CLAY); set(x, l.y() - 2, z, Bloc.CLAY);
                set(x, l.y() - 1, z, Bloc.WATER); set(x, l.y(), z, Bloc.WATER);
            } else if (d < 7) for (int k = 0; k < 4; k++) set(x, l.y() - k, z, d < 5.4 ? Bloc.CLAY : Bloc.COBBLESTONE);
        }
    }

    /** Coque de bateau échouée, à moitié ensablée. */
    private void epave(Lieu l, int longueur, int largeur, boolean surX, String table) {
        Bloc planche = r.nextInt(3) == 0 ? Bloc.OAK_PLANKS : r.nextBoolean() ? Bloc.SPRUCE_PLANKS : Bloc.DARK_OAK_PLANKS;
        Bloc tronc = planche == Bloc.OAK_PLANKS ? Bloc.OAK_LOG : planche == Bloc.SPRUCE_PLANKS ? Bloc.SPRUCE_LOG : Bloc.DARK_OAK_LOG;
        int haut = largeur + 2, base = l.y() - haut / 2 + 1, demi = longueur / 2;
        boolean depart = l.type() == Lieu.Type.DEPART;
        for (int i = -demi; i <= demi; i++) {
            double profil = Math.pow(1 - Math.pow(Math.abs(i) / (demi + 0.5), 2.6), 0.6);
            int gite = Math.abs(i) > demi * 0.75 ? 1 : 0;
            for (int y = 0; y <= haut; y++) {
                int w = (int) Math.round(largeur * profil * (0.45 + 0.55 * Math.min(1, y / (haut * 0.6))));
                for (int j = -w; j <= w; j++) {
                    int x = l.x() + (surX ? i : j), z = l.z() + (surX ? j : i), yy = base + y + gite;
                    boolean coque = Math.abs(j) == w || y == 0;
                    boolean pont = y == haut - 1;
                    double use = r.nextDouble();
                    if (coque && Math.floorMod(i, 5) == 0) set(x, yy, z, tronc);
                    else if (coque) set(x, yy, z, use < (y > haut / 2 ? 0.24 : 0.07) ? Bloc.AIR : planche);
                    else if (pont && use > 0.35 && !(Math.abs(i) < 4 && Math.abs(j) < 2)) set(x, yy, z, planche);
                    else set(x, yy, z, use < 0.02 && y > 1 ? Bloc.COBWEB : Bloc.AIR);
                }
            }
        }
        for (int m : longueur > 28 ? new int[]{-demi / 2, demi / 2} : new int[]{demi / 3}) {
            int hm = haut + 4 + r.nextInt(9);
            for (int y = 1; y <= hm; y++) set(l.x() + (surX ? m : 0), base + y, l.z() + (surX ? 0 : m), tronc);
        }
        int e = demi / 3;
        coffre(l.x() + (surX ? -e : 1), base + 1, l.z() + (surX ? 1 : -e), table, l.id());
        if (depart) coffre(l.x() + (surX ? -e : 2), base + 1, l.z() + (surX ? 2 : -e), "depart", null);
    }

    private void squelette(Lieu l) {
        boolean surX = r.nextBoolean();
        int n = 26 + r.nextInt(22), rayon = 5 + r.nextInt(4);
        for (int i = 0; i < n; i++) {
            double t = i / (double) n, gros = Math.sin(Math.PI * Math.min(1, t * 1.15 + 0.12));
            int cy = l.y() + (int) (rayon * 0.9 * gros), cour = (int) Math.round(3 * Math.sin(t * 4));
            os(l, surX, i - n / 2, cour, cy);
            if (i % 4 == 1 && i > 5 && i < n - 8) {
                int rr = Math.max(2, (int) Math.round(rayon * gros));
                for (int k = 0; k <= 18; k++) {
                    double a = Math.PI * k / 18;
                    if (r.nextDouble() < 0.06) continue;
                    os(l, surX, i - n / 2, cour + (int) Math.round(Math.cos(a) * rr), cy - (int) Math.round((1 - Math.sin(a)) * rr));
                }
            }
        }
        for (int i = 0; i < 7; i++) for (int j = -2; j <= 2; j++) for (int k = 0; k < 5; k++) {
            boolean oeil = k == 3 && Math.abs(j) == 2 && i == 3;
            boolean plein = Math.abs(j) == 2 || k == 0 || k == 4 || i == 0;
            if (plein && !oeil && k <= 5 - i / 2) os(l, surX, -n / 2 - 7 + i, j, l.y() + k);
        }
    }

    private void os(Lieu l, boolean surX, int i, int j, int y) {
        set(l.x() + (surX ? i : j), y, l.z() + (surX ? j : i), Bloc.BONE_BLOCK);
    }

    /** Repère du port : u vers les terres, v le long du quai. */
    private void p(Lieu l, int[] d, int u, int v, int y, Bloc b) {
        set(l.x() + u * d[0] + v * d[1], y, l.z() + u * d[1] - v * d[0], b);
    }

    private void port(Lieu l, int n) {
        int[] d = {terrain.ports[n][2], terrain.ports[n][3]};
        int q = Terrain.QUAI;
        Bloc noble = new Bloc[]{Bloc.QUARTZ_BRICKS, Bloc.BRICKS, Bloc.WAXED_WEATHERED_CUT_COPPER, Bloc.PRISMARINE_BRICKS}[n];
        for (int v = -58; v <= 58; v++) {
            for (int u = -1; u <= 1; u++) for (int y = 82; y <= q; y++) p(l, d, u, v, y, pierre());
            for (int u = 2; u <= 56; u++) if (Math.abs(v) < 4 || u < 7 || Math.abs(u - 30) < 3)
                p(l, d, u, v, q, r.nextDouble() < 0.7 ? pierre() : Bloc.SAND);
        }
        for (int v0 : new int[]{-40, 0, 26}) {
            int longueur = 26 + r.nextInt(16), brise = 9 + r.nextInt(8);
            for (int u = -2; u >= -longueur; u--) for (int v = -2; v <= 2; v++) {
                if (-u > brise && -u < brise + 5 && v0 != 0) continue;
                if (r.nextDouble() > 0.10) p(l, d, u, v0 + v, q, Bloc.SPRUCE_PLANKS);
                if (Math.abs(v) == 2 && u % 5 == 0) for (int y = 82; y <= q; y++) p(l, d, u, v0 + v, y, Bloc.SPRUCE_LOG);
            }
        }
        phare(l, d, 10, 48, noble);
        for (int gu = 0; gu < 3; gu++) for (int gv = -3; gv <= 3; gv++) {
            if (gv == 0 || (gu == 0 && gv == 3)) continue;
            maison(l, d, 9 + gu * 15 + (gu > 1 ? 1 : 0), gv * 14 - 4, 8, 8, 4 + r.nextInt(3), noble, r.nextDouble() < 0.4);
        }
        // Maison de la Vanne, au bout de la rue principale.
        maison(l, d, 38, -7, 14, 14, 9, noble, false);
        for (int u = 43; u <= 47; u++) for (int v = -2; v <= 2; v++) p(l, d, u, v, q + 1, Bloc.POLISHED_DEEPSLATE);
        coffre(l.x() + 45 * d[0], q + 2, l.z() + 45 * d[1], "port", l.id());
        p(l, d, 45, 2, q + 2, Bloc.SOUL_LANTERN);
        p(l, d, 45, -2, q + 2, Bloc.SOUL_LANTERN);
    }

    private Bloc pierre() {
        double k = r.nextDouble();
        return k < 0.6 ? Bloc.STONE_BRICKS : k < 0.85 ? Bloc.CRACKED_STONE_BRICKS : Bloc.COBBLESTONE;
    }

    private void maison(Lieu l, int[] d, int u0, int v0, int lu, int lv, int h, Bloc noble, boolean ruine) {
        int q = Terrain.QUAI;
        for (int u = 0; u < lu; u++) for (int v = 0; v < lv; v++) {
            boolean mur = u == 0 || v == 0 || u == lu - 1 || v == lv - 1, coin = (u == 0 || u == lu - 1) && (v == 0 || v == lv - 1);
            p(l, d, u0 + u, v0 + v, q, Bloc.CUT_SANDSTONE);
            for (int y = 1; y <= h; y++) {
                Bloc b = Bloc.AIR;
                boolean porte = u == 0 && Math.abs(2 * v - lv + 1) <= 1 && y <= 2;
                boolean fenetre = mur && !coin && y == 2 && (u + v) % 3 == 0;
                double casse = ruine ? 0.10 + 0.5 * y / h : 0.05 * y / h;
                if (mur && !porte && !fenetre && r.nextDouble() > casse) b = coin || y == h ? noble : Bloc.SMOOTH_SANDSTONE;
                p(l, d, u0 + u, v0 + v, q + y, b);
            }
            if (!ruine && r.nextDouble() > 0.18) p(l, d, u0 + u, v0 + v, q + h + 1, mur ? noble : Bloc.SPRUCE_PLANKS);
        }
        if (r.nextInt(5) == 0 && lu < 10) {
            int u = u0 + lu - 2, v = v0 + 1;
            coffre(l.x() + u * d[0] + v * d[1], q + 1, l.z() + u * d[1] - v * d[0], "epave", null);
        }
    }

    private void phare(Lieu l, int[] d, int u0, int v0, Bloc noble) {
        int q = Terrain.QUAI, haut = 36;
        for (int y = 0; y <= haut + 6; y++) {
            double ray = y > haut ? 4.5 : 6.2 - 2.2 * y / haut;
            for (int u = -7; u <= 7; u++) for (int v = -7; v <= 7; v++) {
                double e = Math.hypot(u, v);
                if (e > ray) continue;
                Bloc b = e > ray - 1.15 ? (y > haut && y < haut + 6 ? Bloc.GLASS : (y / 6) % 2 == 0 ? Bloc.SMOOTH_SANDSTONE : noble) : Bloc.AIR;
                if (y == 0 || y == haut || y == haut + 6) b = Bloc.STONE_BRICKS;
                if (y > 0 && y < 4 && v == 0 && u < 0) b = Bloc.AIR;
                p(l, d, u0 + u, v0 + v, q + y, b);
            }
            // Escalier : un bloc par marche, en spirale autour du pilier central.
            if (y < haut) p(l, d, u0, v0, q + y, Bloc.STONE_BRICKS);
        }
        int[][] spire = {{1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}, {0, -1}, {1, -1}};
        for (int y = 1; y <= haut; y++) {
            int[] s = spire[y % 8];
            p(l, d, u0 + s[0], v0 + s[1], q + y, Bloc.STONE_BRICKS);
            if (y > haut - 4) for (int k = y + 1; k <= haut; k++) p(l, d, u0 + s[0], v0 + s[1], q + k, Bloc.AIR);
        }
        p(l, d, u0, v0, q + haut + 3, Bloc.SEA_LANTERN);
        p(l, d, u0, v0, q + haut + 1, Bloc.STONE_BRICKS);
        p(l, d, u0, v0, q + haut + 2, Bloc.STONE_BRICKS);
    }

    /** Position des quatre socles autour de la Bonde, dans l'ordre des ports. */
    public int[] socle(int n) {
        int[][] s = {{0, -20}, {20, 0}, {0, 20}, {-20, 0}};
        return new int[]{bonde.x() + s[n][0], bonde.y() + 2, bonde.z() + s[n][1]};
    }
    public int[] cloche() { return new int[]{bonde.x(), bonde.y() + 2, bonde.z()}; }

    private void bonde(Lieu l) {
        for (int dx = -30; dx <= 30; dx++) for (int dz = -30; dz <= 30; dz++) {
            double e = Math.hypot(dx, dz);
            if (e > 30) continue;
            Bloc b = e < 3 ? Bloc.POLISHED_DEEPSLATE : e < 5 ? Bloc.WAXED_OXIDIZED_CUT_COPPER : e < 13 ? (dx == 0 || dz == 0 || Math.abs(dx) == Math.abs(dz) ? Bloc.WAXED_WEATHERED_CUT_COPPER : Bloc.BLACKSTONE)
                : e < 15 ? Bloc.WAXED_OXIDIZED_CUT_COPPER : e < 16 ? Bloc.SEA_LANTERN : e < 24 ? Bloc.DEEPSLATE_TILES : Bloc.DEEPSLATE_BRICKS;
            for (int y = -3; y <= 0; y++) set(l.x() + dx, l.y() + y, l.z() + dz, b);
        }
        for (int n = 0; n < 8; n++) {
            double a = Math.PI / 8 + n * Math.PI / 4;
            int x = l.x() + (int) Math.round(25 * Math.cos(a)), z = l.z() + (int) Math.round(25 * Math.sin(a));
            for (int y = 1; y <= 22 - (n % 3) * 5; y++) for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++)
                set(x + i, l.y() + y, z + j, y % 7 == 0 ? Bloc.WAXED_OXIDIZED_CUT_COPPER : Bloc.DEEPSLATE_BRICKS);
        }
        for (int n = 0; n < 4; n++) {
            int[] s = socle(n);
            for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) set(s[0] + i, s[1] - 1, s[2] + j, Bloc.POLISHED_DEEPSLATE);
            set(s[0], s[1], s[2], Bloc.LODESTONE);
        }
        int[] c = cloche();
        set(c[0], c[1] - 1, c[2], Bloc.POLISHED_DEEPSLATE);
        set(c[0], c[1], c[2], Bloc.BELL);
        coffre(l.x() + 8, l.y() + 1, l.z() + 24, "bonde", l.id());
    }
}
