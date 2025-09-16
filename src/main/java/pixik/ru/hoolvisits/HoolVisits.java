package pixik.ru.hoolvisits;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.model.user.User;
import net.luckperms.api.node.Node;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class HoolVisits extends JavaPlugin implements TabCompleter, Listener {

    private FileConfiguration visitCardsConfig;
    private File visitCardsFile;
    private LuckPerms luckPerms;

    @Override
    public void onEnable() {
        setupLuckPerms();
        createVisitCardsConfig();
        getCommand("visit").setTabCompleter(this);
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("HoolVisits включен!");
    }

    @Override
    public void onDisable() {
        saveVisitCardsConfig();
        getLogger().info("HoolVisits выключен!");
    }

    private void setupLuckPerms() {
        RegisteredServiceProvider<LuckPerms> provider = Bukkit.getServicesManager().getRegistration(LuckPerms.class);
        if (provider != null) {
            luckPerms = provider.getProvider();
        }
    }

    private void createVisitCardsConfig() {
        visitCardsFile = new File(getDataFolder(), "visitcards.yml");
        if (!visitCardsFile.exists()) {
            visitCardsFile.getParentFile().mkdirs();
            saveResource("visitcards.yml", false);
        }
        visitCardsConfig = YamlConfiguration.loadConfiguration(visitCardsFile);
    }

    private void saveVisitCardsConfig() {
        try {
            visitCardsConfig.save(visitCardsFile);
        } catch (IOException e) {
            getLogger().severe("Не удалось сохранить конфигурацию визиток: " + e.getMessage());
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("Эта команда только для игроков!", NamedTextColor.RED));
            return true;
        }

        if (args.length == 0) {
            sendHelp(player);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "create" -> handleCreate(player);
            case "open" -> {
                if (args.length < 2) {
                    player.sendMessage(Component.text("Использование: /visit open <ник>", NamedTextColor.GOLD));
                    return true;
                }
                handleOpen(player, args[1]);
            }
            case "edit" -> handleEdit(player);
            case "remove" -> handleRemove(player);
            default -> sendHelp(player);
        }

        return true;
    }

    private void handleCreate(Player player) {
        String playerName = player.getName();

        if (visitCardsConfig.contains(playerName)) {
            player.sendMessage(Component.text()
                    .append(Component.text("У вас уже есть визитка! Используйте ", NamedTextColor.GOLD))
                    .append(Component.text("/visit edit", NamedTextColor.YELLOW))
                    .append(Component.text(" для редактирования.", NamedTextColor.GOLD))
                    .build());
            return;
        }

        visitCardsConfig.set(playerName + ".description", "Нет описания");
        saveVisitCardsConfig();

        giveVisitPermission(player);

        player.sendMessage(createGoldenFrame("ВИЗИТКА СОЗДАНА!"));
        player.sendMessage(Component.text()
                .append(Component.text("Используйте ", NamedTextColor.YELLOW))
                .append(Component.text("/visit edit", NamedTextColor.WHITE))
                .append(Component.text(" для добавления описания!", NamedTextColor.YELLOW))
                .build());
    }

    private void handleOpen(Player player, String targetName) {
        if (!visitCardsConfig.contains(targetName)) {
            player.sendMessage(Component.text("Визитка игрока " + targetName + " не найдена!", NamedTextColor.RED));
            return;
        }

        String description = visitCardsConfig.getString(targetName + ".description", "Нет описания");

        player.sendMessage(createGoldenFrame("ВИЗИТКА ИГРОКА"));
        player.sendMessage(Component.text()
                .append(Component.text("Игрок: ", NamedTextColor.YELLOW))
                .append(Component.text(targetName, NamedTextColor.WHITE))
                .build());

        player.sendMessage(Component.text("Описание:", NamedTextColor.YELLOW));

        List<Component> descriptionLines = splitDescription(description);
        for (Component line : descriptionLines) {
            player.sendMessage(line);
        }

        player.sendMessage(Component.text("══════════════════════════════", NamedTextColor.GOLD));
    }

    private void handleEdit(Player player) {
        String playerName = player.getName();

        if (!visitCardsConfig.contains(playerName)) {
            player.sendMessage(Component.text("У вас нет визитки! Создайте её с помощью /visit create", NamedTextColor.RED));
            return;
        }

        player.sendMessage(createGoldenFrame("РЕДАКТИРОВАНИЕ ВИЗИТКИ"));
        player.sendMessage(Component.text()
                .append(Component.text("Напишите в чат новое описание ", NamedTextColor.YELLOW))
                .append(Component.text("(макс. 100 символов)", NamedTextColor.GOLD))
                .build());
        player.sendMessage(Component.text()
                .append(Component.text("или напишите ", NamedTextColor.YELLOW))
                .append(Component.text("отмена", NamedTextColor.WHITE))
                .append(Component.text(" для отмены.", NamedTextColor.YELLOW))
                .build());

        visitCardsConfig.set(playerName + ".editing", true);
        saveVisitCardsConfig();
    }

    @EventHandler
    public void onPlayerChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        String message = event.getMessage();
        String playerName = player.getName();

        if (visitCardsConfig.getBoolean(playerName + ".editing", false)) {
            event.setCancelled(true);

            if (message.equalsIgnoreCase("отмена")) {
                visitCardsConfig.set(playerName + ".editing", false);
                saveVisitCardsConfig();
                player.sendMessage(Component.text("Редактирование отменено.", NamedTextColor.GOLD));
                return;
            }

            if (message.length() > 100) {
                player.sendMessage(Component.text("Описание слишком длинное! Максимум 100 символов.", NamedTextColor.RED));
                return;
            }

            visitCardsConfig.set(playerName + ".description", message);
            visitCardsConfig.set(playerName + ".editing", false);
            saveVisitCardsConfig();

            player.sendMessage(createGoldenFrame("ОПИСАНИЕ ОБНОВЛЕНО!"));
        }
    }

    private void handleRemove(Player player) {
        String playerName = player.getName();

        if (!visitCardsConfig.contains(playerName)) {
            player.sendMessage(Component.text("У вас нет визитки для удаления!", NamedTextColor.RED));
            return;
        }

        visitCardsConfig.set(playerName, null);
        saveVisitCardsConfig();

        removeVisitPermission(player);

        player.sendMessage(createGoldenFrame("ВИЗИТКА УДАЛЕНА!"));
    }

    private void sendHelp(Player player) {
        player.sendMessage(createGoldenFrame("КОМАНДЫ ВИЗИТОК"));
        player.sendMessage(Component.text("/visit create - создать визитку", NamedTextColor.YELLOW));
        player.sendMessage(Component.text("/visit open <ник> - открыть визитку", NamedTextColor.YELLOW));
        player.sendMessage(Component.text("/visit edit - редактировать описание", NamedTextColor.YELLOW));
        player.sendMessage(Component.text("/visit remove - удалить визитку", NamedTextColor.YELLOW));
        player.sendMessage(Component.text("══════════════════════════════", NamedTextColor.GOLD));
    }

    private Component createGoldenFrame(String title) {
        return Component.text()
                .append(Component.text("══════════════════════════════", NamedTextColor.GOLD))
                .append(Component.newline())
                .append(Component.text(title, NamedTextColor.YELLOW, TextDecoration.BOLD))
                .append(Component.newline())
                .append(Component.text("══════════════════════════════", NamedTextColor.GOLD))
                .build();
    }

    private void giveVisitPermission(Player player) {
        if (luckPerms != null) {
            User user = luckPerms.getUserManager().getUser(player.getUniqueId());
            if (user != null) {
                user.data().add(Node.builder("visitcard.use").build());
                luckPerms.getUserManager().saveUser(user);
            }
        }
    }

    private void removeVisitPermission(Player player) {
        if (luckPerms != null) {
            User user = luckPerms.getUserManager().getUser(player.getUniqueId());
            if (user != null) {
                user.data().remove(Node.builder("visitcard.use").build());
                luckPerms.getUserManager().saveUser(user);
            }
        }
    }

    private List<Component> splitDescription(String description) {
        List<Component> lines = new ArrayList<>();
        int maxLength = 40;

        for (int i = 0; i < description.length(); i += maxLength) {
            int end = Math.min(description.length(), i + maxLength);
            String line = description.substring(i, end);
            lines.add(Component.text(line, NamedTextColor.WHITE));
        }

        return lines;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();

        if (args.length == 1) {
            completions.addAll(Arrays.asList("create", "open", "edit", "remove"));
        } else if (args.length == 2 && args[0].equalsIgnoreCase("open")) {
            for (String key : visitCardsConfig.getKeys(false)) {
                if (!key.equals("editing")) {
                    completions.add(key);
                }
            }
        }

        if (!args[args.length - 1].isEmpty()) {
            completions.removeIf(s -> !s.toLowerCase().startsWith(args[args.length - 1].toLowerCase()));
        }

        return completions;
    }
}