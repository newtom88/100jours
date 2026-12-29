package fr.runehollow.desert.recit;

import fr.runehollow.desert.DesertPlugin;
import fr.runehollow.desert.monde.Terrain;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.HeightMap;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.ItemDespawnEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayDeque;
import java.util.List;

/** Les quatre serrures de la Bonde, la cloche, puis le retour de la mer couche par couche. */
public final class Mer implements Listener {
    private static final int FOND = -34;
    private record Tache(int cx, int cz, int niveau) {}

    private final DesertPlugin plugin;
    private final ArrayDeque<Tache> file = new ArrayDeque<>();
    private int niveau = Integer.MIN_VALUE, compte = -1;
    private int secondesEauHaute;

    public Mer(DesertPlugin plugin) { this.plugin = plugin; }

    public boolean montee() { return niveau != Integer.MIN_VALUE; }

    public void reprendre() {
        niveau = plugin.donnees().getInt("mer", Integer.MIN_VALUE);
        if (montee()) toutRemettre();
        Bukkit.getScheduler().runTaskTimer(plugin, this::seconde, 20, 20);
        Bukkit.getScheduler().runTaskTimer(plugin, this::remplir, 20, 1);
    }

    // ------------------------------------------------------------------ serrures

    private boolean estBloc(Block b, int[] p) { return b.getX() == p[0] && b.getY() == p[1] && b.getZ() == p[2] && b.getWorld().equals(plugin.monde()); }

    @EventHandler
    public void clic(PlayerInteractEvent ev) {
        Block b = ev.getClickedBlock();
        if (b == null || ev.getAction() != Action.RIGHT_CLICK_BLOCK || ev.getHand() != EquipmentSlot.HAND || !plugin.enCours()) return;
        Player p = ev.getPlayer();
        if (estBloc(b, plugin.carte().cloche())) { ev.setCancelled(true); cloche(p); return; }
        for (int n = 0; n < 4; n++) if (estBloc(b, plugin.carte().socle(n))) { ev.setCancelled(true); serrure(p, n, b); return; }
    }

    private void serrure(Player p, int n, Block b) {
        List<Integer> cles = plugin.donnees().getIntegerList("cles");
        if (cles.contains(n)) { p.sendMessage(Component.text("Cette serrure est déjà ouverte.", NamedTextColor.GRAY)); return; }
        ItemStack main = p.getInventory().getItemInMainHand();
        int k = plugin.objets().vanne(main);
        if (k != n) { p.sendMessage(Component.text(k < 0 ? "Une serrure. Il lui faut une clé." : "Cette clé ouvre une autre serrure.", NamedTextColor.GRAY)); return; }
        main.setAmount(main.getAmount() - 1);
        cles.add(n);
        plugin.donnees().set("cles", cles);
        plugin.sauver();
        b.getWorld().playSound(b.getLocation(), Sound.BLOCK_VAULT_OPEN_SHUTTER, 2, 0.5f);
        for (Player q : b.getWorld().getPlayers()) Histoire.titre(q, cles.size() + " / 4", cles.size() == 4 ? "Il ne manque plus que la cloche." : "Quelque chose bouge sous le métal.", 4);
    }

    private void cloche(Player p) {
        if (montee() || compte >= 0) return;
        if (plugin.donnees().getIntegerList("cles").size() < 4) { p.sendMessage(Component.text("La cloche ne sonne pas. Les quatre serrures sont liées.", NamedTextColor.GRAY)); return; }
        int min = plugin.getConfig().getInt("mer.jour-minimum", 95);
        if (plugin.jour() < min) { p.sendMessage(Component.text("Le métal est encore brûlant. Il faudra revenir vers le jour " + min + ".", NamedTextColor.GRAY)); return; }
        if (!p.isSneaking()) { p.sendMessage(Component.text("Sonner, c'est rendre la mer. Accroupis-toi et sonne pour confirmer.", NamedTextColor.GOLD)); return; }
        lancer();
    }

    public void lancer() { if (!montee()) compte = 60; }

    // ------------------------------------------------------------------ montée

    private void seconde() {
        World w = plugin.monde();
        if (w == null) return;
        if (compte > 0) {
            if (compte == 60 || compte == 30 || compte <= 5) for (Player p : w.getPlayers()) {
                Histoire.titre(p, compte == 60 ? "La cloche sonne" : String.valueOf(compte), compte == 60 ? "Vous avez une minute pour remonter." : "", 1);
                p.playSound(p.getLocation(), Sound.BLOCK_BELL_USE, 2, 0.5f);
            }
            if (--compte == 0) {
                compte = -1; niveau = FOND;
                w.setStorm(true);
                for (Player p : w.getPlayers()) Histoire.titre(p, "La mer revient", "", 5);
                toutRemettre();
            }
            return;
        }
        if (!montee() || niveau >= Terrain.NIVEAU_MER) return;
        // Une couche seulement quand la précédente est finie partout où il y a des joueurs.
        if (file.isEmpty() && ++secondesEauHaute >= plugin.getConfig().getInt("mer.secondes-par-couche", 3)) {
            secondesEauHaute = 0;
            niveau++;
            plugin.donnees().set("mer", niveau);
            if (niveau % 10 == 0) plugin.sauver();
            toutRemettre();
            if (niveau == Terrain.NIVEAU_MER) { plugin.sauver(); for (Player p : w.getPlayers()) Histoire.titre(p, "La mer est là", "Personne ne la gardera plus.", 6); }
        }
    }

    private void toutRemettre() { for (Chunk c : plugin.monde().getLoadedChunks()) file.add(new Tache(c.getX(), c.getZ(), niveau)); }

    @EventHandler
    public void chunk(ChunkLoadEvent ev) {
        if (montee() && ev.getWorld().equals(plugin.monde())) file.add(new Tache(ev.getChunk().getX(), ev.getChunk().getZ(), niveau));
    }

    /** Remplit à ciel ouvert, avec un temps maximal par tick pour garder le serveur fluide. */
    private void remplir() {
        World w = plugin.monde();
        if (file.isEmpty() || w == null) return;
        long fin = System.nanoTime() + plugin.getConfig().getInt("mer.millisecondes-par-tick", 12) * 1_000_000L;
        BlockData eau = Material.WATER.createBlockData();
        while (!file.isEmpty() && System.nanoTime() < fin) {
            Tache t = file.poll();
            if (!w.isChunkLoaded(t.cx, t.cz)) continue;
            Chunk c = w.getChunkAt(t.cx, t.cz);
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                int h = w.getHighestBlockYAt(t.cx * 16 + x, t.cz * 16 + z, HeightMap.WORLD_SURFACE);
                for (int y = h + 1; y <= t.niveau; y++) c.getBlock(x, y, z).setBlockData(eau, false);
            }
        }
    }

    // ------------------------------------------------------------------ protections

    @EventHandler(ignoreCancelled = true)
    public void casse(BlockBreakEvent ev) {
        boolean garde = estBloc(ev.getBlock(), plugin.carte().cloche());
        for (int n = 0; n < 4; n++) garde |= estBloc(ev.getBlock(), plugin.carte().socle(n));
        if (garde && !ev.getPlayer().hasPermission("desert.admin")) ev.setCancelled(true);
    }

    /** Une clé posée au sol ne disparaît pas et ne brûle pas. */
    @EventHandler(ignoreCancelled = true)
    public void disparition(ItemDespawnEvent ev) { if (plugin.objets().vanne(ev.getEntity().getItemStack()) >= 0) ev.setCancelled(true); }
    @EventHandler(ignoreCancelled = true)
    public void brulure(EntityDamageEvent ev) {
        if (ev.getEntity() instanceof org.bukkit.entity.Item i && plugin.objets().vanne(i.getItemStack()) >= 0) ev.setCancelled(true);
    }

}
