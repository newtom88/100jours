package fr.runehollow.desert;

import org.bukkit.Bukkit;
import org.bukkit.World;

/** Génère toute la carte à l'avance, région par région, et reprend après un redémarrage. */
public final class Pregeneration {
    private static final int BORD = 313, COTE = 2 * BORD, TOTAL = COTE * COTE, EN_VOL_MAX = 24;
    private final DesertPlugin plugin;
    private int suivant, enVol;
    private boolean active;

    Pregeneration(DesertPlugin plugin) { this.plugin = plugin; }

    void reprendre() {
        suivant = plugin.donnees().getInt("pregeneration.suivant", 0);
        active = plugin.donnees().getBoolean("pregeneration.active", false);
        Bukkit.getScheduler().runTaskTimer(plugin, this::avancer, 40, 1);
        Bukkit.getScheduler().runTaskTimer(plugin, () -> { if (active) { ranger(); plugin.getLogger().info("Carte" + etat()); } }, 1200, 1200);
    }
    void lancer() { if (suivant >= TOTAL) suivant = 0; active = true; ranger(); }
    void arreter() { active = false; ranger(); }
    String etat() { return suivant == 0 || suivant >= TOTAL ? "" : " | prégénération : " + (int) (100L * suivant / TOTAL) + " %"; }

    private void ranger() {
        // Les chunks encore en vol seront redemandés : les relire ne coûte presque rien.
        plugin.donnees().set("pregeneration.suivant", Math.max(0, suivant - enVol));
        plugin.donnees().set("pregeneration.active", active);
        plugin.sauver();
    }

    private void avancer() {
        World w = plugin.monde();
        if (!active || w == null) return;
        while (enVol < EN_VOL_MAX && suivant < TOTAL) {
            // Parcours par bandes de 32 chunks, pour remplir les fichiers de région un par un.
            int bande = suivant / (COTE * 32), dans = suivant - bande * COTE * 32, large = Math.min(32, COTE - bande * 32);
            int cx = bande * 32 + dans % large - BORD, cz = dans / large - BORD;
            suivant++;
            if (w.isChunkGenerated(cx, cz)) continue;
            enVol++;
            w.getChunkAtAsync(cx, cz, true).whenComplete((c, e) -> enVol--);
        }
        if (suivant >= TOTAL && enVol == 0) { active = false; ranger(); plugin.getLogger().info("Carte entièrement générée."); }
    }
}
