package com.omega.ai.game;

import java.util.EnumMap;
import java.util.List;
import java.util.Set;

/** A session-local planner. Only a completed attempt advances its state. */
final class HudPlanner<A extends Enum<A>> {
    private final A move, jump, heal;
    private final List<A> exploration;
    private final EnumMap<A, Long> retryAt;
    private int cursor, direction, movementStreak;
    private boolean recover;

    HudPlanner(A move, A jump, A heal, List<A> exploration) {
        this.move = move;
        this.jump = jump;
        this.heal = heal;
        this.exploration = exploration;
        retryAt = new EnumMap<>(move.getDeclaringClass());
    }

    A choose(Set<A> available, boolean needsHealing, long now) {
        if (needsHealing && ready(heal, available, now)) return heal;
        if (recover && ready(jump, available, now)) return jump;
        if (movementStreak == 1 && ready(move, available, now)) return move;
        for (int i = 0; i < exploration.size(); i++) {
            A action = exploration.get((cursor + i) % exploration.size());
            if (ready(action, available, now)) return action;
        }
        return null;
    }

    boolean ready(A action, Set<A> available, long now) {
        return available.contains(action) && now >= retryAt.getOrDefault(action, 0L);
    }

    void record(A action, boolean effectSeen, long now) {
        if (!effectSeen) retryAt.put(action, now + (action == heal ? 8L : 3L) * 1_000_000_000L);
        if (action == heal) return;
        int index = exploration.indexOf(action);
        if (index >= 0) cursor = (index + 1) % exploration.size();
        if (action == move) {
            recover = !effectSeen;
            movementStreak = effectSeen ? movementStreak + 1 : 0;
            if (!effectSeen || movementStreak >= 2) {
                direction = (direction + 1) % 4;
                movementStreak = 0;
            }
        } else {
            movementStreak = 0;
            recover = false;
        }
    }

    int direction() { return direction; }

    void clear() {
        retryAt.clear();
        cursor = direction = movementStreak = 0;
        recover = false;
    }
}
