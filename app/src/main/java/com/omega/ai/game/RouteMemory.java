package com.omega.ai.game;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

/** Visual estimates in normalized screen space. One instance per training session. */
final class RouteMemory {
    private static final long SECOND = 1_000_000_000L;
    private final ArrayDeque<float[]> places = new ArrayDeque<>();
    private final Map<String,Long> latency = new HashMap<>();
    private long target = -1, seen = -1, lastSample = -1, lastCompleted = -1, pauseUntil;
    private boolean attemptedRoute;
    private long candidate = -1, candidateAt = -1;
    private float initialArea, area, center, previousCenter;
    private long previousSeen = -1, blockedTarget = -1, retryTargetAt;
    private boolean obscured;
    private int alignments;
    private int arrivedSamples, stalls, loops, completed, attempts, confirmed, unknown;
    private boolean revisiting, recoveringLoop;
    private int escapedLoops;
    private long unresolvedNs;

    boolean eligible(long id, long now) {
        return id != lastCompleted && (id != blockedTarget || now >= retryTargetAt);
    }

    // Favor a reliable, centered reference whose bounding box is large enough to track.
    static float rank(float confidence, float x, float size) {
        return confidence + .18f * (1f - 2f*Math.abs(x-.5f)) + Math.min(.1f,size);
    }

    void missing(long ts) {
        if (ts <= lastSample) return;
        lastSample=ts;
        obscured=true;
        arrivedSamples=0;
        previousSeen=-1;
        candidate=-1;
    }

    long target() { return target; }

    void observe(long id, float x, float size, long ts) {
        if (ts <= lastSample || size <= 0 || !Float.isFinite(size) || !Float.isFinite(x)) return;
        lastSample = ts;
        if (!eligible(id,ts) || ts < pauseUntil) return;
        if (target != id || obscured || ts-seen > 2*SECOND) {
            if (target >= 0 && target != id && ts - seen <= 2 * SECOND) { obscured=true; previousSeen=-1; arrivedSamples=0; return; }
            if (candidate != id || ts-candidateAt > SECOND) {
                candidate=id;
                candidateAt=ts;
                return;
            }
            if (target!=id || ts-seen>2*SECOND) {
                attemptedRoute=false;
                initialArea=size;
            }
            previousSeen=-1;
            obscured=false;
            candidate=-1;
            target = id;

            arrivedSamples = 0;
        }
        else {
            previousSeen=seen;
            previousCenter=center;
        }
        seen = ts;
        center = x;
        area = size;
        arrivedSamples = attemptedRoute && size >= Math.max(.08f, initialArea * 1.45f) && Math.abs(x-.5f)<.18f
                ? arrivedSamples + 1 : 0;
        if (arrivedSamples >= 2) {
            completed++;
            lastCompleted = target;
            target = -1;
            stalls = 0;
        }
    }

    boolean visible(long now) { return !obscured && target >= 0 && now >= seen && now-seen <= SECOND; }
    void deliveredMove(long id) { if(id >= 0 && id == target) attemptedRoute=true; }
    float center() { return center; }
    boolean aligned(long id, float startX, long delivered) {
        if (obscured || id<0 || target!=id || previousSeen<=delivered) return false;
        float initialError=Math.abs(startX-.5f);
        float worstError=Math.max(Math.abs(center-.5f),Math.abs(previousCenter-.5f));
        return initialError>.11f && worstError<=.11f && initialError-worstError>=.055f;
    }

    void recordAlignment() { alignments++; }
    float area() { return area; }
    long seen() { return seen; }
    int heading() { return center < .39f ? 1 : center > .61f ? 2 : 0; }
    boolean paused(long now) { return now < pauseUntil; }
    boolean recovering() { return stalls > 0; }

    // Horizontal shift of a textured scene is compatible with panning or strafing.
    static boolean lateralShift(float[] before, float[] after) {
        if (before.length != 64 || after.length != 64) return false;
        float same=0, left=0, right=0;
        for (int row=1; row<7; row++) {
            for (int col=1; col<7; col++) {
                int i=row*8+col;
                same+=Math.abs(after[i]-before[i]);
                left+=Math.abs(after[i]-before[i-1]);
                right+=Math.abs(after[i]-before[i+1]);
            }
        }
        return same>2.2f && Math.min(left,right)<same*.55f;
    }

    void remember(float[] frame) {
        if (frame == null || frame.length != 64) return;
        float[] previous = places.peekLast();
        if (previous != null && distance(previous,frame)<.06f) return;
        revisiting = false;
        for (float[] place : places) {
            if (distance(place,frame)<.045f) { revisiting = true; break; }
        }
        if (places.size()==12) places.removeFirst();
        places.addLast(frame.clone());
    }

    private static float distance(float[] a,float[] b) {
        float sum=0;
        for(int i=0;i<64;i++) sum+=Math.abs(a[i]-b[i]);
        return sum/64;
    }

    boolean progressed(long id, float before, long delivered) {
        return !obscured && id >= 0 && (target == id || target < 0 && lastCompleted == id) && seen > delivered
                && area > before * 1.12f && before > 0;
    }

    void result(String action, boolean success, boolean uncertain, long elapsed, long now) {
        attempts++;
        if (success) {
            confirmed++;
            if (elapsed > 0) latency.put(action,(3*latency.getOrDefault(action,elapsed)+elapsed)/4);
        } else if (uncertain) {
            unknown++;
            unresolvedNs += Math.max(0,elapsed);
        }
        if (action.equals("MOVE")) {
            if (success) {
                stalls=0;
                if (recoveringLoop) escapedLoops++;
                recoveringLoop=false;
            }
            else if (++stalls >= (revisiting ? 2 : 3)) {
                loops++;
                recoveringLoop=true;
                pauseUntil = now + 3*SECOND;
                blockedTarget = target;
                retryTargetAt = now + 12*SECOND;
                target = -1;
                stalls=0;
            }
        }
    }

    long window(String action) {
        long base = action.equals("HEAL") ? 5*SECOND : 2*SECOND;
        Long sample = latency.get(action);
        return sample == null ? base : Math.max(base/2, Math.min(5*SECOND,2*sample+SECOND/2));
    }

    void resetView() {
        places.clear(); blockedTarget=previousSeen=-1; obscured=false; candidate=candidateAt=-1; attemptedRoute=false; target=lastCompleted=seen=lastSample=-1;
        recoveringLoop=false; stalls=arrivedSamples=0; pauseUntil=0; revisiting=false;
    }
    String summary() {
        return "intentos="+attempts+" confirmados="+confirmed+" inciertos="+unknown+" metas="+completed
                +" alineaciones="+alignments+" bucles="+loops+" recuperados="+escapedLoops+" espera_incierta_ms="+unresolvedNs/1_000_000;
    }
}
