package com.omega.ai.game;

import java.util.EnumSet;
import java.util.List;

public class HudPlannerSmoke {
    enum Icon { MOVE, JUMP, HEAL, SPRINT }
    public static void main(String[] args) {
        var planner = new HudPlanner<>(Icon.MOVE, Icon.JUMP, Icon.HEAL,
                List.of(Icon.MOVE, Icon.SPRINT, Icon.JUMP));
        var all = EnumSet.allOf(Icon.class);
        assert planner.choose(all, false, 0) == Icon.MOVE;
        planner.record(Icon.MOVE, true, 1);
        assert planner.choose(all, false, 2) == Icon.MOVE;
        assert planner.direction() == 0;
        planner.record(Icon.MOVE, false, 3);
        assert planner.direction() == 1;
        assert planner.choose(all, false, 4) == Icon.JUMP;
        assert planner.choose(all, true, 4) == Icon.HEAL;
        planner.record(Icon.HEAL, false, 5);
        assert planner.choose(all, true, 6) == Icon.JUMP;
        planner.record(Icon.JUMP, false, 7);
        assert planner.choose(all, true, 8) == Icon.SPRINT;
        assert planner.choose(EnumSet.of(Icon.MOVE), false, 9) == null;
        assert planner.choose(EnumSet.of(Icon.MOVE), false, 3_000_000_003L) == Icon.MOVE;
        assert planner.choose(all, true, 8_000_000_005L) == Icon.HEAL;
        planner.clear();
        assert planner.direction() == 0;
        assert planner.choose(EnumSet.of(Icon.HEAL), false, 0) == null;
        assert planner.choose(all, false, 0) == Icon.MOVE;
        planner.record(Icon.MOVE, true, 1);
        planner.record(Icon.MOVE, true, 2);
        assert planner.direction() == 1;
        assert planner.choose(all, false, 3) == Icon.SPRINT;
        System.out.println("PASS HudPlanner");
    }
}
