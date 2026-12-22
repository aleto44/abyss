package com.example.abyss.console;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The console's commands: a name, its usage and help, what it does, and optionally what its
 * arguments can be (for suggestions). Knows nothing of the game or of drawing; {@code core/GameCommands}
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

    /** Something the word being typed could become, and what it means (may be empty). */
    public record Suggestion(String text, String detail) {
    }

    /**
     * What could come next on a line: {@code head} is the line before the word being typed,
     * {@code typed} that word so far, {@code hint} the usage of the command being given its
     * arguments, or what's wrong with its name (may be empty).
     */
    public record Suggestions(String head, String typed, List<Suggestion> options, String hint) {
        static final Suggestions NONE = new Suggestions("", "", List.of(), "");

        /** The line with an option filled in and a space after it, ready for the next word. */
        public String accept(int option) {
            return head + options.get(option).text() + " ";
        }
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
     * What the word being typed could be: a command name, or an argument when the command knows
     * its options. Words that start with what's typed come first, then those that contain it.
     * A line without its "/" gets suggestions when it starts like a command, and accepting one
     * adds the "/".
     */
    public Suggestions suggest(String line) {
        boolean slash = line.startsWith("/");
        String body = slash ? line.substring(1) : line;
        if (!slash && body.isBlank()) {
            return Suggestions.NONE;
        }
        int lastSpace = body.lastIndexOf(' ');
        String typed = body.substring(lastSpace + 1);
        String lower = typed.toLowerCase(Locale.ROOT);
        List<Suggestion> starting = new ArrayList<>();
        List<Suggestion> containing = new ArrayList<>();
        if (lastSpace < 0) {
            for (Command c : commands) {
                Suggestion suggestion = new Suggestion(c.name(), c.help());
                if (c.name().startsWith(lower)) {
                    starting.add(suggestion);
                } else if (slash && (c.name().contains(lower) || c.aliases().stream().anyMatch(a -> a.startsWith(lower)))) {
                    containing.add(suggestion);
                }
            }
            starting.addAll(containing);
            String hint = slash && starting.isEmpty() ? "No command /" + typed + ". /help lists them." : "";
            return new Suggestions("/", typed, starting, hint);
        }
        List<String> words = tokenize(body.substring(0, lastSpace));
        Command command = words.isEmpty() ? null : get(words.getFirst());
        if (command == null) {
            return slash && !words.isEmpty()
                    ? new Suggestions("", typed, List.of(), "No command /" + words.getFirst() + ". /help lists them.")
                    : Suggestions.NONE;
        }
        if (command.completer() != null) {
            for (String option : command.completer().options(words.subList(1, words.size()))) {
                String o = option.toLowerCase(Locale.ROOT);
                if (o.startsWith(lower)) {
                    starting.add(new Suggestion(option, ""));
                } else if (o.contains(lower)) {
                    containing.add(new Suggestion(option, ""));
                }
            }
            starting.addAll(containing);
        }
        return new Suggestions("/" + body.substring(0, lastSpace + 1), typed, starting, command.usage());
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
