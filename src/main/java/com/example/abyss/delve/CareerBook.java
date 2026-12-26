package com.example.abyss.delve;

import com.example.abyss.item.Kind;
import com.example.abyss.world.gen.Layer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** Reads out what comes of the {@link Careers}: how many there are of whom over the days, how it ends for them, and a few lives in full. {@code ./gradlew careers}. */
public final class CareerBook {

    private CareerBook() {
    }

    public static void main(String[] args) {
        int seeds = 20;
        int days = 100;
        int lives = 4;
        for (String a : args) {
            int v = Integer.parseInt(a.substring(a.indexOf('=') + 1));
            switch (a.substring(0, a.indexOf('='))) {
                case "--seeds" -> seeds = v;
                case "--days" -> days = v;
                case "--lives" -> lives = v;
                default -> throw new IllegalArgumentException(a);
            }
        }
        long t0 = System.nanoTime();
        List<Careers> all = new ArrayList<>();
        for (int s = 0; s < seeds; s++) {
            all.add(Careers.of(42 + s));
        }
        System.out.printf(Locale.ROOT, "%d worlds, %d days before the player each: %.0f ms a world%n%n", seeds, Careers.BEFORE, (System.nanoTime() - t0) / 1e6 / seeds);
        System.out.println("a world on average   all  rank 0    1    2    3    4   home  hostile  hurt  in pairs");
        for (Careers c : all) {
            c.ends.clear();
            c.turns.clear();
            c.saved = 0;
        }
        t0 = System.nanoTime();
        int[] least = {99, 99, 99, 99};
        int edges = 0;
        Map<Layer, Integer> where = new TreeMap<>();
        for (int d = 0; d <= days; d++) {
            for (Careers c : all) {
                c.until((Careers.BEFORE + d) * 24);
                int[] n = {of(c, 0) + of(c, 1), of(c, 2), of(c, 3) + of(c, 4), of(c, 4)};
                for (int k = 0; k < n.length; k++) {
                    least[k] = Math.min(least[k], n[k]);
                }
                edges += c.lives.stream().anyMatch(l -> l.has.contains(Kind.THIN_EDGE)) ? 1 : 0;
                c.lives.stream().filter(l -> !l.home).forEach(l -> where.merge(l.at, 1, Integer::sum));
            }
            if (d % Math.max(1, days / 10) == 0) {
                row("day " + d, all);
            }
        }
        double ms = (System.nanoTime() - t0) / 1e6 / seeds / days;
        System.out.printf(Locale.ROOT, "fewest on any day in any world, of rank 0 and 1, 2, 3 and 4, 4: %s%n", java.util.Arrays.toString(least));
        System.out.printf(Locale.ROOT, "a day takes %.3f ms; somebody has a Thin Edge on %.0f %% of days%n", ms, 100.0 * edges / seeds / (days + 1));
        double every = (double) seeds * (days + 1);
        System.out.println("below, on average: " + where.entrySet().stream().map(e -> String.format(Locale.ROOT, "%s %.1f", Careers.name(e.getKey()), e.getValue() / every)).collect(Collectors.joining(", ")));
        System.out.println("how it ended, in 10 days: " + sums(all.stream().map(c -> c.ends).toList(), seeds * days / 10.0));
        System.out.println("who changed, in 10 days: " + sums(all.stream().map(c -> c.turns).toList(), seeds * days / 10.0));
        System.out.printf(Locale.ROOT, "came through because there were few of them, in 10 days: %.1f%n%n", all.stream().mapToInt(c -> c.saved).sum() * 10.0 / seeds / days);

        System.out.println("the player kills everybody of rank 2 and more, on day 0:");
        List<Careers> killed = new ArrayList<>();
        for (int s = 0; s < seeds; s++) {
            Careers c = Careers.of(42 + s);
            List.copyOf(c.lives).stream().filter(l -> l.rank() > 1).forEach(c::killed);
            killed.add(c);
        }
        for (int d : new int[]{0, 5, 10, 20, 40, 80, 120}) {
            int day = d;
            killed.forEach(c -> c.until((Careers.BEFORE + day) * 24));
            row("day " + d, killed);
        }
        System.out.println("and everybody there is, every day for 30 days:");
        for (int d = 1; d <= 30; d++) {
            for (Careers c : killed) {
                List.copyOf(c.lives).forEach(c::killed);
                c.until((Careers.BEFORE + 120 + d) * 24);
            }
        }
        row("day 30", killed);

        Careers c = all.getFirst();
        List<Life> told = new ArrayList<>(c.lives);
        told.addAll(c.gone.subList(Math.max(0, c.gone.size() - 40), c.gone.size()));
        told.sort(Comparator.comparingInt((Life l) -> -l.story.size()));
        for (int i = 0; i < Math.min(lives, told.size()); i++) {
            Life l = told.get(i * 3 % told.size());
            System.out.printf(Locale.ROOT, "%n%s, %s, rank %d, %s; has %s%s%n", l.name, l.temper.name().toLowerCase(Locale.ROOT), l.rank(), l.dead ? "dead" : l.retired ? "stopped" : l.home ? "in town" : Careers.where(l.at),
                    l.has.stream().map(Careers::says).collect(Collectors.joining(", ")), l.grown.isEmpty() ? "" : "; grown in: " + l.grown.entrySet().stream().map(e -> e.getKey().label + " " + Math.round(e.getValue() * 100) + " %").collect(Collectors.joining(", ")));
            for (Life.Told s : l.story) {
                System.out.printf(Locale.ROOT, "  day %3.0f  %s%n", (s.hour() - l.began) / 24, s.what());
            }
        }
    }

    private static int of(Careers c, int rank) {
        return (int) c.lives.stream().filter(l -> l.rank() == rank).count();
    }

    private static void row(String what, List<Careers> all) {
        double n = all.size();
        System.out.printf(Locale.ROOT, "%-18s %5.1f  %6.1f %4.1f %4.1f %4.1f %4.1f  %5.1f  %7.1f %5.1f  %8.1f%n", what, all.stream().mapToInt(c -> c.lives.size()).sum() / n,
                all.stream().mapToInt(c -> of(c, 0)).sum() / n, all.stream().mapToInt(c -> of(c, 1)).sum() / n, all.stream().mapToInt(c -> of(c, 2)).sum() / n,
                all.stream().mapToInt(c -> of(c, 3)).sum() / n, all.stream().mapToInt(c -> of(c, 4)).sum() / n, sum(all, l -> l.home) / n, sum(all, Life::hostile) / n,
                sum(all, l -> l.health < 0.4) / n, sum(all, l -> l.with != null) / n);
    }

    private static double sum(List<Careers> all, java.util.function.Predicate<Life> is) {
        return all.stream().flatMap(c -> c.lives.stream()).filter(is).count();
    }

    private static String sums(List<Map<String, Integer>> all, double by) {
        Map<String, Integer> to = new TreeMap<>();
        all.forEach(m -> m.forEach((k, v) -> to.merge(k, v, Integer::sum)));
        return to.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).map(e -> String.format(Locale.ROOT, "%s %.2f", e.getKey(), e.getValue() / by)).collect(Collectors.joining(", "));
    }
}
