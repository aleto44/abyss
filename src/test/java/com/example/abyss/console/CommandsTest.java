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

    @Test
    void tabCompletesCommandNames() {
        Commands c = commands();
        assertEquals("/teach ", c.complete("/tea").line());
        Commands.Completion both = c.complete("/t");
        assertEquals("/t", both.line());
        assertEquals(List.of("tp", "teach"), both.options());
    }

    @Test
    void tabCompletesArgumentsAsFarAsTheyAgree() {
        Commands c = commands();
        assertEquals("/tp oceania ", c.complete("/tp oc").line());
        assertEquals("/tp forest_depths ", c.complete("/tp f").line());
        assertEquals("/tp edge ", c.complete("/tp E").line());
        assertEquals("/teach x", c.complete("/teach x").line()); // no options known
        assertEquals("/tp zz", c.complete("/tp zz").line());
    }
}
