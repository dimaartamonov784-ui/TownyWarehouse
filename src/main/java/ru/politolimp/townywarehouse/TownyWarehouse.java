package ru.politolimp.townywarehouse;

import com.palmergames.bukkit.towny.TownyAPI;
import com.palmergames.bukkit.towny.TownyCommandAddonAPI;
import com.palmergames.bukkit.towny.event.DeleteTownEvent;
import com.palmergames.bukkit.towny.object.AddonCommand;
import com.palmergames.bukkit.towny.object.Resident;
import com.palmergames.bukkit.towny.object.Town;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class TownyWarehouse extends JavaPlugin implements CommandExecutor, Listener {

    private final Map<UUID, Inventory> townInventories = new HashMap<>();
    private File storageFile;
    private YamlConfiguration storageConfig;

    @Override
    public void onEnable() {
        if (!getDataFolder().exists()) {
            getDataFolder().mkdirs();
        }
        storageFile = new File(getDataFolder(), "warehouses.yml");
        storageConfig = YamlConfiguration.loadConfiguration(storageFile);

        // Регистрируем /t inv прямо в командное дерево Towny
        AddonCommand invCommand = new AddonCommand(TownyCommandAddonAPI.CommandType.TOWN, "inv", this);
        TownyCommandAddonAPI.addSubCommand(invCommand);

        Bukkit.getPluginManager().registerEvents(this, this);
        getLogger().info("TownyWarehouse успешно запущен!");
    }

    @Override
    public void onDisable() {
        saveAll();
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("Команда доступна только игрокам.", NamedTextColor.RED));
            return true;
        }

        Resident resident = TownyAPI.getInstance().getResident(player);
        if (resident == null || !resident.hasTown()) {
            player.sendMessage(Component.text("Вы не состоите в городе!", NamedTextColor.RED));
            return true;
        }

        Town town = resident.getTownOrNull();
        if (town == null) return true;

        Inventory inv = getTownInventory(town);
        player.openInventory(inv);
        return true;
    }

    private Inventory getTownInventory(Town town) {
        UUID uuid = town.getUUID();
        if (townInventories.containsKey(uuid)) {
            return townInventories.get(uuid);
        }

        Component title = Component.text("Склад города: " + town.getName(), NamedTextColor.DARK_GRAY);
        Inventory inv = Bukkit.createInventory(null, 54, title);

        List<?> savedItems = storageConfig.getList("towns." + uuid);
        if (savedItems != null) {
            for (int i = 0; i < Math.min(savedItems.size(), 54); i++) {
                Object obj = savedItems.get(i);
                if (obj instanceof ItemStack item) {
                    inv.setItem(i, item);
                }
            }
        }

        townInventories.put(uuid, inv);
        return inv;
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        Inventory closed = event.getInventory();
        for (Map.Entry<UUID, Inventory> entry : townInventories.entrySet()) {
            if (entry.getValue().equals(closed)) {
                saveTownInventory(entry.getKey(), closed);
                break;
            }
        }
    }

    @EventHandler
    public void onTownDelete(DeleteTownEvent event) {
        UUID uuid = event.getTownUUID();
        townInventories.remove(uuid);
        storageConfig.set("towns." + uuid, null);
        saveFile();
    }

    private void saveTownInventory(UUID uuid, Inventory inv) {
        storageConfig.set("towns." + uuid, inv.getContents());
        saveFile();
    }

    private void saveAll() {
        for (Map.Entry<UUID, Inventory> entry : townInventories.entrySet()) {
            storageConfig.set("towns." + entry.getKey(), entry.getValue().getContents());
        }
        saveFile();
    }

    private void saveFile() {
        try {
            storageConfig.save(storageFile);
        } catch (IOException e) {
            getLogger().severe("Не удалось сохранить склады городов: " + e.getMessage());
        }
    }
}
