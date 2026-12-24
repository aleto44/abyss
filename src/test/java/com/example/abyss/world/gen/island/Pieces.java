package com.example.abyss.world.gen.island;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** A number for each piece of a thing, with all that is in it: the same for two things that are alike. */
final class Pieces {

    private static final String OURS = "com.example.abyss.";

    /** What was looked at already: the pieces are shared, and some hold each other. */
    private final IdentityHashMap<Object, Long> known = new IdentityHashMap<>();

    private Pieces() {
    }

    static Map<String, Long> of(Object thing) {
        Map<String, Long> out = new TreeMap<>();
        for (Class<?> c = thing.getClass(); c.getName().startsWith(OURS); c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (counts(f)) {
                    out.put(c.getSimpleName() + "." + f.getName(), new Pieces().number(value(f, thing)));
                }
            }
        }
        return out;
    }

    /** What is only there while something is made isn't a piece of it. */
    private static boolean counts(Field f) {
        return (f.getModifiers() & (Modifier.STATIC | Modifier.TRANSIENT)) == 0;
    }

    private static Object value(Field f, Object of) {
        try {
            f.setAccessible(true);
            return f.get(of);
        } catch (IllegalAccessException e) {
            throw new AssertionError(e);
        }
    }

    private static long mix(long h, long v) {
        h = (h ^ v) * 0x9E3779B97F4A7C15L;
        return h ^ h >>> 29;
    }

    private long number(Object o) {
        switch (o) {
            case null -> {
                return 1;
            }
            case Enum<?> e -> {
                return e.name().hashCode(); // its own hash is another in every run
            }
            case String s -> {
                return s.hashCode();
            }
            case Number n -> {
                return mix(2, n.hashCode());
            }
            case Boolean b -> {
                return b ? 3 : 4;
            }
            case Character c -> {
                return mix(5, c);
            }
            default -> {
            }
        }
        Long before = known.get(o);
        if (before != null) {
            return before;
        }
        known.put(o, 6L);
        long h = 7;
        if (o.getClass().isArray()) {
            for (int i = 0, n = Array.getLength(o); i < n; i++) {
                h = mix(h, number(Array.get(o, i)));
            }
        } else if (o instanceof Map<?, ?> m) {
            for (Map.Entry<?, ?> e : m.entrySet()) {
                h += mix(number(e.getKey()), number(e.getValue())); // in any order
            }
        } else if (o instanceof Set<?> s) {
            for (Object e : s) {
                h += mix(8, number(e));
            }
        } else if (o instanceof Collection<?> c) {
            for (Object e : c) {
                h = mix(h, number(e));
            }
        } else if (o.getClass().getName().startsWith(OURS)) {
            for (Class<?> c = o.getClass(); c.getName().startsWith(OURS); c = c.getSuperclass()) {
                for (Field f : c.getDeclaredFields()) {
                    if (counts(f)) {
                        h = mix(h, mix(f.getName().hashCode(), number(value(f, o))));
                    }
                }
            }
        } else {
            throw new AssertionError("doesn't know how to compare a " + o.getClass().getName());
        }
        known.put(o, h);
        return h;
    }

    /** For a test's message: the pieces that differ, and none if all are alike. */
    static List<String> different(Object a, Object b) {
        Map<String, Long> one = of(a);
        Map<String, Long> other = of(b);
        return one.keySet().stream().filter(k -> !one.get(k).equals(other.get(k))).toList();
    }
}
