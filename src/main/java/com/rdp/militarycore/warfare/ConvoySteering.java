package com.rdp.militarycore.warfare;

import net.minecraft.util.math.MathHelper;

/** Native control inputs only. Brake before large heading changes on a narrow road. */
public final class ConvoySteering {
    public final float turn;
    public final boolean brake, forward, backward;
    private ConvoySteering(float turn, boolean brake, boolean forward, boolean backward) {
        this.turn = turn; this.brake = brake; this.forward = forward; this.backward = backward;
    }
    public static ConvoySteering toward(double dx, double dz, float yaw, double speed, double throttle,
                                        boolean returning, boolean reverseAvailable, boolean parking) {
        if (!Double.isFinite(dx) || !Double.isFinite(dz) || !Float.isFinite(yaw) || !Double.isFinite(speed)
                || !Double.isFinite(throttle) || speed < 0 || throttle < 0) throw new IllegalArgumentException("Invalid native convoy motion");
        float error = MathHelper.wrapDegrees((float)Math.toDegrees(Math.atan2(-dx, dz)) - yaw);
        boolean reverse = returning && reverseAvailable && Math.abs(error) > 90;
        if (reverse) error = MathHelper.wrapDegrees(error + 180);
        boolean turning = Math.abs(error) > 18;
        boolean approachingStop = parking && Math.sqrt(dx * dx + dz * dz) < 3 + speed * 30;
        boolean brake = turning || throttle > .25 || speed > .45 || approachingStop;
        // Rotating while residual forward momentum persists steers a braking chassis off the deck.
        float turn = turning && speed > .05 ? 0 : MathHelper.clamp(error, -4, 4);
        return new ConvoySteering(turn, brake, !brake && !reverse && throttle < .18, !brake && reverse);
    }
}
