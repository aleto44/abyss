package com.example.abyss.console;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The console's commands: a name, its usage and help, what it does, and optionally what its
 * arguments can be (for Tab). Knows nothing of the game or of drawing; {@code core/GameCommands}
 * fills it and {@link Console} runs lines through it.
 */
public final class Commands {

    /** Where a command's answer goes. */
    public interface Output {
        void info(String text);

        void error(String text);
    }

    /** What a command does with its arguments (the words after its name). */
    @FunctionalInterface
    public interface Handler {
        void run(List<String> args, Output out);
    }

    /** The words the argument being typed could be, given the ones before it. */
    @FunctionalInterface
    public interface Completer {
        List<String> options(List<String> argsBefore);
    }

    /** Thrown by a handler whose arguments make no sense; the console adds the usage. */
    public static final class UsageException extends RuntimeException {
        public UsageException(String message) {
            super(message);
        }
    }

    public record Command(String name, List<String> aliases, String usage, String help,
                          Handler handler, Completer completer) {
    }

    /** What Tab did: the line to show now, and the options to list when there were several. */
    public record Completion(String line, List<String> options) {
    }

    private final Map<String, Command> byName = new LinkedHashMap<>();
    private final List<Command> commands = new ArrayList<>();

    public Command add(String name, String usage, String help, Handler handler) {
        return add(name, List.of(), usage, help, handler, null);
    }

    public Command add(String name, List<String> aliases, String usage, String help,
                       Handler handler, Completer completer) {
        Command command = new Command(name, aliases, usage, help, handler, completer);
        commands.add(command);
        byName.put(name, command);
        for (String alias : aliases) {
            byName.put(alias, command);
        }
        return command;
    }

    public List<Command> all() {
        return commands;
    }

    public Command get(String name) {
        return byName.get(name.toLowerCase(Locale.ROOT));
    }

    /**
     * Runs a line starting with "/". Unknown commands and bad arguments are reported to
     * {@code out}; nothing a command throws escapes.
     */
    public void execute(String line, Output out) {
        List<String> words = tokenize(line.strip().substring(1));
        if (words.isEmpty()) {
            return;
        }
        Command command = get(words.getFirst());
        if (command == null) {
            out.error("Unknown command /" + words.getFirst() + ". /help lists them.");
            return;
        }
        try {
            command.handler().run(words.subList(1, words.size()), out);
        } catch (UsageException e) {
            out.error(e.getMessage() + "  Usage: " + command.usage());
        } catch (RuntimeException e) {
            out.error("/" + command.name() + " failed: " + e);
        }
    }

    /**
     * Tab on a line starting with "/": completes the command name, or the argument being typed
     * when the command knows its options. One match is filled in with a space after it; several
     * are filled in as far as they agree and listed.
     */
    public Completion complete(String line) {
        if (!line.startsWith("/")) {
            return new Completion(line, List.of());
        }
        String body = line.substring(1);
        int lastSpace = body.lastIndexOf(' ');
        List<String> options = new ArrayList<>();
        String typed;
        if (lastSpace < 0) {
            typed = body;
            for (Command c : commands) {
                options.add(c.name());
            }
        } else {
            typed = body.substring(lastSpace + 1);
            List<String> words = tokenize(body.substring(0, lastSpace));
            Command command = words.isEmpty() ? null : get(words.getFirst());
            if (command == null || command.completer() == null) {
                return new Completion(line, List.of());
            }
            options.addAll(command.completer().options(words.subList(1, words.size())));
        }
        String lower = typed.toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<>();
        for (String option : options) {
            if (option.toLowerCase(Locale.ROOT).startsWith(lower)) {
                matches.add(option);
            }
        }
        if (matches.isEmpty()) {
            return new Completion(line, List.of());
        }
        String head = line.substring(0, line.length() - typed.length());
        if (matches.size() == 1) {
            return new Completion(head + matches.getFirst() + " ", List.of());
        }
        String common = matches.getFirst();
        for (String m : matches) {
            int n = 0;
            while (n < common.length() && n < m.length()
                    && Character.toLowerCase(common.charAt(n)) == Character.toLowerCase(m.charAt(n))) {
                n++;
            }
            common = common.substring(0, n);
        }
        String filled = common.length() > typed.length() ? head + common : line;
        return new Completion(filled, matches);
    }

    /** Splits on whitespace. */
    public static List<String> tokenize(String text) {
        List<String> out = new ArrayList<>();
        for (String word : text.strip().split("\\s+")) {
            if (!word.isEmpty()) {
                out.add(word);
            }
        }
        return out;
    }
}
