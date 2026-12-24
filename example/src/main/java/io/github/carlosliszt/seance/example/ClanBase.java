/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.example;

import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.Wither;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerEditBookEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.event.player.PlayerToggleSprintEvent;

import java.util.function.Predicate;

/**
 * The base of the clans: a platform with a vault for members, a safe that can't be broken and a recruiter.
 *
 * @author Carlos Miguel
 * @since 1.1.0
 */
final class ClanBase implements Listener {

    private static final int FLOOR = 100;
    private static final int HEAD = FLOOR + 2;
    private static final int SIZE = 8;
    private static final int VAULT = 5;
    private static final int WALL = -5;
    private static final String RECRUITER = "Recruiter";

    private final Predicate<Player> members;
    private Wither boss;

    ClanBase(Predicate<Player> members) {
        this.members = members;
    }

    /**
     * Builds everything again and takes the player there.
     */
    void visit(Player player) {
        World world = player.getWorld();
        for (int x = -SIZE; x <= SIZE; x++) {
            for (int z = -SIZE; z <= SIZE; z++) {
                world.getBlockAt(x, FLOOR, z).setType(Material.STONE);
                for (int y = 1; y <= 3; y++) {
                    Material material = x == WALL && Math.abs(z) < 3 ? Material.STONE : Material.AIR;
                    world.getBlockAt(x, FLOOR + y, z).setType(material);
                }
            }
        }
        world.getBlockAt(1, FLOOR + 1, 2).setType(Material.GOLD_BLOCK);
        world.getBlockAt(2, FLOOR + 1, 1).setType(Material.DIRT);
        world.getBlockAt(-1, FLOOR + 1, 2).setType(Material.CHEST);
        world.getBlockAt(-1, FLOOR + 1, -2).setType(Material.ANVIL);

        for (Entity entity : world.getEntities()) {
            if (entity instanceof ArmorStand || entity instanceof Item) entity.remove();
        }
        ArmorStand recruiter = world.spawn(new Location(world, 1.5, FLOOR + 1, -1.5), ArmorStand.class);
        recruiter.setCustomName(ChatColor.GREEN + RECRUITER);
        recruiter.setCustomNameVisible(true);
        recruiter.setGravity(false);
        player.teleport(new Location(world, 0.5, FLOOR + 1, 0.5));
    }

    /**
     * Brings the boss of the event, half defeated, or takes it away.
     */
    void toggleEvent(World world) {
        if (boss != null) {
            boss.remove();
            boss = null;
            return;
        }
        boss = world.spawn(new Location(world, 0.5, FLOOR + 10, 0.5), Wither.class);
        boss.setCustomName(ChatColor.RED + "Event");
        boss.setHealth(150);
    }

    private boolean isRecruiter(Entity entity) {
        return entity instanceof ArmorStand;
    }

    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        boolean inBase = event.getTo().getY() >= FLOOR;
        if (inBase && event.getFrom().getY() < HEAD && event.getTo().getY() >= HEAD) {
            event.getPlayer().sendMessage("You see over the wall.");
        }
        boolean entering = inBase && event.getFrom().getX() < VAULT && event.getTo().getX() >= VAULT;
        if (!entering) return;
        Player player = event.getPlayer();
        if (members.test(player)) {
            player.sendMessage(ChatColor.GREEN + "Welcome to the vault.");
        } else {
            event.setCancelled(true);
            player.sendMessage(ChatColor.RED + "Only members enter the vault.");
        }
    }

    @EventHandler
    public void onSneak(PlayerToggleSneakEvent event) {
        event.getPlayer().sendMessage(event.isSneaking() ? "You are hidden." : "You are visible.");
    }

    @EventHandler
    public void onSprint(PlayerToggleSprintEvent event) {
        event.getPlayer().sendMessage(event.isSprinting() ? "You are running." : "You are walking.");
    }

    @EventHandler
    public void onInteract(PlayerInteractEntityEvent event) {
        if (!isRecruiter(event.getRightClicked())) return;
        event.setCancelled(true);
        event.getPlayer().sendMessage(ChatColor.YELLOW + "Do you want to join a clan?");
    }

    @EventHandler
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!isRecruiter(event.getEntity())) return;
        event.setCancelled(true);
        event.getDamager().sendMessage(ChatColor.RED + "The recruiter is a friend.");
    }

    @EventHandler
    public void onBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        if (block.getType() != Material.GOLD_BLOCK) return;
        event.setCancelled(true);
        event.getPlayer().sendMessage(ChatColor.RED + "The safe can't be broken.");
    }

    @EventHandler
    public void onPlace(BlockPlaceEvent event) {
        if (event.getBlockAgainst().getType() != Material.GOLD_BLOCK) return;
        event.setCancelled(true);
        event.getPlayer().sendMessage(ChatColor.RED + "Nothing goes on the safe.");
    }

    @EventHandler
    public void onSign(SignChangeEvent event) {
        event.getPlayer().sendMessage("Sign: " + String.join(", ", event.getLines()));
    }

    @EventHandler
    public void onBook(PlayerEditBookEvent event) {
        event.getPlayer().sendMessage("Book: " + String.join(", ", event.getNewBookMeta().getPages()));
    }
}
