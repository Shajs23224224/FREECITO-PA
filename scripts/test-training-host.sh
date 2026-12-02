#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p build/training-host
kotlinc core-native/src/main/java/com/omega/core/executive/TrainingObservation.kt tests/TrainingObservationSmoke.kt -jvm-target 17 -include-runtime -d build/training-host/test.jar
java -jar build/training-host/test.jar
kotlinc vision/src/main/java/com/omega/vision/AutoHud.kt vision/src/main/java/com/omega/vision/IconHud.kt tests/AutoHudSmoke.kt -jvm-target 17 -include-runtime -d build/training-host/hud.jar
java -jar build/training-host/hud.jar

kotlinc vision/src/main/java/com/omega/vision/IconHud.kt tests/IconHudSmoke.kt -jvm-target 17 -include-runtime -d build/training-host/icons.jar
java -jar build/training-host/icons.jar

javac --release 17 -d build/training-host app/src/main/java/com/omega/ai/game/HudPlanner.java tests/HudPlannerSmoke.java
java -ea -cp build/training-host com.omega.ai.game.HudPlannerSmoke
javac --release 17 -d build/training-host app/src/main/java/com/omega/ai/game/RouteMemory.java tests/RouteMemorySmoke.java
java -ea -cp build/training-host com.omega.ai.game.RouteMemorySmoke
kotlinc core-native/src/main/java/com/omega/core/executive/TrainingObservation.kt app/src/main/java/com/omega/ai/game/MatchPlan.kt tests/MatchPlanSmoke.kt -jvm-target 17 -include-runtime -d build/training-host/match.jar
java -jar build/training-host/match.jar
kotlinc vision/src/main/java/com/omega/vision/IconHud.kt app/src/main/java/com/omega/ai/game/ExperienceScores.kt tests/OnlineExperienceSmoke.kt -jvm-target 17 -include-runtime -d build/training-host/online.jar
java -jar build/training-host/online.jar
