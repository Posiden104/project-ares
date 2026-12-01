package com.redplanet.client;

import com.redplanet.RedPlanetSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;

/**
 * The suit's tank alarms: a soft double tone as the worn tank falls past a quarter, and a louder,
 * more urgent one past a tenth. Each sounds once on the way down, and re-arms once the tank is back
 * above its mark (a fresh tank fitted, say).
 *
 * <p>Also a single double chirp when the suit switches to its own air because the room's CO2 is too
 * high.
 *
 * <p>Client-side and heard only by the wearer, like a real suit's alarm in your helmet.
 */
final class SuitAlarms {
    private SuitAlarms() {}

    private static final float LOW = 0.25F;
    private static final float CRITICAL = 0.10F;
    /** How far back above a mark the tank must climb before that alarm can sound again. */
    private static final float REARM = 0.02F;

    private static boolean lowArmed = true;
    private static boolean criticalArmed = true;
    /** Whether the suit was already on its own air for CO2 last tick. */
    private static boolean onCo2;

    static void tickClient() {
        if (!ClientOxygenState.hasState() || !ClientOxygenState.hasTank()) {
            onCo2 = false;
            return;
        }
        // One beep as the suit takes over for the room's CO2; none while it stays on, or as it hands
        // back.
        boolean co2 = ClientOxygenState.suitOnCo2();
        if (co2 && !onCo2 && RedPlanetClientConfig.SUIT_ALARMS.get()) {
            play(RedPlanetSounds.SUIT_CO2.get(), 0.6F);
        }
        onCo2 = co2;
        float tank = ClientOxygenState.tankFraction();
        boolean alarms = RedPlanetClientConfig.SUIT_ALARMS.get();

        if (tank <= CRITICAL && criticalArmed) {
            criticalArmed = false;
            lowArmed = false;
            if (alarms) {
                play(RedPlanetSounds.SUIT_O2_CRITICAL.get(), 1.0F);
            }
        } else if (tank <= LOW && lowArmed) {
            lowArmed = false;
            if (alarms) {
                play(RedPlanetSounds.SUIT_O2_LOW.get(), 0.45F);
            }
        }
        if (tank > LOW + REARM) {
            lowArmed = true;
        }
        if (tank > CRITICAL + REARM) {
            criticalArmed = true;
        }
    }

    private static void play(net.minecraft.sounds.SoundEvent sound, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, 1.0F, volume));
    }
}
