package me.user.survivalrpg;

import org.bukkit.*;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.BrewEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.*;
import org.bukkit.inventory.BrewerInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

public class Main extends JavaPlugin implements Listener {

    private final NamespacedKey metKey = new NamespacedKey(this, "met_players");
    private final NamespacedKey canTpaKey = new NamespacedKey(this, "can_tpa");
    private final NamespacedKey canHomeKey = new NamespacedKey(this, "can_home");
    private final NamespacedKey potTypeKey = new NamespacedKey(this, "potion_type");

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);
        setupScoreboard();
    }

    private void setupScoreboard() {
        Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
        Team team = board.getTeam("hide_names");
        if (team == null) team = board.registerNewTeam("hide_names");
        team.setOption(Team.Option.NAME_TAG_VISIBILITY, Team.OptionStatus.NEVER);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Team team = Bukkit.getScoreboardManager().getMainScoreboard().getTeam("hide_names");
        if (team != null) team.addEntry(e.getPlayer().getName());
    }

    @Override
    public boolean onCommand(org.bukkit.command.CommandSender sender, org.bukkit.command.Command cmd, String label, String[] args) {
        if (!(sender instanceof Player player) || !label.equalsIgnoreCase("fr")) return true;

        Player target = null;
        for (Entity entity : player.getNearbyEntities(4, 4, 4)) {
            if (entity instanceof Player p && p != player) { target = p; break; }
        }

        if (target == null) {
            player.sendMessage("§c[!] Рядом никого нет для знакомства.");
            return true;
        }

        String data = player.getPersistentDataContainer().getOrDefault(metKey, PersistentDataType.STRING, "");
        if (!data.contains(target.getName())) {
            player.getPersistentDataContainer().set(metKey, PersistentDataType.STRING, data + target.getName() + ",");
            player.sendMessage("§a[+] Вы познакомились с " + target.getName() + "!");
        } else {
            player.sendMessage("§e[!] Вы уже знакомы с этим игроком.");
        }
        return true;
    }

    // Фикс для кровати: позволяем положить её в варочную стойку
    @EventHandler
    public void onInventoryClick(InventoryClickEvent e) {
        if (e.getInventory().getType() == InventoryType.BREWING && e.getSlot() == 3) {
            ItemStack cursor = e.getCursor();
            if (cursor != null && cursor.getType().toString().endsWith("_BED")) {
                e.getClickedInventory().setItem(3, cursor);
                e.getView().setCursor(null);
                e.setCancelled(true);
            }
        }
    }

    @EventHandler
    public void onBrew(BrewEvent event) {
        BrewerInventory inv = event.getContents();
        ItemStack ingredient = inv.getIngredient();
        if (ingredient == null) return;

        String type = "";
        if (ingredient.getType() == Material.COMPASS) type = "TPA";
        else if (ingredient.getType().toString().endsWith("_BED")) type = "HOME";

        if (!type.isEmpty()) {
            for (int i = 0; i < 3; i++) {
                ItemStack item = inv.getItem(i);
                if (item != null && item.getType() == Material.POTION) {
                    PotionMeta meta = (PotionMeta) item.getItemMeta();
                    meta.setDisplayName(type.equals("TPA") ? "§bЗелье Пути" : "§eЗелье Очага");
                    meta.getPersistentDataContainer().set(potTypeKey, PersistentDataType.STRING, type);
                    item.setItemMeta(meta);
                }
            }
        }
    }

    @EventHandler
    public void onDrink(PlayerItemConsumeEvent e) {
        if (e.getItem().getType() != Material.POTION) return;
        String type = e.getItem().getItemMeta().getPersistentDataContainer().get(potTypeKey, PersistentDataType.STRING);
        if (type == null) return;

        if (type.equals("TPA")) e.getPlayer().getPersistentDataContainer().set(canTpaKey, PersistentDataType.BYTE, (byte) 1);
        if (type.equals("HOME")) e.getPlayer().getPersistentDataContainer().set(canHomeKey, PersistentDataType.BYTE, (byte) 1);
        e.getPlayer().sendMessage("§6[!] Вы чувствуете, как познали магию перемещения.");
    }

    @EventHandler
    public void onCmd(PlayerCommandPreprocessEvent e) {
        String msg = e.getMessage().toLowerCase();
        Player p = e.getPlayer();

        if (msg.startsWith("/tpa ")) {
            if (!p.getPersistentDataContainer().has(canTpaKey, PersistentDataType.BYTE)) {
                e.setCancelled(true);
                p.sendMessage("§c[!] Магия TPA недоступна. Выпейте Зелье Пути.");
            } else {
                String[] parts = msg.split(" ");
                if (parts.length > 1) {
                    String target = parts[1];
                    if (!p.getPersistentDataContainer().getOrDefault(metKey, PersistentDataType.STRING, "").toLowerCase().contains(target.toLowerCase())) {
                        e.setCancelled(true);
                        p.sendMessage("§c[!] Вы не можете телепортироваться к незнакомцу.");
                    }
                }
            }
        }
        if (msg.startsWith("/home") && !p.getPersistentDataContainer().has(canHomeKey, PersistentDataType.BYTE)) {
            e.setCancelled(true);
            p.sendMessage("§c[!] Путь домой закрыт. Выпейте Зелье Очага.");
        }
    }
}