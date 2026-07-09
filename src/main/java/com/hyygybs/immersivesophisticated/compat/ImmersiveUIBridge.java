package com.hyygybs.immersivesophisticated.compat;

import com.mojang.blaze3d.systems.RenderSystem;
import com.hyygybs.immersivesophisticated.ImmersiveSophisticated;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector2i;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;

public final class ImmersiveUIBridge {
    private static final String IUI_ROOT = "it.hurts.octostudios.immersiveui";
    private static boolean warnedMissingVariableStorage = false;
    private static boolean warnedMissingConfig = false;
    private static boolean warnedParticleRender = false;
    private static boolean warnedFlameBurst = false;

    private ImmersiveUIBridge() {
    }

    public static boolean consumeShakeTrigger() {
        try {
            Class<?> storageClass = Class.forName(IUI_ROOT + ".client.VariableStorage");
            Field shakeField = storageClass.getDeclaredField("shakeScreen");
            shakeField.setAccessible(true);
            boolean triggered = shakeField.getBoolean(null);

            if (triggered) {
                shakeField.setBoolean(null, false);
            }

            return triggered;
        } catch (ReflectiveOperationException ignored) {
            if (!warnedMissingVariableStorage) {
                warnedMissingVariableStorage = true;
                ImmersiveSophisticated.LOGGER.warn("Immersive UI bridge failed to access VariableStorage; support add-on is inactive. Make sure official Immersive UI 1.20.1 is installed on the client.");
            }
            return false;
        }
    }

    public static boolean isEnableScreenShake() {
        return getBooleanConfig("isEnableScreenShake", true);
    }

    public static int getShakeTimer() {
        return getIntConfig("getShakeTimer", 8);
    }

    public static float getShakeAmplitude() {
        return getFloatConfig("getShakeAmplitude", 1.25f);
    }

    public static boolean isEnableMatchingItemHovering() {
        return getBooleanConfig("isEnableMatchingItemHovering", true);
    }

    public static boolean isEnableVanillaSlotHighlighting() {
        return getBooleanConfig("isEnableVanillaSlotHighlighting", true);
    }

    public static float getHoveredItemScale() {
        return getFloatConfig("getHoveredItemScale", 1.4f);
    }

    public static float getMatchingItemHoverAmplitude() {
        return getFloatConfig("getMatchingItemHoverAmplitude", 0.8f);
    }

    public static float getFloatingItemRotationAmplitude() {
        return getFloatConfig("getFloatingItemRotationAmplitude", 1.0f);
    }

    public static float getFloatingItemEasingSpeed() {
        return getFloatConfig("getFloatingItemEasingSpeed", 0.75f);
    }

    public static boolean isEnableFloatingItemRotation() {
        return getBooleanConfig("isEnableFloatingItemRotation", true);
    }

    public static boolean isEnableRarityParticles() {
        return getBooleanConfig("isEnableRarityParticles", true);
    }

    public static void floatingRenderSize(GuiGraphics guiGraphics, Slot slot, Slot hoveredSlot, Map<Slot, Float> expandingProgress) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || slot == null) {
            return;
        }

        ItemStack carried = player.containerMenu.getCarried();
        boolean sameItem = !carried.isEmpty() && ItemStack.isSameItemSameTags(slot.getItem(), carried);

        if (sameItem && isEnableMatchingItemHovering()) {
            guiGraphics.pose().translate(
                    Mth.sin(player.tickCount * 0.215f + Objects.hash(slot.x, slot.y)) * getMatchingItemHoverAmplitude(),
                    Mth.cos(player.tickCount * 0.13f + Objects.hash(slot.x, slot.y)) * getMatchingItemHoverAmplitude(),
                    0
            );
        }

        boolean hovering = hoveredSlot == slot && (carried.isEmpty() || ItemStack.isSameItemSameTags(slot.getItem(), carried));
        float deltaTime = Minecraft.getInstance().getDeltaFrameTime() / 4f;
        float progressTicks = Mth.clamp(expandingProgress.getOrDefault(slot, 0f) + deltaTime * (hovering ? 1 : -1), 0, 1f);
        expandingProgress.put(slot, progressTicks);

        float progress = lerp(1F, getHoveredItemScale(), animate(hovering, progressTicks));

        if (hoveredSlot == slot && !isEnableVanillaSlotHighlighting()) {
            guiGraphics.fillGradient(RenderType.guiOverlay(), slot.x, slot.y, slot.x + 16, slot.y + 16, -2130706433, -2130706433, 0);
        }

        guiGraphics.pose().translate(slot.x + 8, slot.y + 8, 0);
        guiGraphics.pose().scale(progress, progress, 1f);
        guiGraphics.pose().translate(-slot.x - 8, -slot.y - 8, 0);
    }

    public static void renderParticles() {
        try {
            Class<?> particleStorageClass = Class.forName(IUI_ROOT + ".system.particles.ParticleStorage");
            Method getParticlesData = particleStorageClass.getDeclaredMethod("getParticlesData");
            @SuppressWarnings("unchecked")
            List<Object> particles = (List<Object>) getParticlesData.invoke(null);

            RenderSystem.disableDepthTest();

            for (Object particle : particles) {
                Method getPoseStackSnapshot = particle.getClass().getMethod("getPoseStackSnapshot");
                Object poseStackSnapshot = getPoseStackSnapshot.invoke(particle);
                Method render = null;
                for (Method method : particle.getClass().getMethods()) {
                    if (method.getName().equals("render") && method.getParameterCount() == 2) {
                        render = method;
                        break;
                    }
                }
                if (render == null) {
                    continue;
                }
                float frameTime = Minecraft.getInstance().isPaused() ? 0 : Minecraft.getInstance().getFrameTime();
                render.invoke(particle, poseStackSnapshot, frameTime);
            }

            RenderSystem.enableDepthTest();
        } catch (ReflectiveOperationException ignored) {
            if (!warnedParticleRender) {
                warnedParticleRender = true;
                ImmersiveSophisticated.LOGGER.warn("Immersive UI bridge failed to render IUI particles on Sophisticated screens.");
            }
        }
    }

    public static void spawnFlameBurst(GuiGraphics guiGraphics, int x, int y, Random random) {
        try {
            Class<?> particleStorageClass = Class.forName(IUI_ROOT + ".system.particles.ParticleStorage");
            Class<?> particleEmitterClass = Class.forName(IUI_ROOT + ".system.particles.data.ParticleEmitter");
            Class<?> flameParticleClass = Class.forName(IUI_ROOT + ".system.particles.data.FlameParticleData");

            Field emittersField = particleStorageClass.getDeclaredField("EMITTERS");
            emittersField.setAccessible(true);
            @SuppressWarnings("unchecked")
            Map<Object, List<Object>> emitters = (Map<Object, List<Object>>) emittersField.get(null);

            Constructor<?> emitterConstructor = particleEmitterClass.getConstructor(org.joml.Matrix4f.class, Vector2i.class);
            Object emitter = emitterConstructor.newInstance(guiGraphics.pose().last().pose(), new Vector2i(0, 0));

            if (!emitters.containsKey(emitter)) {
                emitters.put(emitter, new ArrayList<>());
            }

            Constructor<?> particleConstructor = flameParticleClass.getConstructor(float.class, float.class, int.class, particleEmitterClass);

            for (int i = 0; i < 8; i++) {
                Object particle = particleConstructor.newInstance(
                        (float) (x + random.nextInt(-6, 6)),
                        (float) (y + 10 + random.nextInt(-6, 6)),
                        random.nextInt(30, 50),
                        emitter
                );
                emitters.get(emitter).add(particle);
            }
        } catch (ReflectiveOperationException ignored) {
            if (!warnedFlameBurst) {
                warnedFlameBurst = true;
                ImmersiveSophisticated.LOGGER.warn("Immersive UI bridge failed to spawn flame particles for Sophisticated cooking upgrades.");
            }
        }
    }

    public static void spawnRarityParticle(GuiGraphics guiGraphics, int color, float deltaX, float deltaY, Random random) {
        try {
            Class<?> particleStorageClass = Class.forName(IUI_ROOT + ".system.particles.ParticleStorage");
            Class<?> particleEmitterClass = Class.forName(IUI_ROOT + ".system.particles.data.ParticleEmitter");
            Class<?> genericParticleClass = Class.forName(IUI_ROOT + ".system.particles.data.GenericParticleData");

            Field emittersField = particleStorageClass.getDeclaredField("EMITTERS");
            emittersField.setAccessible(true);
            @SuppressWarnings("unchecked")
            Map<Object, List<Object>> emitters = (Map<Object, List<Object>>) emittersField.get(null);

            Constructor<?> emitterConstructor = particleEmitterClass.getConstructor(org.joml.Matrix4f.class, Vector2i.class);
            Object emitter = emitterConstructor.newInstance(guiGraphics.pose().last().pose(), new Vector2i(-8, -8));

            if ((Mth.abs(deltaX) <= 0f && Mth.abs(deltaY) <= 0f) || emitters.containsKey(emitter)) {
                return;
            }

            emitters.put(emitter, new ArrayList<>());

            Constructor<?> particleConstructor = genericParticleClass.getConstructor(
                    int.class,
                    int.class,
                    float.class,
                    float.class,
                    float.class,
                    float.class,
                    int.class,
                    particleEmitterClass
            );
            Object particle = particleConstructor.newInstance(
                    0xff000000 | color,
                    0x0,
                    Mth.abs(deltaY) + Mth.abs(deltaX),
                    random.nextFloat(-1f, 1f),
                    random.nextFloat(-1f, 1f),
                    random.nextFloat(0.8f, 1.25f),
                    random.nextInt(12, 30),
                    emitter
            );
            Field directionField = particle.getClass().getField("direction");
            org.joml.Vector2f direction = new org.joml.Vector2f(-deltaX, -deltaY);
            if (direction.lengthSquared() <= 0.0001f) {
                direction.set(0f, -1f);
            } else {
                direction.normalize();
            }
            directionField.set(particle, direction);
            emitters.get(emitter).add(particle);
        } catch (ReflectiveOperationException ignored) {
            if (!warnedParticleRender) {
                warnedParticleRender = true;
                ImmersiveSophisticated.LOGGER.warn("Immersive UI bridge failed to spawn rarity particles for dragged items.");
            }
        }
    }

    private static Object getConfig() throws ReflectiveOperationException {
        Class<?> immersiveUiClass = Class.forName(IUI_ROOT + ".ImmersiveUI");
        Field configField = immersiveUiClass.getDeclaredField("CONFIG");
        configField.setAccessible(true);
        return configField.get(null);
    }

    private static boolean getBooleanConfig(String methodName, boolean fallback) {
        try {
            Method method = getConfig().getClass().getMethod(methodName);
            return (boolean) method.invoke(getConfig());
        } catch (ReflectiveOperationException ignored) {
            warnMissingConfig();
            return fallback;
        }
    }

    private static int getIntConfig(String methodName, int fallback) {
        try {
            Method method = getConfig().getClass().getMethod(methodName);
            return (int) method.invoke(getConfig());
        } catch (ReflectiveOperationException ignored) {
            warnMissingConfig();
            return fallback;
        }
    }

    private static float getFloatConfig(String methodName, float fallback) {
        try {
            Method method = getConfig().getClass().getMethod(methodName);
            Object value = method.invoke(getConfig());
            return value instanceof Number number ? number.floatValue() : fallback;
        } catch (ReflectiveOperationException ignored) {
            warnMissingConfig();
            return fallback;
        }
    }

    private static void warnMissingConfig() {
        if (!warnedMissingConfig) {
            warnedMissingConfig = true;
            ImmersiveSophisticated.LOGGER.warn("Immersive UI bridge failed to access IUI config; falling back to built-in defaults. Check that official Immersive UI 1.20.1 is present and not replaced by a different fork.");
        }
    }

    private static float lerp(float start, float end, float delta) {
        return start + delta * (end - start);
    }

    private static float animate(boolean hovering, float progress) {
        if (hovering) {
            return easeOut(progress);
        }

        return easeIn(progress);
    }

    private static float easeIn(float value) {
        return value * value * value;
    }

    private static float easeOut(float value) {
        float inv = 1 - value;
        return 1 - inv * inv * inv;
    }
}
