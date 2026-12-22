package com.example.abyss.console;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandsTest {

    private final List<String> infos = new ArrayList<>();
    private final List<String> errors = new ArrayList<>();
    private final Commands.Output out = new Commands.Output() {
        @Override
        public void info(String text) {
            infos.add(text);
        }

        @Override
        public void error(String text) {
            errors.add(text);
        }
    };

    private Commands commands() {
        Commands c = new Commands();
        c.add("tp", List.of("goto"), "/tp <where>", "Goes there.",
                (args, o) -> {
                    if (args.isEmpty()) {
                        throw new Commands.UsageException("Where to?");
                    }
                    o.info("tp " + String.join("|", args));
                },
                before -> List.of("edge", "forest_depths", "upside_down_forest", "oceania"));
        c.add("teach", "/teach", "Teaches.", (args, o) -> o.info("taught"));
        return c;
    }

    @Test
    void runsACommandByNameOrAliasWithItsWords() {
        Commands c = commands();
        c.execute("/tp  hanging   gardens ", out);
        c.execute("/GOTO edge", out);
        assertEquals(List.of("tp hanging|gardens", "tp edge"), infos);
        assertTrue(errors.isEmpty());
    }

    @Test
    void reportsUnknownCommandsAndBadArgumentsWithUsage() {
        Commands c = commands();
        c.execute("/fly", out);
        c.execute("/tp", out);
        assertEquals(2, errors.size());
        assertTrue(errors.get(0).contains("Unknown command /fly"));
        assertTrue(errors.get(1).contains("Where to?") && errors.get(1).contains("/tp <where>"));
    }

    private static List<String> texts(Commands.Suggestions s) {
        return s.options().stream().map(Commands.Suggestion::text).toList();
    }

    @Test
    void suggestsCommandNamesByStartThenByPartOrAlias() {
        Commands c = commands();
        assertEquals(List.of("tp", "teach"), texts(c.suggest("/")));
        assertEquals(List.of("teach"), texts(c.suggest("/tea")));
        assertEquals(List.of("tp"), texts(c.suggest("/go"))); // its alias
        assertEquals("/teach ", c.suggest("/tea").accept(0));
        assertTrue(c.suggest("/zz").hint().contains("No command /zz"));
    }

    @Test
    void suggestsForACommandTypedWithoutItsSlash() {
        Commands c = commands();
        assertEquals("/tp ", c.suggest("tp").accept(0));
        assertEquals("/tp oceania ", c.suggest("tp oc").accept(0));
        assertEquals(Commands.Suggestions.NONE, c.suggest("hello there"));
        assertEquals(Commands.Suggestions.NONE, c.suggest(""));
    }

    @Test
    void suggestsArgumentsAndShowsTheUsage() {
        Commands c = commands();
        assertEquals(4, c.suggest("/tp ").options().size());
        assertEquals("/tp <where>", c.suggest("/tp ").hint());
        assertEquals("/tp edge ", c.suggest("/tp E").accept(0));
        assertEquals(List.of("forest_depths", "upside_down_forest"), texts(c.suggest("/tp fores")));
        assertTrue(c.suggest("/teach x").options().isEmpty()); // no options known
        assertEquals("/teach", c.suggest("/teach x").hint());
        assertTrue(c.suggest("/tp zz").options().isEmpty());
    }
}
