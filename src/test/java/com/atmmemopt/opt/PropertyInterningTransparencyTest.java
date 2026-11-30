package com.atmmemopt.opt;

import com.atmmemopt.opt.climate.ClimateParameterOptHelper;
import com.atmmemopt.opt.jei.JeiTypedItemStackOptHelper;
import com.atmmemopt.opt.model.ModelVertexOptHelper;
import com.atmmemopt.opt.text.LiteralContentsOptHelper;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.biome.Climate;
import org.joml.Vector3f;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * P3 (CACHE TRANSPARENCY). Guards the intern-cache invariant behind PR #30/#31-style recipe
 * state: interning may share instances but must never change equals()/hashCode() or any other
 * observable value. Each helper is exercised with cache cold, warm and after clear().
 *
 * 26.1.2 port: cases backed by gated helpers are recorded in PROGRESS.md ("Port-start step 1")
 * and are not compiled here: ResourceLocationOptHelper (M12 FIX - the 1.21.1
 * {@code net.minecraft.resources.ResourceLocation} case is the {@code Identifier} rename
 * deferred with M12), NbtInternOptHelper (M40, removed StringTag.getAsString()),
 * DataComponentPatchOptHelper (M10, removed APIs + gated accessor mixin), VoxelShapeOptHelper
 * (M7 FIX) and StyleOptHelper (M22 FIX). The retained cases use only KEEP helpers that compile
 * unchanged on 26.1.2.
 */
class PropertyInterningTransparencyTest {

    @BeforeAll
    static void allowMinecraftComponentsWithoutFullBootstrap() throws Exception {
        Field flag = net.minecraft.server.Bootstrap.class.getDeclaredField("isBootstrapped");
        flag.setAccessible(true);
        flag.set(null, true);
    }

    @Test
    void p3ClimateParameterInterningColdWarmClearKeepsEqualsAndHashCode() {
        Random random = new Random(0x5EED_0000_0000_3303L);
        for (int iteration = 0; iteration < 220; iteration++) {
            ClimateParameterOptHelper.clearCache();
            long min = random.nextInt(2_000) - 1_000L;
            long max = min + random.nextInt(1_000);
            Climate.Parameter param = new Climate.Parameter(min, max);
            Climate.Parameter cold = ClimateParameterOptHelper.intern(param);
            assertEquals(param, cold);
            assertEquals(param.hashCode(), cold.hashCode());
            Climate.Parameter warm = ClimateParameterOptHelper.intern(new Climate.Parameter(min, max));
            assertSame(cold, warm);
            assertEquals(param.hashCode(), warm.hashCode());

            Climate.Parameter[] array = {
                    new Climate.Parameter(min, max), new Climate.Parameter(max, max + 1)
            };
            Climate.Parameter[] coldArray = ClimateParameterOptHelper.internArray(array);
            Climate.Parameter[] warmArray = ClimateParameterOptHelper.internArray(array.clone());
            assertSame(coldArray, warmArray, "warm array interning must return the canonical array instance");
            assertEquals(Arrays.hashCode(coldArray), Arrays.hashCode(warmArray));
            assertEquals(Arrays.hashCode(array), Arrays.hashCode(coldArray));

            ClimateParameterOptHelper.clearCache();
            Climate.Parameter afterClear = ClimateParameterOptHelper.intern(new Climate.Parameter(min, max));
            assertNotSame(cold, afterClear);
            assertEquals(param, afterClear);
            assertEquals(param.hashCode(), afterClear.hashCode());
        }
        ClimateParameterOptHelper.clearCache();
    }

    @Test
    void p3SmallValueInterningColdWarmClearKeepsEqualsAndHashCode() {
        Random random = new Random(0x5EED_0000_0000_3333L);
        for (int iteration = 0; iteration < 200; iteration++) {
            // Vector3f: exact float bits are the interning key.
            float x = random.nextInt(9) - 4f;
            float y = random.nextInt(9) - 4f;
            float z = random.nextInt(9) - 4f;
            ModelVertexOptHelper.clearCache();
            Vector3f coldVec = ModelVertexOptHelper.internVector3f(x, y, z);
            Vector3f warmVec = ModelVertexOptHelper.internVector3f(x, y, z);
            assertEquals(new Vector3f(x, y, z), coldVec);
            assertEquals(coldVec.hashCode(), warmVec.hashCode());
            assertSame(coldVec, warmVec);
            ModelVertexOptHelper.clearCache();
            Vector3f afterClearVec = ModelVertexOptHelper.internVector3f(x, y, z);
            assertNotSame(coldVec, afterClearVec);
            assertEquals(coldVec, afterClearVec);
            assertEquals(coldVec.hashCode(), afterClearVec.hashCode());

            // PlainTextContents.LiteralContents: bounded weak interning by string.
            String text = "p3_literal_" + (iteration % 41);
            LiteralContentsOptHelper.clearCache();
            PlainTextContents coldText = LiteralContentsOptHelper.intern(new PlainTextContents.LiteralContents(text));
            PlainTextContents warmText = LiteralContentsOptHelper.intern(new PlainTextContents.LiteralContents(text));
            assertSame(coldText, warmText);
            assertEquals(new PlainTextContents.LiteralContents(text), warmText);
            assertEquals(coldText.hashCode(), warmText.hashCode());
            LiteralContentsOptHelper.clearCache();
            PlainTextContents afterClearText =
                    LiteralContentsOptHelper.intern(new PlainTextContents.LiteralContents(text));
            assertNotSame(coldText, afterClearText);
            assertEquals(coldText, afterClearText);
            assertEquals(coldText.hashCode(), afterClearText.hashCode());
        }
        ModelVertexOptHelper.clearCache();
        LiteralContentsOptHelper.clearCache();
    }

    @Test
    void p3JeiPlainInterningDoesNotChangeObservableValues() {
        for (int iteration = 0; iteration < 200; iteration++) {
            Holder<Item> holder = Holder.direct(null);
            String value = new String("p3-jei-typed-" + (iteration % 23));
            JeiTypedItemStackOptHelper.clearCache();
            String cold = JeiTypedItemStackOptHelper.internPlain(holder, value);
            String warm = JeiTypedItemStackOptHelper.internPlain(holder, new String(value));
            assertSame(cold, warm);
            assertEquals(value, warm);
            assertEquals(value.hashCode(), warm.hashCode());
            JeiTypedItemStackOptHelper.clearCache();
            String afterClear = JeiTypedItemStackOptHelper.internPlain(holder, new String(value));
            assertNotSame(cold, afterClear);
            assertEquals(value, afterClear);
            assertEquals(value.hashCode(), afterClear.hashCode());
        }
        JeiTypedItemStackOptHelper.clearCache();
    }
}
