package com.sk89q.worldedit;

import static org.junit.Assert.assertTrue;

import java.lang.reflect.Method;
import java.util.Map;
import org.junit.Test;
import com.sk89q.minecraft.util.commands.Command;
import com.sk89q.minecraft.util.commands.CommandsManager;

public class CommandHelpTest {
    private final TestPlayer player = new TestPlayer();

    private String said(String command) {
        player.run(command);
        StringBuilder text = new StringBuilder();
        for (String message : player.messages) {
            text.append(message.replaceAll("\u00A7.", "")).append(' ');
        }
        return text.toString();
    }

    private void assertSays(String command, String expected) {
        String text = said(command);
        assertTrue(command + " said " + text, text.contains(expected));
    }

    @Test
    public void helpListsAndExplainsCommands() {
        assertSays("//help", "page 1/");
        assertSays("//help 2", "page 2/");
        for (String command : new String[] {
                "//help paste", "//help //paste", "//paste -h", "//paste -a -h" }) {
            assertSays(command, "//paste - ");
            assertSays(command, "Usage: //paste [-ao]");
        }
        assertSays("//help br sphere", "Binds a sphere brush");
        assertSays("/br -h", "Subcommands:");
        assertSays("/br", "//help br for help");
    }

    @Test
    public void helpLinesAreColoured() {
        player.run("//help paste");
        assertTrue(player.messages.get(0),
                player.messages.get(0).startsWith("\u00A7a//paste \u00A78- \u00A7fPaste"));
    }

    @Test
    public void helpHidesWhatThePlayerMayNotUse() {
        player.denied.add("worldedit.clipboard.paste");
        String all = "";
        for (int page = 1; page <= 20; ++page) {
            all += said("//help " + page);
        }
        assertTrue(all.contains("//copy - "));
        assertTrue(!all.contains("//paste - "));
    }

    @Test
    public void mistakesExplainTheCommand() {
        assertSays("//set", "Usage: //set <block>");
        assertSays("//set a b c", "Fills the whole selection");
        assertSays("//undo abc", "//help /undo for help");
        assertSays("//psate", "Did you mean //paste?");
        assertSays("//help psate", "Did you mean //paste?");
        assertTrue(!player.we.handleCommand(player, new String[] { "//qqqqqq" }));
        assertTrue(!player.we.handleCommand(player, new String[] { "/psate" }));
    }

    @Test
    public void singleSlashMistakesAreCaughtWithoutStealingCommands() {
        CommandHelp help = player.we.getHelp();
        player.messages.clear();
        assertTrue(help.suggestSingle(player, "unstcuk"));
        assertTrue(help.suggestSingle(player, "paste"));
        assertTrue(player.messages.contains("Unknown command. Did you mean /unstuck?"));
        assertTrue(player.messages.contains("Unknown command. Did you mean //paste?"));
        for (String other : new String[] { "help", "tell", "kill", "home", "spawn", "xyz" }) {
            assertTrue(other, !help.suggestSingle(player, other));
        }
    }

    @Test
    public void ownHFlagStillWorks() {
        assertTrue(said("/br sphere -h stone").indexOf("Usage:") == -1);
        assertSays("//outset -h", "only horizontally");
    }

    @Test
    public void everyCommandHasHelp() throws Exception {
        java.lang.reflect.Field field = WorldEdit.class.getDeclaredField("commands");
        field.setAccessible(true);
        check((CommandsManager<?>) field.get(player.we), null);
    }

    private void check(CommandsManager<?> commands, Method parent) {
        Map<String, Method> map = commands.getSubcommands(parent);
        for (Method method : map.values()) {
            Command cmd = method.getAnnotation(Command.class);
            assertTrue(cmd.aliases()[0] + " has no help", cmd.help().length() > 0);
            assertTrue(cmd.aliases()[0] + " has no desc", cmd.desc().length() > 0);
            if (commands.getSubcommands(method) != null) {
                check(commands, method);
            }
        }
    }
}
