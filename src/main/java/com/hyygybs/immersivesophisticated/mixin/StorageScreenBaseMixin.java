package com.hyygybs.immersivesophisticated.mixin;

import com.hyygybs.immersivesophisticated.compat.ImmersiveUIBridge;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.p3pp3rf1y.sophisticatedcore.client.gui.StorageScreenBase;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;
import net.p3pp3rf1y.sophisticatedcore.common.gui.UpgradeContainerBase;
import net.p3pp3rf1y.sophisticatedcore.upgrades.cooking.CookingLogicContainer;
import net.p3pp3rf1y.sophisticatedcore.upgrades.cooking.CookingUpgradeContainer;
import org.joml.Vector2f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

@Mixin(StorageScreenBase.class)
public abstract class StorageScreenBaseMixin {
    @Shadow
    protected abstract boolean isHovering(Slot slot, double mouseX, double mouseY);

    @Unique
    private final Map<Slot, Float> immersiveSophisticated$expandingProgress = new HashMap<>();
    @Unique
    private final Random immersiveSophisticated$random = new Random();
    @Unique
    private Slot immersiveSophisticated$hoveredSlot;
    @Unique
    private boolean immersiveSophisticated$shouldBurst;
    @Unique
    private float immersiveSophisticated$shakeTimer;
    @Unique
    private float immersiveSophisticated$deltaX;
    @Unique
    private float immersiveSophisticated$deltaY;
    @Unique
    private float immersiveSophisticated$previousFloatingRenderX = Float.NaN;
    @Unique
    private float immersiveSophisticated$previousFloatingRenderY = Float.NaN;
    @Unique
    private float immersiveSophisticated$previousFloatingGuiMouseX = Float.NaN;
    @Unique
    private float immersiveSophisticated$previousFloatingGuiMouseY = Float.NaN;
    @Unique
    private float immersiveSophisticated$dragEventDeltaX;
    @Unique
    private float immersiveSophisticated$dragEventDeltaY;
    @Unique
    private long immersiveSophisticated$lastDragEventMillis;
    @Unique
    private float immersiveSophisticated$currentAngle;
    @Unique
    private float immersiveSophisticated$targetAngle;
    @Unique
    private float immersiveSophisticated$currentAngleVelocity;
    @Unique
    private static final float immersiveSophisticated$inertiaDamping = 0.75f;

    @Unique
    private static float immersiveSophisticated$getGuiMouseX() {
        Minecraft minecraft = Minecraft.getInstance();
        return (float) (minecraft.mouseHandler.xpos() * minecraft.getWindow().getGuiScaledWidth() / minecraft.getWindow().getScreenWidth());
    }

    @Unique
    private static float immersiveSophisticated$getGuiMouseY() {
        Minecraft minecraft = Minecraft.getInstance();
        return (float) (minecraft.mouseHandler.ypos() * minecraft.getWindow().getGuiScaledHeight() / minecraft.getWindow().getScreenHeight());
    }

    @Unique
    private static int immersiveSophisticated$resolveRarityColor(ItemStack itemStack) {
        TextColor styleColor = itemStack.getDisplayName().getStyle().getColor();
        if (styleColor != null) {
            return styleColor.getValue();
        }

        Rarity rarity = itemStack.getRarity();
        TextColor rarityColor = TextColor.fromLegacyFormat(rarity.color);
        return rarityColor != null ? rarityColor.getValue() : 0xffffff;
    }

    @Inject(method = "renderBg", at = @At("HEAD"), require = 0, remap = false)
    private void immersiveSophisticated$shakeScreen(GuiGraphics guiGraphics, float partialTicks, int mouseX, int mouseY, CallbackInfo ci) {
        if (ImmersiveUIBridge.consumeShakeTrigger()) {
            immersiveSophisticated$shakeTimer = ImmersiveUIBridge.getShakeTimer() * 2f;
        }

        if (!ImmersiveUIBridge.isEnableScreenShake() || immersiveSophisticated$shakeTimer <= 0) {
            return;
        }

        immersiveSophisticated$shakeTimer = Mth.clamp(
                immersiveSophisticated$shakeTimer - Minecraft.getInstance().getDeltaFrameTime(),
                0,
                ImmersiveUIBridge.getShakeTimer()
        );

        Vector2f shakeDirection = new Vector2f(
                immersiveSophisticated$random.nextFloat(-1, 1),
                immersiveSophisticated$random.nextFloat(-1, 1)
        ).normalize(ImmersiveUIBridge.getShakeAmplitude());

        guiGraphics.pose().translate(
                shakeDirection.x * (immersiveSophisticated$shakeTimer / ImmersiveUIBridge.getShakeTimer()),
                shakeDirection.y * (immersiveSophisticated$shakeTimer / ImmersiveUIBridge.getShakeTimer()),
                0
        );
    }

    @Inject(method = "mouseDragged", at = @At("HEAD"), require = 0, remap = false)
    private void immersiveSophisticated$captureMouseDrag(double mouseX, double mouseY, int button, double dragX, double dragY, CallbackInfoReturnable<Boolean> cir) {
        immersiveSophisticated$dragEventDeltaX = (float) dragX;
        immersiveSophisticated$dragEventDeltaY = (float) dragY;
        immersiveSophisticated$lastDragEventMillis = System.currentTimeMillis();
    }

    @Inject(method = "mouseReleased", at = @At("HEAD"), require = 0, remap = false)
    private void immersiveSophisticated$clearMouseDrag(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        immersiveSophisticated$dragEventDeltaX = 0f;
        immersiveSophisticated$dragEventDeltaY = 0f;
    }

    @Inject(method = "renderSuper", at = @At("HEAD"), require = 0, remap = false)
    private void immersiveSophisticated$resetHoveredSlot(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        immersiveSophisticated$hoveredSlot = null;
    }

    @Inject(method = "renderSuper", at = @At("TAIL"), require = 0, remap = false)
    private void immersiveSophisticated$renderParticlesAfterSuper(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        ImmersiveUIBridge.renderParticles();
    }

    @Inject(
            method = "renderSuper",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/p3pp3rf1y/sophisticatedcore/client/gui/StorageScreenBase;renderSlot(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/world/inventory/Slot;)V",
                    shift = At.Shift.BEFORE,
                    remap = false
            ),
            locals = LocalCapture.CAPTURE_FAILSOFT,
            require = 0,
            remap = false
    )
    private void immersiveSophisticated$capturePlayerSlotHover(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci, int leftPos, int topPos, int slotIndex, Slot slot) {
        if (isHovering(slot, mouseX, mouseY)) {
            immersiveSophisticated$hoveredSlot = slot;
        }
    }

    @Inject(
            method = "renderUpgradeSlots",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/p3pp3rf1y/sophisticatedcore/client/gui/StorageScreenBase;renderSlot(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/world/inventory/Slot;)V",
                    shift = At.Shift.BEFORE,
                    remap = false
            ),
            locals = LocalCapture.CAPTURE_FAILSOFT,
            require = 0,
            remap = false
    )
    private void immersiveSophisticated$captureUpgradeSlotHover(GuiGraphics guiGraphics, int mouseX, int mouseY, CallbackInfo ci, int slotIndex, Slot slot) {
        if (isHovering(slot, mouseX, mouseY) && slot.isActive()) {
            immersiveSophisticated$hoveredSlot = slot;
        }
    }

    @Inject(
            method = "renderStorageInventorySlots(Lnet/minecraft/client/gui/GuiGraphics;IIZ)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/p3pp3rf1y/sophisticatedcore/client/gui/StorageScreenBase;renderSlot(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/world/inventory/Slot;)V",
                    shift = At.Shift.BEFORE,
                    remap = false
            ),
            locals = LocalCapture.CAPTURE_FAILSOFT,
            require = 0,
            remap = false
    )
    private void immersiveSophisticated$captureStorageSlotHover(GuiGraphics guiGraphics, int mouseX, int mouseY, boolean canShowHover, CallbackInfo ci, int slotIndex, Slot slot) {
        if (canShowHover && isHovering(slot, mouseX, mouseY) && slot.isActive()) {
            immersiveSophisticated$hoveredSlot = slot;
        }
    }

    @Inject(
            method = "renderSlot",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/p3pp3rf1y/sophisticatedcore/client/gui/StorageScreenBase;renderStack(Lnet/minecraft/client/gui/GuiGraphics;IILnet/minecraft/world/item/ItemStack;ZLjava/lang/String;)V",
                    shift = At.Shift.BEFORE,
                    remap = false
            ),
            require = 0,
            remap = false
    )
    private void immersiveSophisticated$renderSlotEffects(GuiGraphics guiGraphics, Slot slot, CallbackInfo ci) {
        ImmersiveUIBridge.floatingRenderSize(guiGraphics, slot, immersiveSophisticated$hoveredSlot, immersiveSophisticated$expandingProgress);

        StorageScreenBase<?> screen = (StorageScreenBase<?>) (Object) this;
        Optional<UpgradeContainerBase<?, ?>> upgrade = ((StorageContainerMenuBase<?>) screen.getMenu()).getSlotUpgradeContainer(slot);

        if (upgrade.isEmpty()) {
            return;
        }

        if (upgrade.get() instanceof CookingUpgradeContainer<?, ?> cookingUpgradeContainer && slot.getSlotIndex() == 1) {
            CookingLogicContainer<?> logic = cookingUpgradeContainer.getSmeltingLogicContainer();
            boolean burstCondition = logic.getBurnTimeFinish() - Minecraft.getInstance().level.getGameTime() == logic.getBurnTimeTotal();

            if (!logic.isCooking()) {
                immersiveSophisticated$shouldBurst = false;
                return;
            }

            if (burstCondition && !immersiveSophisticated$shouldBurst) {
                immersiveSophisticated$shouldBurst = true;
                ImmersiveUIBridge.spawnFlameBurst(
                        guiGraphics,
                        screen.getLeftX() + slot.x + 8,
                        screen.getTopY() + slot.y,
                        immersiveSophisticated$random
                );
            } else if (!burstCondition && immersiveSophisticated$shouldBurst) {
                immersiveSophisticated$shouldBurst = false;
            }
        }
    }

    @Redirect(
            method = "renderSuper",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/p3pp3rf1y/sophisticatedcore/client/gui/StorageScreenBase;m_280211_(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V",
                    remap = false
            ),
            require = 0,
            remap = false
    )
    private void immersiveSophisticated$renderDraggedItem(StorageScreenBase<?> instance, GuiGraphics guiGraphics, ItemStack itemStack, int x, int y, String countText) {
        float scale = ImmersiveUIBridge.getHoveredItemScale();
        float deltaTime = Minecraft.getInstance().getDeltaFrameTime();
        float amplitude = ImmersiveUIBridge.getFloatingItemRotationAmplitude();
        float easingSpeed = ImmersiveUIBridge.getFloatingItemEasingSpeed();
        boolean rotationEnabled = ImmersiveUIBridge.isEnableFloatingItemRotation();
        boolean rarityEnabled = ImmersiveUIBridge.isEnableRarityParticles();
        float currentGuiMouseX = immersiveSophisticated$getGuiMouseX();
        float currentGuiMouseY = immersiveSophisticated$getGuiMouseY();
        float previousGuiMouseX = immersiveSophisticated$previousFloatingGuiMouseX;
        float previousGuiMouseY = immersiveSophisticated$previousFloatingGuiMouseY;
        float previousRenderX = immersiveSophisticated$previousFloatingRenderX;
        float previousRenderY = immersiveSophisticated$previousFloatingRenderY;
        long millisSinceDragEvent = System.currentTimeMillis() - immersiveSophisticated$lastDragEventMillis;

        float guiDeltaX = 0f;
        float guiDeltaY = 0f;
        if (!Float.isNaN(previousGuiMouseX)
                && !Float.isNaN(previousGuiMouseY)
                && deltaTime > 0) {
            guiDeltaX = (previousGuiMouseX - currentGuiMouseX) / deltaTime / 20f;
            guiDeltaY = (previousGuiMouseY - currentGuiMouseY) / deltaTime / 20f;
        }

        float renderDeltaX = 0f;
        float renderDeltaY = 0f;
        if (!Float.isNaN(previousRenderX) && !Float.isNaN(previousRenderY) && deltaTime > 0) {
            renderDeltaX = (previousRenderX - x) / deltaTime / 20f;
            renderDeltaY = (previousRenderY - y) / deltaTime / 20f;

            if (millisSinceDragEvent < 100) {
                immersiveSophisticated$deltaX = immersiveSophisticated$dragEventDeltaX;
                immersiveSophisticated$deltaY = immersiveSophisticated$dragEventDeltaY;
            } else if (Mth.abs(guiDeltaX) > 0.0001f || Mth.abs(guiDeltaY) > 0.0001f) {
                immersiveSophisticated$deltaX = guiDeltaX;
                immersiveSophisticated$deltaY = guiDeltaY;
            } else {
                immersiveSophisticated$deltaX = renderDeltaX;
                immersiveSophisticated$deltaY = renderDeltaY;
            }
        } else {
            if (millisSinceDragEvent < 100) {
                immersiveSophisticated$deltaX = immersiveSophisticated$dragEventDeltaX;
                immersiveSophisticated$deltaY = immersiveSophisticated$dragEventDeltaY;
            } else {
                immersiveSophisticated$deltaX = guiDeltaX;
                immersiveSophisticated$deltaY = guiDeltaY;
            }
        }
        immersiveSophisticated$previousFloatingRenderX = x;
        immersiveSophisticated$previousFloatingRenderY = y;
        immersiveSophisticated$previousFloatingGuiMouseX = currentGuiMouseX;
        immersiveSophisticated$previousFloatingGuiMouseY = currentGuiMouseY;

        if (deltaTime > 0) {
            if (Mth.abs(immersiveSophisticated$deltaX) > 0.0001f || Mth.abs(immersiveSophisticated$deltaY) > 0.0001f) {
                immersiveSophisticated$targetAngle = Mth.clamp(
                        -immersiveSophisticated$deltaX / 8f * amplitude,
                        -Mth.HALF_PI / (2 / amplitude),
                        Mth.HALF_PI / (2 / amplitude)
                );
            } else {
                immersiveSophisticated$targetAngle = 0f;
            }

            immersiveSophisticated$currentAngleVelocity +=
                    (immersiveSophisticated$targetAngle - immersiveSophisticated$currentAngle) * easingSpeed * deltaTime;
        }

        immersiveSophisticated$currentAngle = Mth.clamp(
                immersiveSophisticated$currentAngle + immersiveSophisticated$currentAngleVelocity * deltaTime,
                -Mth.HALF_PI / (2 / amplitude),
                Mth.HALF_PI / (2 / amplitude)
        );
        immersiveSophisticated$currentAngleVelocity *= (float) Math.pow(immersiveSophisticated$inertiaDamping, deltaTime);

        if (Mth.abs(immersiveSophisticated$currentAngle) < 0.0005f && Mth.abs(immersiveSophisticated$currentAngleVelocity) < 0.0005f) {
            immersiveSophisticated$currentAngle = 0f;
            immersiveSophisticated$currentAngleVelocity = 0f;
        }

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(x + 8, y + 8, 232.0f);
        guiGraphics.pose().scale(scale, scale, 1f);
        if (rotationEnabled) {
            guiGraphics.pose().mulPose(Axis.ZP.rotation(Mth.abs(immersiveSophisticated$currentAngle) > 0.01f ? immersiveSophisticated$currentAngle : 0f));
        }

        guiGraphics.renderItem(itemStack, -8, -8);

        if (rarityEnabled) {
            int color = immersiveSophisticated$resolveRarityColor(itemStack);

            if (color != 0xffffff) {
                ImmersiveUIBridge.spawnRarityParticle(
                        guiGraphics,
                        color,
                        immersiveSophisticated$deltaX,
                        immersiveSophisticated$deltaY,
                        immersiveSophisticated$random
                );
            }
        }

        Font font = Minecraft.getInstance().font;
        guiGraphics.renderItemDecorations(font, itemStack, -8, -8, countText);
        guiGraphics.pose().popPose();
    }

    @Inject(
            method = "renderSlot",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphics;renderItem(Lnet/minecraft/world/item/ItemStack;II)V",
                    shift = At.Shift.BEFORE
            ),
            require = 0
    )
    private void immersiveSophisticated$renderSlotEffectsFallback(GuiGraphics guiGraphics, Slot slot, CallbackInfo ci) {
        ImmersiveUIBridge.floatingRenderSize(guiGraphics, slot, immersiveSophisticated$hoveredSlot, immersiveSophisticated$expandingProgress);
    }
}
