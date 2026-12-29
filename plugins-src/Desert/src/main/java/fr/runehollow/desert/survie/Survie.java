package fr.runehollow.desert.survie;

import fr.runehollow.desert.DesertPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.data.Lightable;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Jauge d'eau et température du corps de chaque joueur, une fois par seconde. */
public final class Survie implements Listener {
    public static final class Etat {
        public double eau = 100, corps = 37, air = 25;
        boolean feu;
        int secondes;
    }

    private final DesertPlugin plugin;
    private final Climat climat;
    private final Map<UUID, Etat> etats = new HashMap<>();

    public Survie(DesertPlugin plugin, Climat climat) { this.plugin = plugin; this.climat = climat; }

    public void demarrer() {
        Bukkit.getOnlinePlayers().forEach(this::charger);
        Bukkit.getScheduler().runTaskTimer(plugin, () -> { for (Player p : Bukkit.getOnlinePlayers()) seconde(p); }, 20, 20);
    }

    public Etat etat(Player p) { return etats.computeIfAbsent(p.getUniqueId(), k -> new Etat()); }

    private void charger(Player p) {
        Etat e = etat(p);
        var d = p.getPersistentDataContainer();
        e.eau = d.getOrDefault(plugin.cle("eau"), PersistentDataType.DOUBLE, 100.0);
        e.corps = d.getOrDefault(plugin.cle("corps"), PersistentDataType.DOUBLE, 37.0);
    }
    private void ranger(Player p) {
        Etat e = etat(p);
        p.getPersistentDataContainer().set(plugin.cle("eau"), PersistentDataType.DOUBLE, e.eau);
        p.getPersistentDataContainer().set(plugin.cle("corps"), PersistentDataType.DOUBLE, e.corps);
    }
    public void sauver() { Bukkit.getOnlinePlayers().forEach(this::ranger); }

    @EventHandler public void arrivee(PlayerJoinEvent ev) { charger(ev.getPlayer()); }
    @EventHandler public void depart(PlayerQuitEvent ev) { ranger(ev.getPlayer()); etats.remove(ev.getPlayer().getUniqueId()); }
    @EventHandler public void retour(PlayerRespawnEvent ev) { Etat e = etat(ev.getPlayer()); e.eau = 60; e.corps = 37; }

    public void remettre(Player p) { Etat e = etat(p); e.eau = 100; e.corps = 37; }

    private void seconde(Player p) {
        if (!plugin.enCours() || !p.getWorld().equals(plugin.monde())) return;
        if (p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR || p.isDead()) return;
        Etat e = etat(p);
        Location l = p.getLocation();
        if (e.secondes++ % 3 == 0) e.feu = presDuFeu(l);

        int cuir = 0, metal = 0;
        for (ItemStack a : p.getInventory().getArmorContents()) {
            if (a == null) continue;
            String n = a.getType().name();
            if (n.startsWith("LEATHER_")) cuir++;
            else if (n.startsWith("IRON_") || n.startsWith("GOLDEN_") || n.startsWith("CHAINMAIL_") || n.startsWith("COPPER_") || n.startsWith("NETHERITE_")) metal++;
        }
        boolean court = p.isSprinting();
        int ciel = p.getEyeLocation().getBlock().getLightFromSky();
        var s = new Climat.Situation(p.getWorld().getTime(), l.getBlockY(), ciel, plugin.tempetes().enCours(), e.feu,
            p.isInWaterOrRain(), cuir, metal, p.getInventory().getHelmet() != null, court);
        e.air = climat.ambiante(s);
        e.corps = climat.corps(e.corps, e.air, court);
        e.eau = Math.max(0, e.eau - climat.perte(e.air, e.corps, court));
        effets(p, e);
        afficher(p, e);
    }

    private boolean presDuFeu(Location l) {
        for (int x = -4; x <= 4; x++) for (int y = -2; y <= 2; y++) for (int z = -4; z <= 4; z++) {
            Block b = l.getBlock().getRelative(x, y, z);
            Material m = b.getType();
            if (m == Material.FIRE || m == Material.LAVA) return true;
            if ((m == Material.CAMPFIRE || m == Material.SOUL_CAMPFIRE || m == Material.FURNACE || m == Material.SMOKER || m == Material.BLAST_FURNACE)
                && b.getBlockData() instanceof Lightable f && f.isLit()) return true;
        }
        return false;
    }

    private void effet(Player p, PotionEffectType t, int niveau) { p.addPotionEffect(new PotionEffect(t, 60, niveau, true, false, false)); }

    private void effets(Player p, Etat e) {
        boolean blesse = e.secondes % 4 == 0;
        if (e.eau < 25 || e.corps > 39.7 || e.corps < 35.6) effet(p, PotionEffectType.SLOWNESS, 0);
        if (e.eau < 12) { effet(p, PotionEffectType.MINING_FATIGUE, 0); effet(p, PotionEffectType.WEAKNESS, 0); }
        if (e.eau <= 0 && blesse) p.damage(1.5);
        if (e.corps > 40.6 && blesse) p.damage(1);
        if (e.corps > 41 && e.secondes % 20 == 0) p.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, 160, 0, true, false, false));
        p.setFreezeTicks(e.corps < 35.6 ? Math.min(p.getMaxFreezeTicks() - 10, 100) : 0);
        if (e.corps < 34.9 && blesse) p.damage(1);
        if (e.eau < 25 && e.secondes % 15 == 0) p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_BREATH, 0.6f, 0.7f);
    }

    /** Barre d'action : lisible telle quelle sur Java et sur Bedrock, sans pack de ressources. */
    private void afficher(Player p, Etat e) {
        int plein = (int) Math.ceil(e.eau / 5);
        TextColor eau = e.eau < 12 ? NamedTextColor.RED : e.eau < 25 ? NamedTextColor.GOLD : NamedTextColor.AQUA;
        TextColor corps = e.corps > 40.6 || e.corps < 34.9 ? NamedTextColor.RED : e.corps > 39.7 ? NamedTextColor.GOLD : e.corps < 35.6 ? NamedTextColor.BLUE : NamedTextColor.GREEN;
        p.sendActionBar(Component.text("Eau ", NamedTextColor.GRAY)
            .append(Component.text("|".repeat(plein), eau)).append(Component.text("|".repeat(20 - plein), NamedTextColor.DARK_GRAY))
            .append(Component.text("   Air ", NamedTextColor.GRAY)).append(Component.text(Math.round(e.air) + "°", NamedTextColor.WHITE))
            .append(Component.text("   Corps ", NamedTextColor.GRAY))
            .append(Component.text(String.format(java.util.Locale.FRANCE, "%.1f°", e.corps), corps)));
    }

    // ------------------------------------------------------------------ boire

    private void boire(Player p, String type) {
        Etat e = etat(p);
        double gain = switch (type) { case "pure" -> 45; case "cactus" -> 20; default -> 28; };
        e.eau = Math.min(100, e.eau + gain);
        if (e.corps > 37.5) e.corps -= 0.5;
        if (type.equals("brute") && ThreadLocalRandom.current().nextDouble() < plugin.getConfig().getDouble("soif.risque-eau-brute", 0.25)) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, 200, 0));
            p.addPotionEffect(new PotionEffect(PotionEffectType.HUNGER, 300, 1));
            p.sendMessage(Component.text("Cette eau avait un goût de sel et de métal.", NamedTextColor.GRAY));
        }
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void consomme(PlayerItemConsumeEvent ev) {
        String t = plugin.objets().typeBoisson(ev.getItem());
        if (t != null) { boire(ev.getPlayer(), t); return; }
        double g = switch (ev.getItem().getType()) {
            case MELON_SLICE -> 8;
            case APPLE, GOLDEN_APPLE, SWEET_BERRIES, GLOW_BERRIES -> 5;
            case MUSHROOM_STEW, BEETROOT_SOUP, RABBIT_STEW, SUSPICIOUS_STEW, MILK_BUCKET, HONEY_BOTTLE -> 18;
            default -> 0;
        };
        Etat e = etat(ev.getPlayer());
        e.eau = Math.min(100, e.eau + g);
    }

    @EventHandler
    public void gourde(PlayerInteractEvent ev) {
        if (ev.getAction() != Action.RIGHT_CLICK_AIR && ev.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack i = ev.getItem();
        int n = plugin.objets().gorgees(i);
        if (n < 0 || ev.getHand() == null) return;
        Player p = ev.getPlayer();
        if (p.hasCooldown(Material.LEATHER)) return;
        // Un coffre, une porte ou un socle visé passe avant la gourde.
        if (ev.getClickedBlock() != null && ev.getClickedBlock().getType().isInteractable() && !p.isSneaking()) return;
        EquipmentSlot main = ev.getHand();
        RayTraceResult vise = p.rayTraceBlocks(5, FluidCollisionMode.ALWAYS);
        Block b = vise == null ? null : vise.getHitBlock();
        if (b != null && b.getType() == Material.WATER) {
            plugin.objets().remplir(i, Objets.GOURDE_MAX, false);
            p.playSound(p.getLocation(), Sound.ITEM_BOTTLE_FILL, 1, 0.8f);
        } else if (n > 0) {
            boolean pure = plugin.objets().gourdePure(i);
            boire(p, pure ? "pure" : "brute");
            plugin.objets().remplir(i, n - 1, pure);
            p.playSound(p.getLocation(), Sound.ENTITY_GENERIC_DRINK, 1, 1);
        } else {
            // Vide : transvase une bouteille d'eau purifiée si le joueur en a.
            ItemStack[] sac = p.getInventory().getStorageContents();
            int remplies = 0;
            for (int k = 0; k < sac.length && remplies < Objets.GOURDE_MAX; k++) if ("pure".equals(plugin.objets().typeBoisson(sac[k]))) {
                p.getInventory().setItem(k, new ItemStack(Material.GLASS_BOTTLE));
                remplies++;
            }
            if (remplies == 0) { p.sendActionBar(Component.text("La gourde est vide.", NamedTextColor.RED)); return; }
            plugin.objets().remplir(i, remplies, true);
            p.playSound(p.getLocation(), Sound.ITEM_BOTTLE_EMPTY, 1, 1);
        }
        p.getInventory().setItem(main, i);
        p.setCooldown(Material.LEATHER, 20);
        ev.setCancelled(true);
    }
}
