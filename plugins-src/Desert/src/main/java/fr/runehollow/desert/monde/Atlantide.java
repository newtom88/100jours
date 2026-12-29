package fr.runehollow.desert.monde;

import java.util.List;
import java.util.Random;

/** La cité engloutie : anneaux et canaux à sec au centre, un quartier à l'ouest, un à l'est, et des ruines isolées partout. */
final class Atlantide {
    static final int RAYON = 150;
    /** Hors tout, x et z choisis sur les salines : la cité ressort sur le blanc. */
    private static final int[] CITE = {616, -1144}, OUEST = {-2515, -755}, EST = {2738, -988};

    private final Carte c;
    private final Lieu l;
    private final Random r;

    Atlantide(Carte c, Lieu l) { this.c = c; this.l = l; r = new Random(l.x() * 31L + l.z() * 17L); }

    static void placer(Carte c, List<int[]> plats) {
        poser(c, plats, "atlantide", Lieu.Type.ATLANTIDE, CITE, RAYON + 4, 60, RAYON);
        poser(c, plats, "atlantide_ouest", Lieu.Type.QUARTIER, OUEST, 58, 40, 60);
        poser(c, plats, "atlantide_est", Lieu.Type.QUARTIER, EST, 58, 40, 60);
    }

    private static void poser(Carte c, List<int[]> plats, String id, Lieu.Type t, int[] p, int plat, int raccord, int rayon) {
        int h = Math.max(58, Math.min(90, c.terrain.hauteur(p[0], p[1])));
        plats.add(new int[]{p[0], p[1], plat, plat + raccord, h});
        c.lieux.add(new Lieu(id, t, p[0], h, p[1], rayon));
    }

    // ---------------------------------------------------------------- outils

    /** dx, dz depuis le centre ; dy depuis le sol (0 = bloc de sol). */
    private void b(int dx, int dy, int dz, Bloc bloc) { c.set(l.x() + dx, l.y() + dy, l.z() + dz, bloc); }

    private Bloc mur() {
        double k = r.nextDouble();
        return k < 0.62 ? Bloc.PRISMARINE_BRICKS : k < 0.86 ? Bloc.PRISMARINE : Bloc.WAXED_OXIDIZED_CUT_COPPER;
    }
    private Bloc dalle() {
        double k = r.nextDouble();
        return k < 0.55 ? Bloc.PRISMARINE_BRICKS : k < 0.75 ? Bloc.SMOOTH_QUARTZ : k < 0.88 ? Bloc.PRISMARINE : Bloc.SAND;
    }

    /** Colonne parfois brisée ; les morceaux tombés restent à côté. */
    private void colonne(int x, int z, int bas, int haut, double casse) {
        int h = r.nextDouble() < casse ? 1 + r.nextInt(Math.max(1, haut - 2)) : haut;
        b(x, bas, z, Bloc.CHISELED_QUARTZ_BLOCK);
        for (int y = 1; y < h; y++) b(x, bas + y, z, Bloc.QUARTZ_PILLAR);
        if (h == haut) b(x, bas + h, z, Bloc.CHISELED_QUARTZ_BLOCK);
        else if (bas == 1) for (int i = 2; i < 2 + r.nextInt(3); i++) b(x + i, 1, z, Bloc.QUARTZ_PILLAR);
    }

    private void maison(int x0, int z0, int cx, int cz, int h, double ruine, boolean coffre) {
        for (int x = 0; x < cx; x++) for (int z = 0; z < cz; z++) {
            boolean bord = x == 0 || z == 0 || x == cx - 1 || z == cz - 1, coin = (x == 0 || x == cx - 1) && (z == 0 || z == cz - 1);
            b(x0 + x, 0, z0 + z, Bloc.DARK_PRISMARINE);
            for (int y = 1; y <= h; y++) {
                boolean porte = z == cz - 1 && Math.abs(2 * x - cx + 1) <= 1 && y <= 3;
                boolean fenetre = bord && !coin && y == 3 && (x + z) % 3 == 1;
                if (coin && r.nextDouble() > ruine * 0.6 * y / h) b(x0 + x, y, z0 + z, Bloc.QUARTZ_PILLAR);
                else if (bord && !porte && !fenetre && r.nextDouble() > 0.06 + ruine * y / h) b(x0 + x, y, z0 + z, y == h ? Bloc.SMOOTH_QUARTZ : mur());
            }
            if (!bord && r.nextDouble() < 0.12) b(x0 + x, 1, z0 + z, r.nextBoolean() ? Bloc.SAND : Bloc.PRISMARINE);
            if (ruine < 0.5 && r.nextDouble() > 0.35) b(x0 + x, h + 1, z0 + z, Bloc.DARK_PRISMARINE);
        }
        if (coffre) {
            c.coffre(l.x() + x0 + cx / 2, l.y() + 1, l.z() + z0 + 1, "ruine", null);
            b(x0 + cx / 2 + 1, 1, z0 + 1, Bloc.SEA_LANTERN);
        }
    }

    /** Colosse debout, trident en main, tourné vers le sud. cote : -1 ou 1, côté de la main armée. */
    private void colosse(int x, int z, int cote, boolean decapite) {
        for (int i = -4; i <= 4; i++) for (int k = -4; k <= 4; k++) for (int y = 1; y <= 3; y++) b(x + i, y, z + k, y == 3 ? Bloc.SMOOTH_QUARTZ : Bloc.DARK_PRISMARINE);
        for (int y = 4; y <= 13; y++) for (int i = 1; i <= 2; i++) for (int k = -1; k <= 1; k++) { b(x + i, y, z + k, mur()); b(x - i, y, z + k, mur()); }
        for (int y = 14; y <= 22; y++) for (int i = -3; i <= 3; i++) for (int k = -1; k <= 1; k++) b(x + i, y, z + k, y == 14 ? Bloc.GOLD_BLOCK : mur());
        for (int y = 14; y <= 21; y++) for (int k = 0; k <= 1; k++) b(x - cote * 4, y, z + k, mur());
        for (int i = 4; i <= 6; i++) for (int y = 19; y <= 20; y++) b(x + cote * i, y, z + 1, mur());
        for (int y = 4; y <= 30; y++) if (r.nextDouble() > 0.04) b(x + cote * 7, y, z + 1, Bloc.WAXED_OXIDIZED_CUT_COPPER);
        for (int i = -2; i <= 2; i++) { b(x + cote * 7 + i, 30, z + 1, Bloc.WAXED_OXIDIZED_CUT_COPPER); if (i % 2 == 0) for (int y = 31; y <= 33; y++) b(x + cote * 7 + i, y, z + 1, Bloc.WAXED_OXIDIZED_CUT_COPPER); }
        if (decapite) tete(x - cote * 9, z + 8, 0);
        else tete(x, z, 23);
    }

    private void tete(int x, int z, int bas) {
        for (int i = -2; i <= 2; i++) for (int k = -2; k <= 2; k++) for (int y = 0; y < 6; y++) {
            boolean oeil = k == 2 && y == 3 && Math.abs(i) == 1;
            if (y == 5 && (Math.abs(i) == 2 || Math.abs(k) == 2)) b(x + i, bas + y, z + k, Bloc.GOLD_BLOCK);
            else b(x + i, bas + y, z + k, oeil ? Bloc.SEA_LANTERN : mur());
        }
    }

    // ---------------------------------------------------------------- la cité

    void cite() {
        for (int x = -RAYON; x <= RAYON; x++) for (int z = -RAYON; z <= RAYON; z++) {
            double d = Math.hypot(x, z);
            if (d > RAYON) continue;
            boolean pont = Math.abs(x) <= 3 || Math.abs(z) <= 3;
            boolean canal = (d >= 47 && d < 58) || (d >= 97 && d < 109);
            if (canal) {
                double e = d < 60 ? Math.min(d - 47, 58 - d) : Math.min(d - 97, 109 - d);
                if (e < 1.2) for (int y = -7; y <= 1; y++) b(x, y, z, y == 1 ? (r.nextDouble() < 0.6 ? Bloc.SMOOTH_QUARTZ : Bloc.AIR) : mur());
                else {
                    for (int y = -6; y <= 0; y++) b(x, y, z, Bloc.AIR);
                    b(x, -7, z, r.nextDouble() < 0.5 ? Bloc.DARK_PRISMARINE : r.nextDouble() < 0.6 ? Bloc.GRAVEL : Bloc.SAND);
                    b(x, -8, z, Bloc.DARK_PRISMARINE);
                }
                if (pont) { boolean bord = Math.max(Math.abs(x) <= 3 ? Math.abs(x) : 0, Math.abs(z) <= 3 ? Math.abs(z) : 0) == 3;
                    b(x, 0, z, dalle() == Bloc.SAND ? Bloc.PRISMARINE_BRICKS : Bloc.SMOOTH_QUARTZ); b(x, 1, z, bord && r.nextDouble() < 0.7 ? Bloc.PRISMARINE_BRICKS : Bloc.AIR); }
            } else if (pont && d < 145 || d < 47 || (d > 76 && d < 81)) {
                Bloc k = dalle(); b(x, 0, z, k);
                if (k == Bloc.SAND) b(x, -1, z, Bloc.PRISMARINE);
            }
            // Rempart, ouvert sur les quatre avenues et troué par endroits.
            if (d >= 144 && d < 148 && Math.abs(x) > 6 && Math.abs(z) > 6) {
                double a = Math.atan2(z, x);
                int h = (int) Math.round(9 * Math.max(0, 0.55 + 0.75 * Math.sin(a * 5 + 1) * Math.cos(a * 11)));
                for (int y = 0; y <= h; y++) if (r.nextDouble() > 0.05) b(x, y, z, y == h && ((x + z) & 1) == 0 ? Bloc.SMOOTH_QUARTZ : mur());
            }
        }
        temple();
        for (int n = 0; n < 12; n++) {
            double a = (n + 0.5) * Math.PI / 6;
            int x = (int) Math.round(Math.cos(a) * 68), z = (int) Math.round(Math.sin(a) * 68);
            maison(x - 5, z - 5, 9, 9, 6 + r.nextInt(3), n % 3 == 0 ? 0.2 : 0.7, n % 4 == 1);
        }
        for (int n = 0; n < 20; n++) {
            double a = (n + 0.5) * Math.PI / 10;
            int x = (int) Math.round(Math.cos(a) * 127), z = (int) Math.round(Math.sin(a) * 127);
            if (n % 5 == 3) for (int i = 0; i < 4; i++) for (int k = 0; k < 4; k++) colonne(x - 6 + i * 4, z - 6 + k * 4, 1, 7, 0.6);
            else maison(x - 5, z - 5, 8 + r.nextInt(4), 8 + r.nextInt(4), 5 + r.nextInt(4), 0.5 + 0.4 * r.nextDouble(), n % 5 == 0);
        }
        // Grande avenue du sud : colonnes à gauche et à droite, puis deux colosses gardent l'entrée.
        for (int z = 62; z <= 142; z += 8) if (z < 95 || z > 110) { colonne(-6, z, 1, 9, 0.4); colonne(6, z, 1, 9, 0.4); }
        colosse(-15, 141, -1, false);
        colosse(15, 141, 1, true);
    }

    private void temple() {
        for (int t = 0; t < 7; t++) for (int x = -(30 - 2 * t); x <= 30 - 2 * t; x++) for (int z = -(24 - 2 * t); z <= 24 - 2 * t; z++)
            b(x, t + 1, z, t == 6 ? (r.nextDouble() < 0.85 ? Bloc.SMOOTH_QUARTZ : Bloc.DARK_PRISMARINE) : Math.abs(x) > 28 - 2 * t || Math.abs(z) > 22 - 2 * t ? Bloc.SMOOTH_QUARTZ : Bloc.PRISMARINE_BRICKS);
        for (int x = -16; x <= 16; x += 4) { colonne(x, -10, 8, 12, 0.18); colonne(x, 10, 8, 12, 0.18); }
        for (int z = -6; z <= 6; z += 4) { colonne(-16, z, 8, 12, 0.18); colonne(16, z, 8, 12, 0.18); }
        // Toit à deux pentes, effondré à l'est.
        for (int x = -18; x <= 18; x++) for (int z = -12; z <= 12; z++) {
            double tient = x < 2 ? 0.97 : 0.97 - (x - 2) * 0.09;
            if (r.nextDouble() > tient) { if (x > 4 && r.nextDouble() < 0.16) b(x, 8, z, Bloc.DARK_PRISMARINE); continue; }
            int y = 21 + (12 - Math.abs(z)) / 2;
            b(x, 21, z, Math.abs(z) > 10 || Math.abs(x) > 16 ? Bloc.SMOOTH_QUARTZ : Bloc.PRISMARINE_BRICKS);
            b(x, y, z, Bloc.DARK_PRISMARINE);
            if (Math.abs(x) >= 17) for (int k = 22; k < y; k++) b(x, k, z, Math.abs(z) < 2 ? Bloc.GOLD_BLOCK : Bloc.SMOOTH_QUARTZ);
        }
        // Salle : statue du fond, coffre à ses pieds.
        for (int y = 8; y <= 17; y++) for (int i = -1; i <= 1; i++) for (int k = -1; k <= 1; k++)
            if (y < 12 || y < 16 && Math.abs(i) + Math.abs(k) < 2 || k == 0 && i == 0) b(-10 + i, y, k, y == 15 ? Bloc.GOLD_BLOCK : mur());
        for (int i : new int[]{-13, -7}) for (int k : new int[]{-5, 5}) b(i, 8, k, Bloc.SEA_LANTERN);
        // Le dernier bassin de la cité : la seule eau à des centaines de blocs.
        for (int x = -3; x <= 1; x++) for (int z = -2; z <= 2; z++) { b(x, 6, z, Bloc.PRISMARINE_BRICKS); b(x, 7, z, Bloc.WATER); for (int y = 8; y <= 10; y++) b(x, y, z, Bloc.AIR); }
        c.coffre(l.x() - 7, l.y() + 8, l.z(), "atlantide", l.id());
    }

    // ---------------------------------------------------------------- quartiers et ruines isolées

    void quartier() {
        boolean ouest = l.id().endsWith("ouest");
        for (int x = -52; x <= 52; x++) for (int z = -3; z <= 3; z++) if (r.nextDouble() < 0.75) b(x, 0, z, dalle());
        for (int n = 0; n < 8; n++) {
            int x = -46 + (n % 4) * 25, z = n < 4 ? 9 : 25;
            maison(x, z, 9 + r.nextInt(3), 9 + r.nextInt(3), 5 + r.nextInt(4), 0.35 + 0.5 * r.nextDouble(), n % 3 == 1);
        }
        if (ouest) aqueduc(); else theatre();
        for (int x = -48; x <= 48; x += 12) { colonne(x, -5, 1, 8, 0.5); colonne(x, 5, 1, 8, 0.5); }
        c.coffre(l.x(), l.y() + 1, l.z() - 9, "ruine", l.id());
    }

    private void aqueduc() {
        for (int x = -52; x <= 52; x++) {
            int m = Math.floorMod(x + 52, 13);
            boolean effondre = x > 8 && x < 22;
            for (int z = -30; z <= -26; z++) {
                boolean pile = m < 3;
                for (int y = 1; y <= 18; y++) {
                    double arche = 13 + 3.5 * Math.sqrt(Math.max(0, 1 - Math.pow((m - 7.5) / 5.0, 2)));
                    boolean plein = pile || y > arche;
                    if (y == 18 && Math.abs(z + 28) < 2) plein = false;
                    if (effondre && y > 3 + r.nextInt(4)) plein = false;
                    if (plein && r.nextDouble() > 0.04) b(x, y, z, mur());
                }
            }
        }
    }

    private void theatre() {
        for (int x = -28; x <= 28; x++) for (int z = -56; z <= -20; z++) {
            double d = Math.hypot(x, z + 24);
            if (d < 9) b(x, 0, z, (x + z & 1) == 0 ? Bloc.SMOOTH_QUARTZ : Bloc.DARK_PRISMARINE);
            else if (d < 28 && z < -22) {
                int h = (int) ((d - 9) / 2) + 1;
                for (int y = 0; y <= h; y++) if (y < h || r.nextDouble() > 0.08) b(x, y, z, y == h ? Bloc.SMOOTH_QUARTZ : Bloc.PRISMARINE_BRICKS);
            }
        }
        for (int x = -12; x <= 12; x += 6) colonne(x, -17, 1, 9, 0.35);
    }

    void ruine() {
        // Le sol n'est pas aplani ici : chaque morceau descend jusqu'au terrain.
        int type = r.nextInt(4);
        if (type == 0) for (int n = 0; n < 8; n++) {
            double a = n * Math.PI / 4;
            pilier((int) Math.round(9 * Math.cos(a)), (int) Math.round(9 * Math.sin(a)), 3 + r.nextInt(7));
        } else if (type == 1) {
            for (int y = -6; y <= 11; y++) for (int k = -1; k <= 1; k++) for (int i = 5; i <= 7; i++) { b(i, y, k, mur()); if (y < 8) b(-i, y, k, mur()); }
            for (int x = -3; x <= 7; x++) for (int k = -1; k <= 1; k++) if (r.nextDouble() > 0.15) b(x, 11 + (Math.abs(x) < 3 ? 1 : 0), k, Bloc.SMOOTH_QUARTZ);
        } else if (type == 2) {
            for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) for (int y = -3; y <= 7; y++) {
                if (Math.hypot(x, z) > 4.6 || y == 7 && Math.hypot(x, z) > 3) continue;
                boolean oeil = z >= 3 && (y == 3 || y == 4) && Math.abs(x) == 2;
                b(x, y, z, oeil ? Bloc.SEA_LANTERN : y == 6 ? Bloc.GOLD_BLOCK : mur());
            }
        } else {
            for (int x = -8; x <= 8; x++) for (int z = -6; z <= 6; z++) if (r.nextDouble() > 0.12) for (int y = -5; y <= 1; y++) b(x, y, z, y == 1 ? dalle() == Bloc.SAND ? Bloc.PRISMARINE : Bloc.SMOOTH_QUARTZ : Bloc.PRISMARINE_BRICKS);
            for (int x = -7; x <= 7; x += 7) { colonne(x, -5, 2, 7, 0.5); colonne(x, 5, 2, 7, 0.5); }
        }
        int n = Integer.parseInt(l.id().substring(6));
        if (n % 2 == 0) {
            int x = l.x() + (type == 2 ? 0 : 1), z = l.z() + (type == 2 ? 6 : 0), y = type == 3 ? l.y() + 2 : c.terrain.hauteur(x, z) + 1;
            c.coffre(x, y, z, "ruine", null);
        }
    }

    private void pilier(int dx, int dz, int h) {
        int sol = c.terrain.hauteur(l.x() + dx, l.z() + dz) - l.y();
        for (int y = sol - 2; y <= sol + h; y++) b(dx, y, dz, y == sol + 1 ? Bloc.CHISELED_QUARTZ_BLOCK : Bloc.QUARTZ_PILLAR);
    }
}
