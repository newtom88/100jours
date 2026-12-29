package fr.runehollow.desert;

import fr.runehollow.desert.monde.Carte;
import fr.runehollow.desert.monde.GenerateurDesert;
import fr.runehollow.desert.recit.Histoire;
import fr.runehollow.desert.recit.Mer;
import fr.runehollow.desert.survie.Climat;
import fr.runehollow.desert.survie.Objets;
import fr.runehollow.desert.survie.Survie;
import fr.runehollow.desert.survie.Tempetes;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;

public final class DesertPlugin extends JavaPlugin {
    private long graine;
    private Carte carte;
    private GenerateurDesert generateur;
    private Objets objets;
    private Survie survie;
    private Tempetes tempetes;
    private Histoire histoire;
    private Mer mer;
    private Pregeneration pregeneration;
    private YamlConfiguration donnees;

    @Override
    public void onLoad() {
        saveDefaultConfig();
        graine = getConfig().getLong("carte.graine", 1789);
        carte = new Carte(graine);
        generateur = new GenerateurDesert(carte, graine);
    }

    @Override
    public ChunkGenerator getDefaultWorldGenerator(String monde, String id) { return generateur; }

    @Override
    public void onEnable() {
        donnees = YamlConfiguration.loadConfiguration(new File(getDataFolder(), "partie.yml"));
        var c = getConfig();
        Climat climat = new Climat(new Climat.Reglages(c.getDouble("chaleur.nuit", 4), c.getDouble("chaleur.midi", 42),
            c.getDouble("chaleur.tempete", 5), c.getDouble("soif.perte-par-minute", 3)));
        objets = new Objets(this);
        histoire = new Histoire(this);
        mer = new Mer(this);
        tempetes = new Tempetes(this);
        survie = new Survie(this, climat);
        for (var ecouteur : new org.bukkit.event.Listener[]{histoire, mer, survie}) Bukkit.getPluginManager().registerEvents(ecouteur, this);

        pregeneration = new Pregeneration(this);
        Commandes commandes = new Commandes(this);
        for (String nom : new String[]{"desert", "carnet"}) {
            PluginCommand cmd = getCommand(nom);
            if (cmd != null) { cmd.setExecutor(commandes); cmd.setTabCompleter(commandes); }
        }
        // Les mondes sont chargés après les plugins STARTUP : on règle la bordure au premier tick.
        Bukkit.getScheduler().runTask(this, () -> {
            World w = monde();
            if (w == null) { getLogger().severe("Monde introuvable : vérifie carte.monde dans config.yml."); return; }
            if (!(w.getGenerator() instanceof GenerateurDesert))
                getLogger().severe("Le monde « " + w.getName() + " » n'utilise pas la carte du désert. Vérifie bukkit.yml, puis supprime ce monde et relance.");
            w.getWorldBorder().setCenter(0, 0);
            w.getWorldBorder().setSize(10000);
            objets.recettes();
            survie.demarrer(); tempetes.demarrer(); histoire.demarrer(); mer.reprendre(); pregeneration.reprendre();
        });
    }

    @Override
    public void onDisable() { if (survie != null) survie.sauver(); if (donnees != null) sauver(); }

    public World monde() {
        String nom = getConfig().getString("carte.monde", "");
        return nom.isBlank() ? (Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().get(0)) : Bukkit.getWorld(nom);
    }

    public boolean enCours() { return donnees.contains("debut"); }
    /** Jour de l'aventure, à partir de 1 ; 0 si elle n'a pas commencé. */
    public int jour() {
        World w = monde();
        return !enCours() || w == null ? 0 : (int) ((w.getFullTime() - donnees.getLong("debut")) / 24000) + 1;
    }

    public void sauver() {
        try { donnees.save(new File(getDataFolder(), "partie.yml")); }
        catch (IOException e) { getLogger().severe("Sauvegarde impossible : " + e.getMessage()); }
    }

    public NamespacedKey cle(String nom) { return new NamespacedKey(this, nom); }
    public YamlConfiguration donnees() { return donnees; }
    public Carte carte() { return carte; }
    public GenerateurDesert generateur() { return generateur; }
    public Objets objets() { return objets; }
    public Survie survie() { return survie; }
    public Tempetes tempetes() { return tempetes; }
    public Histoire histoire() { return histoire; }
    public Pregeneration pregeneration() { return pregeneration; }
    public Mer mer() { return mer; }
}
