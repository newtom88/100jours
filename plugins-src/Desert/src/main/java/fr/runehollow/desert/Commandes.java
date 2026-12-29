package fr.runehollow.desert;

import fr.runehollow.desert.monde.Lieu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/** /desert pour l'organisateur, /carnet pour tout le monde. */
final class Commandes implements TabExecutor {
    private static final List<String> SOUS = List.of("demarrer", "statut", "jour", "tp", "cle", "gourde", "eau", "tempete", "calme", "mer", "pregenerer", "recharger");
    private final DesertPlugin plugin;

    Commandes(DesertPlugin plugin) { this.plugin = plugin; }

    private static void dire(CommandSender s, String t) { s.sendMessage(Component.text(t, NamedTextColor.GOLD)); }

    private static Integer nombre(String[] a, int i) {
        try { return a.length > i ? Integer.valueOf(a[i]) : null; } catch (NumberFormatException e) { return null; }
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String nom, String[] a) {
        if (cmd.getName().equals("carnet")) {
            if (s instanceof Player p) plugin.histoire().ouvrirCarnet(p);
            return true;
        }
        World w = plugin.monde();
        if (w == null) { dire(s, "Le monde n'est pas chargé."); return true; }
        switch (a.length == 0 ? "" : a[0].toLowerCase(Locale.ROOT)) {
            case "demarrer" -> {
                if (plugin.enCours() && !(a.length > 1 && a[1].equals("confirmer"))) {
                    dire(s, "L'aventure est au jour " + plugin.jour() + ". Pour repartir du jour 1 : /desert demarrer confirmer"); return true;
                }
                w.setTime(0);
                for (String c : List.of("lieux", "cles")) plugin.donnees().set(c, null);
                plugin.donnees().set("debut", w.getFullTime());
                plugin.sauver();
                Location d = plugin.generateur().depart(w);
                w.setSpawnLocation(d);
                for (Player p : Bukkit.getOnlinePlayers()) { p.teleport(d); p.setHealth(20); p.setFoodLevel(20); plugin.survie().remettre(p); }
                plugin.histoire().annoncerJour(1);
            }
            case "statut" -> dire(s, "Jour " + plugin.jour() + " | lieux trouvés : " + plugin.donnees().getStringList("lieux").size()
                + " | clés posées : " + plugin.donnees().getIntegerList("cles").size() + "/4 | tempête : " + (plugin.tempetes().enCours() ? "oui" : "non") + " | mer : " + (plugin.mer().montee() ? "de retour" : "absente") + plugin.pregeneration().etat());
            case "jour" -> {
                Integer j = nombre(a, 1);
                if (j == null || j < 1) { dire(s, "/desert jour <numéro>"); return true; }
                plugin.donnees().set("debut", w.getFullTime() - (j - 1) * 24000L - w.getTime());
                plugin.sauver();
                dire(s, "Jour réglé sur " + j + ".");
            }
            case "tp" -> {
                Lieu l = a.length > 1 ? plugin.carte().lieu(a[1]) : null;
                if (!(s instanceof Player p) || l == null) { dire(s, "/desert tp <lieu>, en jeu"); return true; }
                int x = l.x() + 11, z = l.z() + 11;
                // La hauteur réelle, constructions comprises, n'est connue qu'une fois le chunk chargé.
                w.getChunkAtAsync(x >> 4, z >> 4).thenAccept(c -> p.teleport(new Location(w, x + 0.5, w.getHighestBlockYAt(x, z) + 1, z + 0.5)));
            }
            case "cle" -> {
                Integer n = nombre(a, 1);
                if (!(s instanceof Player p) || n == null || n < 1 || n > 4) { dire(s, "/desert cle <1 à 4> (nord, est, sud, ouest)"); return true; }
                p.getInventory().addItem(plugin.objets().cleVanne(n - 1));
            }
            case "gourde" -> { if (s instanceof Player p) p.getInventory().addItem(plugin.objets().gourde(6, true)); }
            case "eau" -> {
                Player p = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : null;
                Integer n = nombre(a, 2);
                if (p == null) { dire(s, "/desert eau <joueur> [0 à 100]"); return true; }
                var etat = plugin.survie().etat(p);
                if (n != null) etat.eau = Math.max(0, Math.min(100, n));
                dire(s, "Eau de " + p.getName() + " : " + Math.round(etat.eau));
            }
            case "tempete" -> { plugin.tempetes().lancer(nombre(a, 1) == null ? 10 : nombre(a, 1)); dire(s, "Tempête en approche."); }
            case "calme" -> { plugin.tempetes().arreter(); dire(s, "La tempête s'arrête."); }
            case "mer" -> {
                if (a.length > 1 && a[1].equals("confirmer")) plugin.mer().lancer();
                else dire(s, "Irréversible : l'eau recouvre tout sous y = 95. Copie le monde, puis /desert mer confirmer");
            }
            case "pregenerer" -> {
                if (a.length > 1 && a[1].equals("stop")) { plugin.pregeneration().arreter(); dire(s, "Prégénération en pause. /desert pregenerer pour reprendre."); }
                else { plugin.pregeneration().lancer(); dire(s, "Prégénération lancée. Avancement dans la console et dans /desert statut."); }
            }
            case "recharger" -> { plugin.histoire().recharger(); dire(s, "Textes de histoire.yml rechargés."); }
            default -> dire(s, "/desert " + String.join(" | ", SOUS));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String nom, String[] a) {
        if (!cmd.getName().equals("desert")) return List.of();
        Stream<String> choix = a.length == 1 ? SOUS.stream() : a.length == 2 && a[0].equals("tp") ? plugin.carte().lieux.stream().map(Lieu::id) : a.length == 2 && a[0].equals("eau") ? Bukkit.getOnlinePlayers().stream().map(Player::getName) : Stream.empty();
        return choix.filter(c -> c.startsWith(a[a.length - 1].toLowerCase(Locale.ROOT))).toList();
    }
}
