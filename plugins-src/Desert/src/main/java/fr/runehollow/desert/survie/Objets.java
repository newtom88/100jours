package fr.runehollow.desert.survie;

import fr.runehollow.desert.DesertPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionType;

import java.util.List;

/** Objets de survie : eau purifiée, jus de cactus, gourde et clés de vanne. */
public final class Objets {
    public static final int GOURDE_MAX = 6;
    private static final String[] PORTS = {"Port-Blanc", "Port-Brique", "Port-Cuivre", "Port-Verre"};
    private final DesertPlugin plugin;

    public Objets(DesertPlugin plugin) { this.plugin = plugin; }

    private static Component texte(String s, NamedTextColor c) { return Component.text(s, c).decoration(TextDecoration.ITALIC, false); }

    public ItemStack eauBrute() {
        ItemStack i = new ItemStack(Material.POTION);
        i.editMeta(PotionMeta.class, m -> m.setBasePotionType(PotionType.WATER));
        return i;
    }

    private ItemStack boisson(String type, String nom, Color couleur, String aide) {
        ItemStack i = new ItemStack(Material.POTION);
        i.editMeta(PotionMeta.class, m -> {
            m.setBasePotionType(PotionType.WATER);
            m.setColor(couleur);
            m.displayName(texte(nom, NamedTextColor.AQUA));
            m.lore(List.of(texte(aide, NamedTextColor.GRAY)));
            m.getPersistentDataContainer().set(plugin.cle("boisson"), PersistentDataType.STRING, type);
        });
        return i;
    }

    public ItemStack eauPure() { return boisson("pure", "Eau purifiée", Color.fromRGB(0x9BE4FF), "Sans danger."); }
    public ItemStack jusCactus() { return boisson("cactus", "Jus de cactus", Color.fromRGB(0x7BC043), "Amer, mais ça tient debout."); }

    public String typeBoisson(ItemStack i) {
        if (i == null || i.getType() != Material.POTION || !i.hasItemMeta()) return null;
        String t = i.getItemMeta().getPersistentDataContainer().get(plugin.cle("boisson"), PersistentDataType.STRING);
        if (t != null) return t;
        return i.getItemMeta() instanceof PotionMeta m && m.getBasePotionType() == PotionType.WATER ? "brute" : null;
    }

    public ItemStack gourde(int gorgees, boolean pure) {
        ItemStack i = new ItemStack(Material.LEATHER);
        i.editMeta(m -> regler(m, gorgees, pure));
        return i;
    }

    private void regler(ItemMeta m, int gorgees, boolean pure) {
        m.displayName(texte("Gourde (" + gorgees + "/" + GOURDE_MAX + ")", gorgees == 0 ? NamedTextColor.GRAY : NamedTextColor.AQUA));
        m.lore(List.of(texte(gorgees == 0 ? "Vide." : pure ? "Eau purifiée." : "Eau brute : risque d'être malade.", NamedTextColor.GRAY),
            texte("Clic droit sur l'eau : remplir. Clic droit : boire.", NamedTextColor.DARK_GRAY)));
        m.setMaxStackSize(1);
        m.getPersistentDataContainer().set(plugin.cle("gourde"), PersistentDataType.INTEGER, gorgees);
        m.getPersistentDataContainer().set(plugin.cle("gourde_pure"), PersistentDataType.INTEGER, pure ? 1 : 0);
    }

    /** Gorgées restantes, ou -1 si ce n'est pas une gourde. */
    public int gorgees(ItemStack i) {
        if (i == null || i.getType() != Material.LEATHER || !i.hasItemMeta()) return -1;
        Integer n = i.getItemMeta().getPersistentDataContainer().get(plugin.cle("gourde"), PersistentDataType.INTEGER);
        return n == null ? -1 : n;
    }
    public boolean gourdePure(ItemStack i) {
        Integer n = i.getItemMeta().getPersistentDataContainer().get(plugin.cle("gourde_pure"), PersistentDataType.INTEGER);
        return n != null && n == 1;
    }
    public void remplir(ItemStack i, int gorgees, boolean pure) { i.editMeta(m -> regler(m, gorgees, pure)); }

    public ItemStack cleVanne(int port) {
        ItemStack i = new ItemStack(Material.TRIPWIRE_HOOK);
        i.editMeta(m -> {
            m.displayName(texte("Clé de " + PORTS[port], NamedTextColor.GOLD));
            m.lore(List.of(texte("Lourde, froide, faite pour une seule serrure.", NamedTextColor.GRAY)));
            m.setEnchantmentGlintOverride(true);
            m.setMaxStackSize(1);
            m.getPersistentDataContainer().set(plugin.cle("vanne"), PersistentDataType.INTEGER, port);
        });
        return i;
    }
    public int vanne(ItemStack i) {
        if (i == null || i.getType() != Material.TRIPWIRE_HOOK || !i.hasItemMeta()) return -1;
        Integer n = i.getItemMeta().getPersistentDataContainer().get(plugin.cle("vanne"), PersistentDataType.INTEGER);
        return n == null ? -1 : n;
    }

    public void recettes() {
        FurnaceRecipe pure = new FurnaceRecipe(plugin.cle("eau_pure"), eauPure(), new RecipeChoice.ExactChoice(eauBrute()), 0.1f, 160);
        ShapelessRecipe jus = new ShapelessRecipe(plugin.cle("jus_cactus"), jusCactus());
        jus.addIngredient(2, Material.CACTUS).addIngredient(Material.GLASS_BOTTLE);
        ShapedRecipe gourde = new ShapedRecipe(plugin.cle("gourde"), gourde(0, true));
        gourde.shape(" S ", "LBL", " L ");
        gourde.setIngredient('S', Material.STRING);
        gourde.setIngredient('L', Material.LEATHER);
        gourde.setIngredient('B', Material.GLASS_BOTTLE);
        for (var r : List.of(pure, jus, gourde)) { Bukkit.removeRecipe(((org.bukkit.Keyed) r).getKey()); Bukkit.addRecipe(r); }
    }
}
