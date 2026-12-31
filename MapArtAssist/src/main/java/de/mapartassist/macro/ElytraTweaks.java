package de.mapartassist.macro;

import de.mapartassist.config.ModConfig;
import de.mapartassist.guard.SpawnerGuard;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Items;
import org.lwjgl.glfw.GLFW;

/**
 * Elytra-Extras (spaeter koennen hier weitere dazukommen).
 *
 * "W in der Luft sperren": Mit angelegter Elytra und in der Luft hat die W-Taste keine Wirkung.
 * Am Boden laeuft man ganz normal.
 */
public final class ElytraTweaks {
    private ElytraTweaks() {}

    private static boolean suppressed;

    /** Elytra am Koerper und in der Luft (nicht im Wasser, an Leitern oder im Creative-Flug). */
    public static boolean airborneWithElytra(ClientPlayerEntity p) {
        if (!p.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)) return false;
        return !p.isOnGround() && !p.isTouchingWater() && !p.isInLava() && !p.isClimbing()
                && !p.getAbilities().flying;
    }

    /** Am Anfang jedes Ticks, bevor der Spieler seine Eingabe liest. */
    public static void tickStart(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        boolean want = ModConfig.get().elytraNoForward && p != null && mc.currentScreen == null
                && !SpawnerGuard.active() && MovementRecorder.state != MovementRecorder.State.PLAYING
                && airborneWithElytra(p);
        if (want) {
            mc.options.forwardKey.setPressed(false);
            suppressed = true;
            return;
        }
        if (suppressed) {
            suppressed = false;
            // Gelandet: wird W noch gehalten, gleich wieder als gedrueckt melden
            if (p != null && mc.currentScreen == null) {
                InputUtil.Key key = KeyBindingHelper.getBoundKeyOf(mc.options.forwardKey);
                if (key.getCategory() == InputUtil.Type.KEYSYM
                        && GLFW.glfwGetKey(mc.getWindow().getHandle(), key.getCode()) == GLFW.GLFW_PRESS) {
                    mc.options.forwardKey.setPressed(true);
                }
            }
        }
    }
}
