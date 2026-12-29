package fr.runehollow.desert.survie;

import fr.runehollow.desert.DesertPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** Tempêtes de sable : annoncées une minute avant, on n'y échappe qu'à l'abri. */
public final class Tempetes {
    private static final Particle.DustOptions SABLE = new Particle.DustOptions(Color.fromRGB(0xD9B878), 4f);
    private final DesertPlugin plugin;
    private int reste, alerte, attente;

    public Tempetes(DesertPlugin plugin) { this.plugin = plugin; }

    public boolean enCours() { return reste > 0; }

    private int entre(String chemin, int min, int max) {
        int a = plugin.getConfig().getInt(chemin + "-min", min), b = plugin.getConfig().getInt(chemin + "-max", max);
        return ThreadLocalRandom.current().nextInt(a, Math.max(a, b) + 1);
    }

    public void demarrer() {
        attente = entre("tempetes.minutes-entre", 35, 70) * 60;
        Bukkit.getScheduler().runTaskTimer(plugin, this::seconde, 20, 20);
        Bukkit.getScheduler().runTaskTimer(plugin, this::souffle, 20, 4);
    }

    public void lancer(int secondesAvant) { alerte = Math.max(1, secondesAvant); attente = 0; annoncer("L'horizon a disparu. Une tempête arrive."); }
    public void arreter() { if (reste > 0) reste = 1; alerte = 0; attente = entre("tempetes.minutes-entre", 35, 70) * 60; }

    private void seconde() {
        if (!plugin.enCours()) return;
        if (reste > 0) {
            if (--reste == 0) { attente = entre("tempetes.minutes-entre", 35, 70) * 60; annoncer("Le vent retombe."); }
            return;
        }
        if (alerte > 0) {
            if (--alerte == 0) reste = entre("tempetes.duree-minutes", 3, 6) * 60;
            return;
        }
        if (--attente <= 0 && plugin.getConfig().getBoolean("tempetes.actives", true)) lancer(60);
        else if (attente < 0) attente = 60;
    }

    private void annoncer(String s) {
        World w = plugin.monde();
        if (w == null) return;
        for (Player p : w.getPlayers()) {
            p.sendMessage(Component.text(s, NamedTextColor.GOLD));
            p.playSound(p.getLocation(), Sound.ITEM_ELYTRA_FLYING, 0.5f, 0.5f);
        }
    }

    private void souffle() {
        World w = plugin.monde();
        if (reste <= 0 || w == null) return;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double a = reste / 90.0;
        Vector vent = new Vector(Math.cos(a), 0, Math.sin(a));
        for (Player p : w.getPlayers()) {
            Location l = p.getEyeLocation();
            boolean dehors = l.getBlock().getLightFromSky() > 9;
            if (dehors) {
                // Envoyé au joueur seul : quatre joueurs proches ne multiplient pas les particules.
                w.spawnParticle(Particle.DUST, List.of(p), null, l.getX() - vent.getX() * 3, l.getY(), l.getZ() - vent.getZ() * 3, 70, 6, 3, 6, 0, SABLE, true);
                w.spawnParticle(Particle.DUST, List.of(p), null, l.getX(), l.getY() + 0.5, l.getZ(), 14, 1.6, 1, 1.6, 0, SABLE, true);
            }
            if (Bukkit.getCurrentTick() % 40 < 4) {
                p.playSound(l, Sound.ITEM_ELYTRA_FLYING, dehors ? 0.8f : 0.2f, 0.6f);
                if (dehors && p.getGameMode() == GameMode.SURVIVAL) {
                    p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 0, true, false, false));
                    if (r.nextInt(3) == 0) p.setVelocity(p.getVelocity().add(vent.clone().multiply(0.22)));
                }
            }
        }
    }
}
