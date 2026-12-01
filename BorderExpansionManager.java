package com.kodari.raceborder.manager;

import com.cryptomorin.xseries.XMaterial;
import com.cryptomorin.xseries.XItemFlag;
import com.kodari.raceborder.RaceBorderPlugin;
import com.kodari.raceborder.model.Race;
import com.kodari.raceborder.util.MessageUtil;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

public class BorderExpansionManager {
    private final RaceBorderPlugin plugin;
    private final NamespacedKey markerKey;
    private final NamespacedKey chunksKey;

    public BorderExpansionManager(RaceBorderPlugin plugin) {
        this.plugin = plugin;
        this.markerKey = new NamespacedKey(plugin, "border_expansion");
        this.chunksKey = new NamespacedKey(plugin, "border_expansion_chunks");
    }

    public ItemStack createItem(Race race, int chunks) {
        ItemStack item = XMaterial.matchXMaterial("HEAVY_CORE")
                .map(XMaterial::parseItem).orElse(null);
        if (item == null) {
            return null;
        }

        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return null;
        }
        setItemDetails(meta, race, chunks);
        XItemFlag.of("HIDE_ADDITIONAL_TOOLTIP").ifPresent(flag -> flag.set(meta));

        PersistentDataContainer data = meta.getPersistentDataContainer();
        data.set(markerKey, PersistentDataType.BYTE, (byte) 1);
        data.set(chunksKey, PersistentDataType.INTEGER, chunks);
        item.setItemMeta(meta);
        return item;
    }

    public boolean use(Player player, ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return false;
        }
        PersistentDataContainer data = item.getItemMeta().getPersistentDataContainer();
        if (!data.has(markerKey, PersistentDataType.BYTE)) {
            return false;
        }

        refreshItemForPlayer(player, item);
        Integer chunks = data.get(chunksKey, PersistentDataType.INTEGER);
        if (chunks == null || chunks <= 0) {
            player.sendMessage(MessageUtil.color("&cŠis teritorijos plėtiklis neteisingas."));
            return true;
        }

        Race race = plugin.getRaceManager().getRace(player);
        if (race == null) {
            player.sendMessage(MessageUtil.color("&cTeritorijos plėtiklį gali naudoti tik rasei priklausantis žaidėjas."));
            return true;
        }
        if (race.getWorld() == null || player.getWorld() == null
                || !race.getWorld().equals(player.getWorld().getName())
                || !plugin.getBorderManager().isInside(race, player.getLocation())) {
            player.sendMessage(MessageUtil.color("&cPlėtiklį gali panaudoti tik esamoje savo rasės teritorijoje."));
            return true;
        }

        double newSize = race.getBorderSize() + chunks * 32.0;
        plugin.getConfig().set("races." + race.getId() + ".border-size", newSize);
        plugin.saveConfig();
        plugin.reloadRaceConfiguration();

        ItemStack held = player.getInventory().getItemInMainHand();
        if (held.getAmount() <= 1) {
            player.getInventory().setItemInMainHand(null);
        } else {
            held.setAmount(held.getAmount() - 1);
        }

        player.sendMessage(MessageUtil.color("&aRasės &f" + race.getDisplayName()
                + " &ateritorija išplėsta per &f" + chunks + " chunk į visas puses."));
        return true;
    }

    public void refreshPlayerItems(Player player) {
        for (int slot = 0; slot < player.getInventory().getSize(); slot++) {
            ItemStack item = player.getInventory().getItem(slot);
            if (refreshItemForPlayer(player, item)) {
                player.getInventory().setItem(slot, item);
            }
        }
        ItemStack cursor = player.getItemOnCursor();
        if (refreshItemForPlayer(player, cursor)) {
            player.setItemOnCursor(cursor);
        }
    }

    public boolean refreshItemForPlayer(Player player, ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        PersistentDataContainer data = meta.getPersistentDataContainer();
        if (!data.has(markerKey, PersistentDataType.BYTE)) {
            return false;
        }
        Race race = plugin.getRaceManager().getRace(player);
        Integer chunks = data.get(chunksKey, PersistentDataType.INTEGER);
        setItemDetails(meta, race, chunks == null ? 0 : chunks);
        XItemFlag.of("HIDE_ADDITIONAL_TOOLTIP").ifPresent(flag -> flag.set(meta));
        item.setItemMeta(meta);
        return true;
    }

    private void setItemDetails(ItemMeta meta, Race race, int chunks) {
        String raceName = race == null ? "Nepriskirta" : race.getDisplayName();
        meta.setDisplayName(MessageUtil.color("&bRasės teritorijos plėtiklis &7(" + raceName + ")"));
        meta.setLore(List.of(
                MessageUtil.color("&7Rasė: &f" + raceName),
                MessageUtil.color("&7Plėtimas: &a" + chunks + " chunk į visas puses"),
                MessageUtil.color("&ePanaudok dešiniuoju pelės mygtuku.")));
    }
}