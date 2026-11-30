package com.atmmemopt.opt;

import com.atmmemopt.opt.jei.JeiUidMemoizationHelper;
import mezz.jei.api.ingredients.subtypes.UidContext;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * P3 (CACHE TRANSPARENCY). Guards the interning/memoization transparency invariant: a cache
 * may change identity/performance, never an observable result. Cold, warm and post-clear
 * lookups of the same logical input must agree.
 *
 * 26.1.2 port: the two recipe-memoization cases stay OUT with RecipeMemoizationHelper (M35
 * DROP — the 26.1.2 recipe pipeline has no raw-JSON decode phase). Only the JEI UID bypass
 * case, backed by the KEEP helper JeiUidMemoizationHelper, is compiled here. JEI's UidContext
 * is available in the 26.1.2 pinned jar; no BLOCKED third-party import remains.
 */
class PropertyMemoizationTransparencyTest {

    @BeforeAll
    static void allowMinecraftClassesWithoutFullBootstrap() throws Exception {
        Field flag = net.minecraft.server.Bootstrap.class.getDeclaredField("isBootstrapped");
        flag.setAccessible(true);
        flag.set(null, true);
    }

    @Test
    void p3JeiUidBypassResultsAreIndependentOfRegistrationAndClear() {
        for (int iteration = 0; iteration < 220; iteration++) {
            JeiUidMemoizationHelper.resetDiag();
            Object uid = new String("p3-uid-" + iteration);
            JeiUidMemoizationHelper.beginRegistration();
            long epoch = JeiUidMemoizationHelper.getEpoch();
            try {
                // Null stack and null context both bypass the cache by contract; the supplied
                // computation (the exact original JEI call) must be returned unchanged.
                Object cold = JeiUidMemoizationHelper.memoize(null, UidContext.Ingredient,
                        JeiUidMemoizationHelper.PATH_STACK, () -> uid);
                Object warm = JeiUidMemoizationHelper.memoize(null, UidContext.Ingredient,
                        JeiUidMemoizationHelper.PATH_STACK, () -> uid);
                Object nullContext = JeiUidMemoizationHelper.memoize(null, null,
                        JeiUidMemoizationHelper.PATH_TYPED, () -> uid);
                assertSame(uid, cold, "bypass must return the supplied UID");
                assertSame(uid, warm, "a second bypass call must be identical");
                assertSame(uid, nullContext, "null context must return the supplied UID");
                assertEquals(0, JeiUidMemoizationHelper.getCacheSize(), "bypass must not populate cache");
                JeiUidMemoizationHelper.clearCache();
                assertSame(uid, JeiUidMemoizationHelper.memoize(null, UidContext.Ingredient,
                        JeiUidMemoizationHelper.PATH_STACK, () -> uid), "post-clear bypass must be identical");
            } finally {
                JeiUidMemoizationHelper.endRegistration();
            }
            assertEquals(0, JeiUidMemoizationHelper.getCacheSize(), "endRegistration must drop all UIDs");
            assertEquals(epoch, JeiUidMemoizationHelper.getEpoch(), "closing a window must not change its epoch");
        }
        JeiUidMemoizationHelper.resetDiag();
    }
}
