package com.atmmemopt.opt;

import com.atmmemopt.opt.climate.ClimateParameterOptHelper;
import com.atmmemopt.opt.jei.JeiParallelCategoryPolicy;
import com.atmmemopt.opt.startup.RecipeMemoizationPolicy;
import com.atmmemopt.opt.startup.RecipeParallelDecodePolicy;
import com.atmmemopt.opt.startup.StartupSampleAggregator;
import net.minecraft.world.level.biome.Climate;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * P2 (INPUT IMMUTABILITY). Guards audit findings M-01/M-02 (Wave 6/7a): Climate.Parameter
 * interning overwrote the caller's array, and other helpers mutated caller-owned arrays or
 * collections. Every reachable helper that accepts an array/collection is called on a deep
 * snapshot of its input, and the snapshot must still be identical afterwards.
 *
 * 26.1.2 port: the cases backed by helpers that are gated off in this step are recorded in
 * PROGRESS.md ("Port-start step 1") and are not compiled here: BakedQuadOptHelper (M15 DROP),
 * VoxelShapeOptHelper (M7 FIX), JeiFilterOptHelper (M8a, missing JEI sorting API),
 * RecipeParallelDecodeHelper/RecipeMemoizationHelper (M32/M35 DROP), ReloadProfiler (M8c),
 * ParallelJsonReloadHelper (M37), SpellContainerOptHelper (M3 BLOCKED - its
 * io.redspace.ironsspellbooks SpellSlot import was removed with that case). The
 * string-sequence case retains only its version-agnostic policy calls.
 */
class PropertyInputImmutabilityTest {

    /** Snapshot helper for a generic list of immutable/identity elements. */
    private static <T> List<T> snapshot(List<T> input) {
        return new ArrayList<>(input);
    }

    private static <T> Set<T> snapshot(Set<T> input) {
        return new HashSet<>(input);
    }

    private static int[] snapshot(int[] input) {
        return input.clone();
    }

    private static Climate.Parameter[] snapshot(Climate.Parameter[] input) {
        return input.clone();
    }

    private static Map<Thread, StackTraceElement[]> snapshotStacks(Map<Thread, StackTraceElement[]> input) {
        Map<Thread, StackTraceElement[]> copy = new LinkedHashMap<>();
        input.forEach((thread, frames) -> copy.put(thread, frames == null ? null : frames.clone()));
        return copy;
    }

    @Test
    void p2ClimateInternArrayDoesNotMutateCallerArray() {
        Random random = new Random(0x5EED_0000_0000_0001L);
        for (int iteration = 0; iteration < 220; iteration++) {
            int size = iteration % 9 == 0 ? 0 : 1 + random.nextInt(16); // M-01: include empty arrays
            Climate.Parameter[] input = new Climate.Parameter[size];
            for (int i = 0; i < size; i++) {
                long min = random.nextInt(2_001) - 1_000L;
                input[i] = new Climate.Parameter(min, min + random.nextInt(1_001));
            }
            Climate.Parameter[] before = snapshot(input);
            ClimateParameterOptHelper.internArray(input);
            assertArrayEquals(before, input, "case=" + iteration + ": caller array must be untouched");
        }
    }

    @Test
    void p2PurePolicyHelpersDoNotMutateCallerArraysOrSets() {
        Random random = new Random(0x5EED_0000_0000_0004L);
        for (int iteration = 0; iteration < 200; iteration++) {
            int[] counts = new int[random.nextInt(32)];
            for (int i = 0; i < counts.length; i++) {
                counts[i] = random.nextInt(1_000);
            }
            int[] countsBefore = snapshot(counts);
            JeiParallelCategoryPolicy.fingerprint(counts);
            assertArrayEquals(countsBefore, counts, "JEI fingerprint must not mutate counts");

            Set<String> allowed = new HashSet<>();
            Set<String> learned = new HashSet<>();
            Set<String> configured = new HashSet<>();
            for (int i = 0; i < 8; i++) {
                String ns = "ns_" + random.nextInt(10);
                allowed.add(ns);
                if (random.nextBoolean()) {
                    learned.add("type_" + random.nextInt(10));
                }
                configured.add("type_" + random.nextInt(10));
            }
            Set<String> allowedBefore = snapshot(allowed);
            Set<String> learnedBefore = snapshot(learned);
            Set<String> configuredBefore = snapshot(configured);
            JeiParallelCategoryPolicy.isAllowed("ns_" + random.nextInt(10), allowed);
            RecipeParallelDecodePolicy.isBlocklisted("type_" + random.nextInt(10), configured, learned);
            assertEquals(allowedBefore, allowed, "isAllowed must not mutate its set");
            assertEquals(learnedBefore, learned, "isBlocklisted must not mutate learned set");
            assertEquals(configuredBefore, configured, "isBlocklisted must not mutate configured set");
        }
    }

    @Test
    void p2StringSequenceHelpersDoNotMutateCallerLists() {
        Random random = new Random(0x5EED_0000_0000_0005L);
        for (int iteration = 0; iteration < 200; iteration++) {
            List<String> values = new ArrayList<>();
            for (int i = 0; i < random.nextInt(24); i++) {
                values.add("ns:recipe_" + random.nextInt(20) + "{\"n\":" + random.nextInt(100) + "}");
            }
            List<String> before = snapshot(values);
            RecipeParallelDecodePolicy.fingerprint(values);
            RecipeParallelDecodePolicy.fingerprintHex(values);
            RecipeMemoizationPolicy.sha256Hex(values);
            assertEquals(before, values, "case=" + iteration + ": list must be untouched");
        }
    }

    @Test
    void p2SampleAggregatorDoesNotMutateCallerStackArrays() {
        Random random = new Random(0x5EED_0000_0000_0008L);
        for (int iteration = 0; iteration < 200; iteration++) {
            StartupSampleAggregator aggregator = new StartupSampleAggregator(0L, 1 + random.nextInt(8));
            Map<Thread, StackTraceElement[]> stacks = new LinkedHashMap<>();
            for (int i = 0; i < 1 + random.nextInt(6); i++) {
                Thread thread = new Thread("p2-sample-" + iteration + "-" + i);
                StackTraceElement[] frames = new StackTraceElement[random.nextInt(8)];
                for (int f = 0; f < frames.length; f++) {
                    frames[f] = new StackTraceElement("C" + f, "m", "F.java", f + 1);
                }
                stacks.put(thread, frames);
            }
            Map<Thread, StackTraceElement[]> before = snapshotStacks(stacks);
            aggregator.recordSample(stacks);
            assertEquals(before.keySet(), stacks.keySet());
            for (Map.Entry<Thread, StackTraceElement[]> entry : before.entrySet()) {
                assertArrayEquals(entry.getValue(), stacks.get(entry.getKey()),
                        "caller stack trace arrays must be untouched");
            }
        }
    }
}
