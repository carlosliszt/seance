/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.example;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Clans with invitations, enough to show what can be tested.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class ClansPlugin extends JavaPlugin implements Listener {

    private static final String MENU = "Clan invitation";

    /**
     * Marks the menu, whose title can't be read in the same way in every version.
     */
    private static final class InvitationMenu implements InventoryHolder {

        @Override
        public Inventory getInventory() {
            return null;
        }
    }

    private final Map<UUID, Clan> clans = new HashMap<>();
    private final Map<UUID, Clan> invitations = new HashMap<>();

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) return false;
        Player player = (Player) sender;
        if (args.length == 2 && args[0].equals("create")) create(player, args[1]);
        else if (args.length == 2 && args[0].equals("invite")) invite(player, Bukkit.getPlayerExact(args[1]));
        else if (args.length == 1 && args[0].equals("menu")) openMenu(player);
        else return false;
        return true;
    }

    private void create(Player player, String tag) {
        if (clans.containsKey(player.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "You already have a clan.");
            return;
        }
        join(player, new Clan(tag));
        player.sendMessage(ChatColor.GREEN + "Clan " + ChatColor.BOLD + tag + ChatColor.GREEN + " created.");
    }

    private void invite(Player player, Player target) {
        Clan clan = clans.get(player.getUniqueId());
        if (clan == null || target == null) {
            player.sendMessage(ChatColor.RED + (clan == null ? "You don't have a clan." : "Player not found."));
            return;
        }
        invitations.put(target.getUniqueId(), clan);
        target.sendMessage(ChatColor.YELLOW + player.getName() + " invited you to " + clan.tag + ".");
        target.sendTitle(ChatColor.GOLD + "Invitation", clan.tag);
    }

    private void openMenu(Player player) {
        Clan clan = invitations.get(player.getUniqueId());
        if (clan == null) {
            player.sendMessage(ChatColor.RED + "Nobody invited you.");
            return;
        }
        Inventory menu = Bukkit.createInventory(new InvitationMenu(), 27, MENU);
        menu.setItem(11, item(Material.EMERALD, ChatColor.GREEN + "Accept", "Join " + clan.tag));
        menu.setItem(15, item(Material.REDSTONE, ChatColor.RED + "Decline", "Stay without a clan"));
        player.openInventory(menu);
    }

    private void join(Player player, Clan clan) {
        for (UUID member : clan.members) {
            Bukkit.getPlayer(member).sendMessage(ChatColor.GREEN + player.getName() + " joined the clan.");
        }
        clan.members.add(player.getUniqueId());
        clans.put(player.getUniqueId(), clan);

        Scoreboard scoreboard = Bukkit.getScoreboardManager().getNewScoreboard();
        Objective sidebar = scoreboard.registerNewObjective("clan", "dummy");
        sidebar.setDisplayName(ChatColor.GOLD + "CLAN");
        sidebar.setDisplaySlot(DisplaySlot.SIDEBAR);
        sidebar.getScore("Tag: " + clan.tag).setScore(1);
        player.setScoreboard(scoreboard);
    }

    private static ItemStack item(Material material, String name, String lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        meta.setLore(Arrays.asList(ChatColor.GRAY + lore));
        item.setItemMeta(meta);
        return item;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        event.getPlayer().getInventory().setItem(4, item(Material.PAPER, ChatColor.YELLOW + "Invitations", "Right-click"));
    }

    @EventHandler
    public void onUse(PlayerInteractEvent event) {
        boolean rightClick = event.getAction() == Action.RIGHT_CLICK_AIR || event.getAction() == Action.RIGHT_CLICK_BLOCK;
        if (rightClick && event.getItem() != null && event.getItem().getType() == Material.PAPER) openMenu(event.getPlayer());
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof InvitationMenu)) return;
        event.setCancelled(true);
        Player player = (Player) event.getWhoClicked();
        if (event.getRawSlot() == 11) join(player, invitations.remove(player.getUniqueId()));
        else if (event.getRawSlot() == 15) invitations.remove(player.getUniqueId());
        else return;
        player.closeInventory();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID player = event.getPlayer().getUniqueId();
        invitations.remove(player);
        Clan clan = clans.remove(player);
        if (clan != null) clan.members.remove(player);
    }
}
