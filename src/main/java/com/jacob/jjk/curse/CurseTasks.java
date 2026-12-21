package com.jacob.jjk.curse;

import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.List;

/** A tiny server-side scheduler for curse abilities that play out over several ticks (eruptions, root lines, swarms). */
public final class CurseTasks {
    private record Task(ServerLevel level, long due, Runnable run) {}

    private static final List<Task> TASKS = new ArrayList<>();

    public static void later(ServerLevel level, int ticks, Runnable run) {
        TASKS.add(new Task(level, level.getGameTime() + Math.max(1, ticks), run));
    }

    /** Called once per server tick. */
    public static void tick() {
        if (TASKS.isEmpty()) return;
        List<Task> due = new ArrayList<>();
        TASKS.removeIf(t -> {
            if (t.level.getGameTime() >= t.due) {
                due.add(t);
                return true;
            }
            return false;
        });
        for (Task t : due) t.run.run();
    }

    public static void clear() {
        TASKS.clear();
    }

    private CurseTasks() {}
}
