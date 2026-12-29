package fr.runehollow.desert.recit;

import fr.runehollow.desert.DesertPlugin;
import fr.runehollow.desert.monde.Carte;
import fr.runehollow.desert.monde.Lieu;
import net.kyori.adventure.inventory.Book;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Chest;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;

import java.io.File;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Découverte des lieux, titres de jours, carnet de bord et contenu des coffres. Les textes viennent de histoire.yml. */
public final class Histoire implements Listener {
    private final DesertPlugin plugin;
    private YamlConfiguration textes;
    private int dernierJour;

    public Histoire(DesertPlugin plugin) { this.plugin = plugin; recharger(); }

    public void recharger() {
        File f = new File(plugin.getDataFolder(), "histoire.yml");
        if (!f.exists()) plugin.saveResource("histoire.yml", false);
        textes = YamlConfiguration.loadConfiguration(f);
    }

    public void demarrer() {
        dernierJour = plugin.jour();
        Bukkit.getScheduler().runTaskTimer(plugin, this::verifier, 40, 20);
    }

    private void verifier() {
        World w = plugin.monde();
        if (!plugin.enCours() || w == null) return;
        int j = plugin.jour();
        if (j != dernierJour) { dernierJour = j; annoncerJour(j); }
        for (Player p : w.getPlayers()) for (Lieu l : plugin.carte().lieux) {
            if (l.distance(p.getX(), p.getZ()) > l.rayon()) continue;
            if (l.type() == Lieu.Type.BONDE && p.getY() > 10) continue;
            decouvrir(p, l);
        }
    }

    public void annoncerJour(int j) {
        String t = textes.getString("jours." + j, "");
        for (Player p : Bukkit.getOnlinePlayers()) titre(p, "Jour " + j, t, 3);
    }

    public static void titre(Player p, String haut, String bas, int secondes) {
        p.showTitle(Title.title(Component.text(haut, NamedTextColor.GOLD), Component.text(bas, NamedTextColor.WHITE),
            Title.Times.times(Duration.ofMillis(600), Duration.ofSeconds(secondes), Duration.ofMillis(900))));
    }

    private void decouvrir(Player p, Lieu l) {
        List<String> connus = plugin.donnees().getStringList("lieux");
        ConfigurationSection s = textes.getConfigurationSection("lieux." + l.id());
        if (s == null || connus.contains(l.id())) return;
        connus.add(l.id());
        plugin.donnees().set("lieux", connus);
        plugin.sauver();
        for (Player q : plugin.monde().getPlayers()) {
            if (q.getLocation().distanceSquared(p.getLocation()) < 200 * 200) {
                titre(q, s.getString("nom", l.id()), s.getString("phrase", ""), 4);
                q.playSound(q.getLocation(), Sound.BLOCK_BELL_RESONATE, 0.7f, 0.6f);
            } else q.sendMessage(Component.text(p.getName() + " a trouvé : " + s.getString("nom", l.id()), NamedTextColor.GOLD));
        }
    }

    public void ouvrirCarnet(Player p) {
        List<Component> pages = new ArrayList<>();
        List<String> connus = plugin.donnees().getStringList("lieux");
        pages.add(Component.text("Carnet de bord\n\nJour " + plugin.jour() + "\n\nClés posées : " + plugin.donnees().getIntegerList("cles").size() + " / 4\n\nLieux trouvés : " + connus.size()));
        for (String id : connus) {
            Lieu l = plugin.carte().lieu(id);
            ConfigurationSection s = textes.getConfigurationSection("lieux." + id);
            if (l == null || s == null) continue;
            pages.add(Component.text(s.getString("nom", id) + "\nx " + l.x() + "  z " + l.z() + "\n\n" + s.getString("carnet", s.getString("phrase", ""))));
        }
        p.openBook(Book.book(Component.text("Carnet de bord"), Component.text("Équipage"), pages));
    }

    private ItemStack livre(String id) {
        ConfigurationSection s = textes.getConfigurationSection("lieux." + id + ".livre");
        if (s == null) return null;
        ItemStack i = new ItemStack(Material.WRITTEN_BOOK);
        i.editMeta(BookMeta.class, m -> {
            m.title(Component.text(s.getString("titre", "Journal")));
            m.author(Component.text(s.getString("auteur", "Inconnu")));
            for (String page : s.getStringList("pages")) m.addPages(Component.text(page));
        });
        return i;
    }

    // ------------------------------------------------------------------ coffres

    @EventHandler
    public void chunk(ChunkLoadEvent ev) {
        if (!ev.isNewChunk() || ev.getWorld().getGenerator() != plugin.generateur()) return;
        for (Carte.Coffre c : plugin.carte().coffres(ev.getChunk().getX(), ev.getChunk().getZ()))
            if (ev.getChunk().getBlock(c.x() & 15, c.y(), c.z() & 15).getState(false) instanceof Chest coffre) remplir(coffre.getBlockInventory(), c);
    }

    private void remplir(Inventory inv, Carte.Coffre c) {
        Random r = new Random(c.x() * 341873128712L + c.z() * 132897987541L);
        if (c.lieu() != null) { ItemStack l = livre(c.lieu()); if (l != null) inv.setItem(13, l); }
        switch (c.table()) {
            case "depart" -> {
                mettre(inv, r, Material.BREAD, 12); mettre(inv, r, Material.GLASS_BOTTLE, 4); mettre(inv, r, Material.LEATHER, 8);
                mettre(inv, r, Material.STRING, 4); mettre(inv, r, Material.STONE_AXE, 1); mettre(inv, r, Material.STONE_PICKAXE, 1);
                mettre(inv, r, Material.CAMPFIRE, 1); mettre(inv, r, Material.WHEAT_SEEDS, 6); mettre(inv, r, Material.OAK_SAPLING, 1);
                for (int i = 0; i < 4; i++) inv.addItem(plugin.objets().eauPure());
            }
            case "port" -> {
                int n = List.of(Carte.PORTS).indexOf(c.lieu());
                if (n >= 0) inv.setItem(4, plugin.objets().cleVanne(n));
                mettre(inv, r, Material.DIAMOND, 2 + r.nextInt(3)); mettre(inv, r, Material.GOLD_INGOT, 5 + r.nextInt(8));
                mettre(inv, r, Material.BONE_MEAL, 16); mettre(inv, r, Material.GOLDEN_CARROT, 6);
                mettre(inv, r, new Material[]{Material.MELON_SEEDS, Material.POTATO, Material.CARROT, Material.BEETROOT_SEEDS}[Math.max(0, n)], 6);
            }
            case "atlantide" -> {
                inv.setItem(4, new ItemStack(Material.TRIDENT)); inv.setItem(22, new ItemStack(Material.HEART_OF_THE_SEA));
                mettre(inv, r, Material.NAUTILUS_SHELL, 8); mettre(inv, r, Material.GOLD_INGOT, 16); mettre(inv, r, Material.DIAMOND, 6);
                mettre(inv, r, Material.SPONGE, 3); mettre(inv, r, Material.GOLDEN_APPLE, 2);
            }
            case "ruine" -> {
                Object[][] table = {{Material.GOLD_NUGGET, 14}, {Material.PRISMARINE_SHARD, 10}, {Material.PRISMARINE_CRYSTALS, 6}, {Material.QUARTZ, 8},
                    {Material.LAPIS_LAZULI, 8}, {Material.COPPER_INGOT, 12}, {Material.NAUTILUS_SHELL, 1}, {Material.GLASS_BOTTLE, 2}, {Material.BONE_MEAL, 10},
                    {Material.CLAY_BALL, 12}, {Material.EXPERIENCE_BOTTLE, 4}, {Material.SUGAR_CANE, 2}};
                for (int i = 0; i < 4 + r.nextInt(3); i++) { Object[] o = table[r.nextInt(table.length)]; mettre(inv, r, (Material) o[0], 1 + r.nextInt((int) o[1])); }
                if (r.nextInt(3) == 0) inv.addItem(plugin.objets().eauPure());
            }
            case "bonde" -> { mettre(inv, r, Material.GOLDEN_APPLE, 4); mettre(inv, r, Material.TORCH, 32); for (int i = 0; i < 4; i++) inv.addItem(plugin.objets().eauPure()); }
            default -> {
                Object[][] table = {{Material.BREAD, 5}, {Material.COAL, 9}, {Material.IRON_INGOT, 6}, {Material.STRING, 5}, {Material.LEATHER, 4},
                    {Material.GLASS_BOTTLE, 3}, {Material.OAK_LOG, 10}, {Material.WHEAT_SEEDS, 5}, {Material.PAPER, 6}, {Material.COOKED_COD, 5},
                    {Material.LEAD, 1}, {Material.GOLD_INGOT, 4}, {Material.BONE_MEAL, 8}, {Material.COMPASS, 1}, {Material.DIRT, 8}};
                for (int i = 0; i < 5 + r.nextInt(3); i++) { Object[] o = table[r.nextInt(table.length)]; mettre(inv, r, (Material) o[0], 1 + r.nextInt((int) o[1])); }
                if (r.nextInt(3) == 0) inv.addItem(plugin.objets().eauPure());
                if (r.nextInt(6) == 0) mettre(inv, r, Material.DIAMOND, 1);
                if (c.table().equals("recit")) mettre(inv, r, Material.IRON_INGOT, 6);
            }
        }
    }

    private static void mettre(Inventory inv, Random r, Material m, int n) {
        for (int essai = 0; essai < 20; essai++) {
            int k = r.nextInt(inv.getSize());
            if (inv.getItem(k) == null) { inv.setItem(k, new ItemStack(m, n)); return; }
        }
        inv.addItem(new ItemStack(m, n));
    }
}
