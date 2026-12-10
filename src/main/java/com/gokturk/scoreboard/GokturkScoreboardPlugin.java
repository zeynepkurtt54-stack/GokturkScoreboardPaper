package com.gokturk.scoreboard;

import me.clip.placeholderapi.PlaceholderAPI;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.cacheddata.CachedMetaData;
import net.luckperms.api.model.user.User;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.Statistic;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.text.DecimalFormat;
import java.util.Locale;

public class GokturkScoreboardPlugin extends JavaPlugin implements Listener {

    private static final DecimalFormat MONEY_FORMAT = new DecimalFormat("#,##0.##");

    private LuckPerms luckPerms;
    private Economy economy;
    private boolean placeholderApiEnabled;

    private String titleText;
    private String footerText;
    private String shardPlaceholder;
    private String teamPlaceholder;

    @Override
    public void onEnable() {
        setupDefaultConfig();
        loadConfigValues();
        hookApis();

        Bukkit.getPluginManager().registerEvents(this, this);

        Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (Player online : Bukkit.getOnlinePlayers()) {
                updateScoreboard(online);
            }
        }, 20L, 20L);
    }

    @Override
    public void onDisable() {
        saveConfig();
    }

    private void setupDefaultConfig() {
        FileConfiguration cfg = getConfig();
        cfg.addDefault("ayarlar.baslik", "&6&lGöktürk");
        cfg.addDefault("ayarlar.alt-yazi", "&egokturk.gamesrv.top");
        cfg.addDefault("ayarlar.shard-placeholder", "%player_points%");
        cfg.addDefault("ayarlar.takim-placeholder", "");
        cfg.options().copyDefaults(true);
        saveConfig();
    }

    private void loadConfigValues() {
        FileConfiguration cfg = getConfig();
        titleText = color(cfg.getString("ayarlar.baslik", "&6&lGöktürk"));
        footerText = color(cfg.getString("ayarlar.alt-yazi", "&egokturk.gamesrv.top"));
        shardPlaceholder = cfg.getString("ayarlar.shard-placeholder", "%player_points%");
        teamPlaceholder = cfg.getString("ayarlar.takim-placeholder", "");
    }

    private void hookApis() {
        if (Bukkit.getPluginManager().getPlugin("LuckPerms") != null) {
            RegisteredServiceProvider<LuckPerms> lpProvider = Bukkit.getServicesManager().getRegistration(LuckPerms.class);
            if (lpProvider != null) {
                luckPerms = lpProvider.getProvider();
            }
        }

        if (Bukkit.getPluginManager().getPlugin("Vault") != null) {
            RegisteredServiceProvider<Economy> ecoProvider = Bukkit.getServicesManager().getRegistration(Economy.class);
            if (ecoProvider != null) {
                economy = ecoProvider.getProvider();
            }
        }

        placeholderApiEnabled = Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null;
    }

    private String color(String text) {
        return text == null ? "" : text.replace("&", "§");
    }

    private String getLpTag(Player player) {
        if (luckPerms != null) {
            User user = luckPerms.getUserManager().getUser(player.getUniqueId());
            if (user != null) {
                CachedMetaData meta = user.getCachedData().getMetaData();
                String prefix = meta.getPrefix();
                if (prefix != null && !prefix.trim().isEmpty()) {
                    return color(prefix.trim());
                }
            }
        }
        return "§7Tag Yok";
    }

    private String getMoney(Player player) {
        if (economy != null) {
            return MONEY_FORMAT.format(economy.getBalance(player));
        }
        if (placeholderApiEnabled) {
            String parsed = PlaceholderAPI.setPlaceholders(player, "%vault_eco_balance_formatted%");
            if (parsed != null && !parsed.isEmpty() && !parsed.startsWith("%")) {
                return color(parsed);
            }
        }
        return getConfig().getString("oyuncular." + player.getUniqueId() + ".para", "0");
    }

    private int getKills(Player player) {
        return player.getStatistic(Statistic.PLAYER_KILLS);
    }

    private String getShard(Player player) {
        if (placeholderApiEnabled && shardPlaceholder != null && !shardPlaceholder.isEmpty()) {
            String parsed = PlaceholderAPI.setPlaceholders(player, shardPlaceholder);
            if (parsed != null && !parsed.isEmpty() && !parsed.equals(shardPlaceholder)) {
                return color(parsed);
            }
        }
        return getConfig().getString("oyuncular." + player.getUniqueId() + ".shard", "0");
    }

    private String getTeam(Player player) {
        if (placeholderApiEnabled && teamPlaceholder != null && !teamPlaceholder.isEmpty()) {
            String parsed = PlaceholderAPI.setPlaceholders(player, teamPlaceholder);
            if (parsed != null && !parsed.isEmpty() && !parsed.equals(teamPlaceholder)) {
                return color(parsed);
            }
        }

        Scoreboard mainBoard = Bukkit.getScoreboardManager() != null
                ? Bukkit.getScoreboardManager().getMainScoreboard()
                : null;
        if (mainBoard != null) {
            Team team = mainBoard.getEntryTeam(player.getName());
            if (team != null) {
                String prefix = team.getPrefix();
                if (!prefix.isEmpty()) {
                    return color(prefix.trim());
                }
                return team.getName();
            }
        }

        return getConfig().getString("oyuncular." + player.getUniqueId() + ".takim", "Yok");
    }

    private void updateScoreboard(Player player) {
        Scoreboard board = player.getScoreboard();
        if (board == null || board == Bukkit.getScoreboardManager().getMainScoreboard()) {
            board = Bukkit.getScoreboardManager().getNewScoreboard();
        }

        Objective obj = board.getObjective("gokturksb");
        if (obj == null) {
            obj = board.registerNewObjective("gokturksb", Criteria.DUMMY, titleText);
            obj.setDisplaySlot(DisplaySlot.SIDEBAR);
        } else {
            obj.setDisplayName(titleText);
        }

        for (String entry : board.getEntries()) {
            board.resetScores(entry);
        }

        String para = getMoney(player);
        String lpTag = getLpTag(player);
        int kills = getKills(player);
        String shard = getShard(player);
        String takim = getTeam(player);

        setLine(board, obj, 9, "§8§m------------------");
        setLine(board, obj, 8, "§fPara: §a" + para);
        setLine(board, obj, 7, "§fTag: " + lpTag);
        setLine(board, obj, 6, "§fKill: §c" + kills);
        setLine(board, obj, 5, "§fShard: §b" + shard);
        setLine(board, obj, 4, "§fTakım: §e" + takim);
        setLine(board, obj, 3, "§7 ");
        setLine(board, obj, 2, footerText);
        setLine(board, obj, 1, "§8§m------------------ ");

        if (player.getScoreboard() != board) {
            player.setScoreboard(board);
        }
    }

    private void setLine(Scoreboard board, Objective obj, int score, String text) {
        String line = text;
        while (board.getEntries().contains(line) || line.length() > 40) {
            if (line.length() > 40) {
                line = line.substring(0, 40);
            } else {
                line = line + "§r";
            }
        }
        obj.getScore(line).setScore(score);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (event.getPlayer().isOnline()) {
                updateScoreboard(event.getPlayer());
            }
        }, 10L);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().toLowerCase(Locale.ROOT).equals("sb")) {
            return false;
        }
        if (!sender.isOp() && !sender.hasPermission("gokturk.sb.admin")) {
            sender.sendMessage("§cBu komutu sadece OP yetkisine sahip kisiler kullanabilir.");
            return true;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            reloadConfig();
            loadConfigValues();
            for (Player online : Bukkit.getOnlinePlayers()) {
                updateScoreboard(online);
            }
            sender.sendMessage("§aScoreboard ayarlari yenilendi!");
            return true;
        }
        sender.sendMessage("§eKullanim: §f/sb reload");
        return true;
    }
              }
