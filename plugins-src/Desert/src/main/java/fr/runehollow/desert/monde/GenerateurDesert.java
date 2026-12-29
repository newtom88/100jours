package fr.runehollow.desert.monde;

import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;

import java.util.List;
import java.util.Random;

/** Traduit la carte en blocs Minecraft. Appelé en parallèle : ne modifie aucun état partagé. */
public final class GenerateurDesert extends ChunkGenerator {
    private final Carte carte;
    private final Grottes grottes;
    private final Material[] mat = new Material[Bloc.values().length];

    public GenerateurDesert(Carte carte, long graine) {
        this.carte = carte;
        this.grottes = new Grottes(graine);
        for (Bloc b : Bloc.values()) mat[b.ordinal()] = Material.valueOf(b.name());
    }

    @Override
    public void generateNoise(WorldInfo info, Random r, int cx, int cz, ChunkData d) {
        Terrain t = carte.terrain;
        int ox = cx * 16, oz = cz * 16, min = 999;
        int[][] h = new int[18][18];
        for (int i = 0; i < 18; i++) for (int j = 0; j < 18; j++) {
            h[i][j] = t.hauteur(ox + i - 1, oz + j - 1);
            min = Math.min(min, h[i][j]);
        }
        int bas = info.getMinHeight(), roche = Math.max(bas + 1, min - 41);
        d.setRegion(0, bas, 0, 16, Math.min(0, roche), 16, Material.DEEPSLATE);
        if (roche > 0) d.setRegion(0, 0, 0, 16, roche, 16, Material.STONE);
        boolean creuser = true;
        for (Lieu l : carte.lieux) if (l.type() != Lieu.Type.SQUELETTE && l.distance(ox + 8, oz + 8) < l.rayon() + 24) { creuser = false; break; }
        double[][][][] g = creuser ? grottes.champ(cx, cz) : null;
        for (int i = 0; i < 16; i++) for (int j = 0; j < 16; j++) {
            int y0 = h[i + 1][j + 1];
            int pente = Math.max(Math.max(Math.abs(y0 - h[i][j + 1]), Math.abs(y0 - h[i + 2][j + 1])),
                Math.max(Math.abs(y0 - h[i + 1][j]), Math.abs(y0 - h[i + 1][j + 2])));
            Terrain.Zone zone = t.zone(ox + i, oz + j);
            for (int y = roche; y <= y0; y++) d.setBlock(i, y, j, mat[t.bloc(ox + i, y, oz + j, y0, zone, pente).ordinal()]);
            if (g != null) for (int y = bas + 5; y <= y0 - 16; y++)
                if (Grottes.creux(g, i, y, j, y0)) d.setBlock(i, y, j, y < bas + 11 ? Material.LAVA : Material.AIR);
        }
    }

    @Override
    public void generateSurface(WorldInfo info, Random r, int cx, int cz, ChunkData d) {
        for (Carte.Pose p : carte.poses(cx, cz))
            if (p.y() > info.getMinHeight() && p.y() < info.getMaxHeight()) d.setBlock(p.x() & 15, p.y(), p.z() & 15, mat[p.bloc().ordinal()]);
    }

    @Override
    public void generateBedrock(WorldInfo info, Random r, int cx, int cz, ChunkData d) {
        d.setRegion(0, info.getMinHeight(), 0, 16, info.getMinHeight() + 1, 16, Material.BEDROCK);
    }

    @Override public int getBaseHeight(WorldInfo i, Random r, int x, int z, HeightMap m) { return carte.terrain.hauteur(x, z) + 1; }
    /** Minerais, cactus et buissons morts viennent des décorations du biome. */
    @Override public boolean shouldGenerateDecorations() { return true; }
    @Override public boolean shouldGenerateMobs() { return true; }

    @Override
    public Location getFixedSpawnLocation(World w, Random r) { return depart(w); }

    public Location depart(World w) {
        int x = carte.depart.x() + 13, z = carte.depart.z() + 13;
        return new Location(w, x + 0.5, carte.terrain.hauteur(x, z) + 1, z + 0.5, 135, 0);
    }

    @Override
    public BiomeProvider getDefaultBiomeProvider(WorldInfo info) {
        return new BiomeProvider() {
            /** Dernière colonne demandée, par fil d'exécution : le serveur interroge toutes les hauteurs à la suite. */
            private final ThreadLocal<long[]> cache = ThreadLocal.withInitial(() -> new long[]{Long.MIN_VALUE, 0});

            @Override
            public Biome getBiome(WorldInfo i, int x, int y, int z) {
                long cle = ((long) x << 32) ^ (z & 0xffffffffL);
                long[] c = cache.get();
                if (c[0] != cle) { c[0] = cle; c[1] = carte.terrain.rivage(x, z) > 60 ? 1 : 0; }
                return c[1] == 1 ? Biome.BADLANDS : Biome.DESERT;
            }
            @Override public List<Biome> getBiomes(WorldInfo i) { return List.of(Biome.DESERT, Biome.BADLANDS); }
        };
    }
}
