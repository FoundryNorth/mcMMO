package com.gmail.nossr50.commands.admin;

import static java.util.logging.Logger.getLogger;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.gmail.nossr50.MMOTestEnvironment;
import com.gmail.nossr50.database.DatabaseManager;
import com.gmail.nossr50.datatypes.player.PlayerProfile;
import com.gmail.nossr50.datatypes.skills.PrimarySkillType;
import com.gmail.nossr50.mcMMO;
import java.util.UUID;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MmoswapCommandTest extends MMOTestEnvironment {
    private final MmoswapCommand command = new MmoswapCommand();
    private final CommandSender sender = mock(CommandSender.class);
    private final Command bukkitCommand = mock(Command.class);
    private DatabaseManager database;
    private PlayerProfile first;
    private PlayerProfile second;

    @BeforeEach
    void setUp() {
        mockBaseEnvironment(getLogger(MmoswapCommandTest.class.getName()));
        database = mock(DatabaseManager.class);
        mockedMcMMO.when(mcMMO::getDatabaseManager).thenReturn(database);
        first = new PlayerProfile("First", UUID.randomUUID(), true, 0);
        second = new PlayerProfile("Second", UUID.randomUUID(), true, 0);
        first.modifySkill(PrimarySkillType.MINING, 40);
        second.modifySkill(PrimarySkillType.MINING, 2);
        when(database.loadPlayerProfile("First")).thenReturn(first);
        when(database.loadPlayerProfile("Second")).thenReturn(second);
    }

    @Test
    void missingConfirmationLeavesProfilesUntouched() {
        assertThat(command.onCommand(sender, bukkitCommand, "mmoswap",
                new String[] { "First", "Second" })).isFalse();
        verify(database, never()).saveUser(any(PlayerProfile.class));
    }

    @Test
    void nameAndUuidOfSameAccountCannotBeSwapped() {
        when(database.loadPlayerProfile(first.getUniqueId())).thenReturn(first);
        command.onCommand(sender, bukkitCommand, "mmoswap",
                new String[] { "First", first.getUniqueId().toString(), "confirm" });
        verify(database, never()).saveUser(any(PlayerProfile.class));
    }

    @AfterEach
    void tearDown() {
        cleanUpStaticMocks();
    }

    @Test
    void swapShouldSaveBothProfilesWhenBothPlayersAreOffline() {
        // Given - both saves succeed
        when(database.saveUser(any(PlayerProfile.class))).thenReturn(true);

        // When - an administrator confirms the swap
        final boolean handled = command.onCommand(sender, bukkitCommand, "mmoswap",
                new String[] { "First", "Second", "confirm" });

        // Then - both account profiles are saved with exchanged progress
        assertThat(handled).isTrue();
        assertThat(first.getSkillLevel(PrimarySkillType.MINING)).isEqualTo(2);
        assertThat(second.getSkillLevel(PrimarySkillType.MINING)).isEqualTo(40);
        verify(database).saveUser(first);
        verify(database).saveUser(second);
    }

    @Test
    void swapShouldRejectAnOnlinePlayerBeforeSaving() {
        // Given - the first account is online
        when(server.getPlayer(first.getUniqueId())).thenReturn(mock(Player.class));

        // When - an administrator confirms the swap
        command.onCommand(sender, bukkitCommand, "mmoswap",
                new String[] { "First", "Second", "confirm" });

        // Then - neither profile changes
        verify(database, never()).saveUser(any(PlayerProfile.class));
        assertThat(first.getSkillLevel(PrimarySkillType.MINING)).isEqualTo(40);
        assertThat(second.getSkillLevel(PrimarySkillType.MINING)).isEqualTo(2);
    }

    @Test
    void swapShouldRestoreFirstProfileWhenSecondSaveFails() {
        // Given - the second save fails, but restoring the first succeeds
        when(database.saveUser(first)).thenReturn(true);
        when(database.saveUser(second)).thenReturn(false);

        // When - an administrator confirms the swap
        command.onCommand(sender, bukkitCommand, "mmoswap",
                new String[] { "First", "Second", "confirm" });

        // Then - the first profile is restored and persisted
        assertThat(first.getSkillLevel(PrimarySkillType.MINING)).isEqualTo(40);
        assertThat(second.getSkillLevel(PrimarySkillType.MINING)).isEqualTo(2);
        verify(database, org.mockito.Mockito.times(2)).saveUser(first);
    }
}
