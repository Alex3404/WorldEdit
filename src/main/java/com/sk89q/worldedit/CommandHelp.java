package com.sk89q.worldedit;

import java.lang.reflect.Method;
import java.util.*;
import com.sk89q.minecraft.util.commands.Command;
import com.sk89q.minecraft.util.commands.CommandsManager;
import com.sk89q.minecraft.util.commands.NestedCommand;

/** Writes the in-game help for commands. */
public class CommandHelp {
    private static final int PAGE_SIZE = 8;
    private static final int LINE_WIDTH = 55;
    /** The server's own commands, which have no PluginCommand to look up. */
    private static final List<String> SERVER_COMMANDS = Arrays.asList(
            "help", "list", "stop", "op", "deop", "ban", "ban-ip", "pardon",
            "pardon-ip", "kick", "tp", "give", "tell", "whitelist", "say", "me",
            "kill", "save-all", "save-on", "save-off");

    private final CommandsManager<LocalPlayer> commands;

    CommandHelp(CommandsManager<LocalPlayer> commands) {
        this.commands = commands;
    }

    /** Handles the arguments of //help: nothing, a page number or a command. */
    public void help(LocalPlayer player, String[] args) {
        if (args.length == 0) {
            list(player, 1);
        } else if (args.length == 1 && args[0].matches("\\d{1,6}")) {
            list(player, Integer.parseInt(args[0]));
        } else if (!show(player, args)) {
            if (!suggest(player, args[0])) {
                player.printError("No such command: " + args[0] + ". See //help.");
            }
        }
    }

    /**
     * Explains the command that the words name, ignoring any arguments after it.
     *
     * @return false if they name no command
     */
    public boolean show(LocalPlayer player, String[] words) {
        List<String> path = new ArrayList<String>();
        Method method = find(words, path);
        if (method == null) {
            return false;
        }
        Command cmd = method.getAnnotation(Command.class);
        String[] names = path.toArray(new String[path.size()]);
        String name = "/" + join(path, " ");

        title(player, name, cmd.desc());
        NestedCommand nested = method.getAnnotation(NestedCommand.class);
        if (nested == null) {
            wrap(player, "Usage: " + commands.getUsage(names, names.length - 1, cmd).trim());
        }
        if (cmd.help().length() > 0) {
            wrap(player, cmd.help());
        }
        if (nested != null) {
            Set<String> subs = new TreeSet<String>();
            for (Method sub : commands.getSubcommands(method).values()) {
                subs.add(sub.getAnnotation(Command.class).aliases()[0]);
            }
            wrap(player, "Subcommands: " + join(subs, ", ") + ". See //help "
                    + path.get(0) + " <name>.");
        }
        return true;
    }

    /** Points to the full help of the command being run. */
    public void hint(LocalPlayer player, String[] words) {
        List<String> path = new ArrayList<String>();
        if (find(words, path) != null) {
            player.print("Type //help " + join(path, " ") + " for help.");
        }
    }

    /**
     * Suggests the //command closest to a mistyped one.
     *
     * @return false if none is close
     */
    public boolean suggest(LocalPlayer player, String typed) {
        String word = typed.toLowerCase().replaceFirst("^/+", "");
        int best = word.length() <= 3 ? 2 : 3;
        String match = null;
        for (Map.Entry<String, Method> entry
                : new TreeMap<String, Method>(commands.getSubcommands(null)).entrySet()) {
            String alias = entry.getKey();
            if (!alias.startsWith("/") || !allowed(player, entry.getValue())) {
                continue;
            }
            int distance = distance(word, alias.substring(1));
            if (distance < best) {
                best = distance;
                match = alias;
            }
        }
        if (match == null) {
            return false;
        }
        offer(player, match);
        return true;
    }

    /**
     * Suggests a command for an unknown one typed with a single slash. This is
     * stricter than {@link #suggest}, as the name may belong to another plugin.
     *
     * @param typed the command without its slash
     * @return false if it is the server's or none is close
     */
    public boolean suggestSingle(LocalPlayer player, String typed) {
        String word = typed.toLowerCase();
        if (SERVER_COMMANDS.contains(word)) {
            return false;
        }
        Map<String, Method> map = commands.getSubcommands(null);
        // A forgotten slash, such as /paste
        Method method = map.get("/" + word);
        if (method != null && allowed(player, method)) {
            offer(player, "/" + word);
            return true;
        }
        if (word.length() < 4) {
            return false;
        }
        for (Map.Entry<String, Method> entry
                : new TreeMap<String, Method>(map).entrySet()) {
            String alias = entry.getKey();
            if (!alias.startsWith("/") && allowed(player, entry.getValue())
                    && distance(word, alias) == 1) {
                offer(player, alias);
                return true;
            }
        }
        return false;
    }

    private void offer(LocalPlayer player, String alias) {
        player.printError("Unknown command. Did you mean /" + alias + "?");
        player.print("Type //help " + alias.replace("/", "") + " for help.");
    }

    /** Follows the words down the command tree, recording the ones used. */
    private Method find(String[] words, List<String> path) {
        Method found = null;
        Map<String, Method> map = commands.getSubcommands(null);
        for (String word : words) {
            if (map == null) {
                break;
            }
            String name = word.toLowerCase();
            if (found == null) {
                // Accept "paste", "/paste" and "//paste" for //paste
                String bare = name.replaceFirst("^/+", "");
                String typed = name.startsWith("/") ? name.substring(1) : name;
                name = map.containsKey(name) ? name
                        : map.containsKey(typed) ? typed
                        : map.containsKey("/" + bare) ? "/" + bare : bare;
            }
            Method next = map.get(name);
            if (next == null) {
                break;
            }
            found = next;
            path.add(name);
            map = commands.getSubcommands(found);
        }
        return found;
    }

    private void list(LocalPlayer player, int page) {
        Map<String, String> lines = new TreeMap<String, String>();
        for (Method method : commands.getSubcommands(null).values()) {
            Command cmd = method.getAnnotation(Command.class);
            if (allowed(player, method)) {
                String name = "/" + cmd.aliases()[0];
                String desc = cmd.desc();
                int room = LINE_WIDTH - name.length() - 3;
                if (desc.length() > room) {
                    desc = desc.substring(0, Math.max(0, room - 3)) + "...";
                }
                lines.put(cmd.aliases()[0].replace("/", ""), entry(name, desc));
            }
        }
        int pages = Math.max(1, (lines.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        page = Math.max(1, Math.min(page, pages));
        player.print("WorldEdit commands, page " + page + "/" + pages
                + ". //help <page|command>");
        List<String> all = new ArrayList<String>(lines.values());
        for (int i = (page - 1) * PAGE_SIZE; i < Math.min(all.size(), page * PAGE_SIZE); ++i) {
            player.printRaw(all.get(i));
        }
    }

    private boolean allowed(LocalPlayer player, Method method) {
        com.sk89q.minecraft.util.commands.CommandPermissions perms = method
                .getAnnotation(com.sk89q.minecraft.util.commands.CommandPermissions.class);
        if (perms == null) {
            return true;
        }
        for (String perm : perms.value()) {
            if (player.hasPermission(perm)) {
                return true;
            }
        }
        return false;
    }

    /** Green command, dark gray dash, white text. Beta has no reset code. */
    private static String entry(String name, String desc) {
        return "\u00A7a" + name + " \u00A78- \u00A7f" + desc;
    }

    private void title(LocalPlayer player, String name, String desc) {
        // Colours do not carry over to a new line, so colour each one
        String first = null;
        for (String line : split(name + " - " + desc)) {
            if (first == null) {
                first = line;
                player.printRaw(entry(name, line.substring(Math.min(line.length(),
                        name.length() + 3))));
            } else {
                player.printRaw("\u00A7f" + line);
            }
        }
    }

    /** The beta client cuts long chat lines badly, so break them at spaces. */
    private void wrap(LocalPlayer player, String text) {
        for (String line : split(text)) {
            player.print(line);
        }
    }

    private static List<String> split(String text) {
        List<String> lines = new ArrayList<String>();
        StringBuilder line = new StringBuilder();
        for (String word : text.trim().split(" +")) {
            if (line.length() > 0 && line.length() + 1 + word.length() > LINE_WIDTH) {
                lines.add(line.toString());
                line.setLength(0);
            }
            line.append(line.length() > 0 ? " " : "").append(word);
        }
        lines.add(line.toString());
        return lines;
    }

    private static String join(Collection<String> words, String between) {
        StringBuilder out = new StringBuilder();
        for (String word : words) {
            out.append(out.length() > 0 ? between : "").append(word);
        }
        return out.toString();
    }

    /** Edits between two words, counting a swap of neighbours as one. */
    private static int distance(String a, String b) {
        int[][] d = new int[a.length() + 1][b.length() + 1];
        for (int i = 0; i <= a.length(); ++i) {
            for (int j = 0; j <= b.length(); ++j) {
                if (i == 0 || j == 0) {
                    d[i][j] = i + j;
                    continue;
                }
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                d[i][j] = Math.min(Math.min(d[i - 1][j], d[i][j - 1]) + 1,
                        d[i - 1][j - 1] + cost);
                if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2)
                        && a.charAt(i - 2) == b.charAt(j - 1)) {
                    d[i][j] = Math.min(d[i][j], d[i - 2][j - 2] + 1);
                }
            }
        }
        return d[a.length()][b.length()];
    }
}
