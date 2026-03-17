package com.Jakuny.autoReplant;

import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;
import java.util.stream.Collectors;

public class AutoReplant extends JavaPlugin implements Listener, CommandExecutor {

    private Set<UUID> disabledPlayers;

    @Override
    public void onEnable() {
        disabledPlayers = new HashSet<>();
        saveDefaultConfig();

        List<String> uuids = getConfig().getStringList("disabled-players");
        for (String uuidStr : uuids) {
            try {
                disabledPlayers.add(UUID.fromString(uuidStr));
            } catch (IllegalArgumentException ignored) {}
        }

        getServer().getPluginManager().registerEvents(this, this);
        if (getCommand("autoreplant") != null) {
            getCommand("autoreplant").setExecutor(this);
        }

        getLogger().info("AutoReplant успешно включен!");
    }

    @Override
    public void onDisable() {
        List<String> uuids = disabledPlayers.stream().map(UUID::toString).collect(Collectors.toList());
        getConfig().set("disabled-players", uuids);
        saveConfig();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Эта команда доступна только игрокам.");
            return true;
        }

        UUID uuid = player.getUniqueId();
        if (disabledPlayers.contains(uuid)) {
            disabledPlayers.remove(uuid);
            player.sendMessage("§a[AutoReplant] Функция автоматического сбора и посадки Включена.");
        } else {
            disabledPlayers.add(uuid);
            player.sendMessage("§c[AutoReplant] Функция автоматического сбора и посадки Отключена.");
        }
        return true;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCropHarvest(BlockBreakEvent event) {
        Player player = event.getPlayer();

        if (disabledPlayers.contains(player.getUniqueId())) {
            return;
        }

        Block block = event.getBlock();
        Material type = block.getType();

        if (type == Material.PUMPKIN || type == Material.MELON) {
            event.setCancelled(true);

            Collection<ItemStack> drops = block.getDrops(player.getInventory().getItemInMainHand(), player);

            block.setType(Material.AIR);

            giveDropsToPlayer(player, block, drops);
            playBlockSound(player, block);
            return;
        }

        if (isAgeableCrop(type)) {
            if (block.getBlockData() instanceof Ageable ageable) {
                if (ageable.getAge() == ageable.getMaximumAge()) {
                    Material seedType = getSeedType(type);

                    if (!player.getInventory().contains(seedType)) {
                        return;
                    }

                    event.setCancelled(true);

                    Collection<ItemStack> drops = block.getDrops(player.getInventory().getItemInMainHand(), player);

                    removeOneSeed(player, seedType);

                    ageable.setAge(0);
                    block.setBlockData(ageable);

                    giveDropsToPlayer(player, block, drops);
                    playBlockSound(player, block);
                }
            }
        }
    }

    private boolean isAgeableCrop(Material type) {
        return type == Material.WHEAT ||
                type == Material.CARROTS ||
                type == Material.POTATOES ||
                type == Material.BEETROOTS ||
                type == Material.NETHER_WART ||
                type == Material.COCOA;
    }

    private Material getSeedType(Material cropType) {
        return switch (cropType) {
            case WHEAT -> Material.WHEAT_SEEDS;
            case CARROTS -> Material.CARROT;
            case POTATOES -> Material.POTATO;
            case BEETROOTS -> Material.BEETROOT_SEEDS;
            case NETHER_WART -> Material.NETHER_WART;
            case COCOA -> Material.COCOA_BEANS;
            default -> null;
        };
    }

    private void giveDropsToPlayer(Player player, Block block, Collection<ItemStack> drops) {
        for (ItemStack drop : drops) {
            player.getInventory().addItem(drop).values().forEach(leftover -> {
                block.getWorld().dropItemNaturally(block.getLocation(), leftover);
            });
        }
    }

    private void playBlockSound(Player player, Block block) {
        Sound breakSound = block.getBlockData().getSoundGroup().getBreakSound();
        player.playSound(block.getLocation(), breakSound, 1.0f, 1.0f);
    }

    private void removeOneSeed(Player player, Material seedType) {
        for (int i = 0; i < player.getInventory().getSize(); i++) {
            ItemStack item = player.getInventory().getItem(i);
            if (item != null && item.getType() == seedType) {
                item.setAmount(item.getAmount() - 1);
                if (item.getAmount() <= 0) {
                    player.getInventory().setItem(i, null);
                }
                break;
            }
        }
    }
}