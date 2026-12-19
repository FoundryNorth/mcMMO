package com.gmail.nossr50.commands.admin;

import com.gmail.nossr50.database.DatabaseManager;
import com.gmail.nossr50.datatypes.player.PlayerProfile;
import com.gmail.nossr50.locale.LocaleLoader;
import com.gmail.nossr50.mcMMO;
import com.gmail.nossr50.util.commands.CommandUtils;
import java.util.UUID;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

/** Swaps the stored skill levels and XP of two offline players. */
public final class MmoswapCommand implements CommandExecutor {
    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
            @NotNull String label, @NotNull String[] args) {
        if (args.length != 3 || !args[2].equalsIgnoreCase("confirm")) {
            return false;
        }

        if (CommandUtils.isInvalidOldUsername(sender, args[0])
                || CommandUtils.isInvalidOldUsername(sender, args[1])) {
            return true;
        }

        final DatabaseManager database = mcMMO.getDatabaseManager();
        final PlayerProfile first = loadProfile(database, args[0]);
        final PlayerProfile second = loadProfile(database, args[1]);
        if (!first.isLoaded() || first.getUniqueId() == null) {
            sender.sendMessage(LocaleLoader.getString("Commands.mmoswap.Missing", args[0]));
            return true;
        }
        if (!second.isLoaded() || second.getUniqueId() == null) {
            sender.sendMessage(LocaleLoader.getString("Commands.mmoswap.Missing", args[1]));
            return true;
        }
        if (first.getUniqueId().equals(second.getUniqueId())) {
            sender.sendMessage(LocaleLoader.getString("Commands.mmoswap.SamePlayer"));
            return true;
        }
        if (isOnline(first) || isOnline(second)) {
            sender.sendMessage(LocaleLoader.getString("Commands.mmoswap.Online"));
            return true;
        }

        first.swapSkillProgressWith(second);
        if (!database.saveUser(first)) {
            sender.sendMessage(LocaleLoader.getString("Commands.mmoswap.SaveFailed"));
            return true;
        }
        if (!database.saveUser(second)) {
            first.swapSkillProgressWith(second);
            if (!database.saveUser(first)) {
                mcMMO.p.getLogger().severe("Could not restore mcMMO skill progress for "
                        + first.getPlayerName() + " after a failed swap with "
                        + second.getPlayerName());
                sender.sendMessage(LocaleLoader.getString("Commands.mmoswap.RestoreFailed"));
            } else {
                sender.sendMessage(LocaleLoader.getString("Commands.mmoswap.SaveFailed"));
            }
            return true;
        }

        mcMMO.p.getLogger().info("Swapped mcMMO skill progress between "
                + first.getPlayerName() + " (" + first.getUniqueId() + ") and "
                + second.getPlayerName() + " (" + second.getUniqueId() + ") by "
                + sender.getName());
        sender.sendMessage(LocaleLoader.getString("Commands.mmoswap.Success",
                first.getPlayerName(), second.getPlayerName()));
        return true;
    }

    private @NotNull PlayerProfile loadProfile(@NotNull DatabaseManager database,
            @NotNull String identifier) {
        try {
            return database.loadPlayerProfile(UUID.fromString(identifier));
        } catch (IllegalArgumentException ignored) {
            return database.loadPlayerProfile(identifier);
        }
    }

    private boolean isOnline(@NotNull PlayerProfile profile) {
        return mcMMO.p.getServer().getPlayer(profile.getUniqueId()) != null;
    }
}
