package pl.ghostbuilder.mixin;

import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec2f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.ghostbuilder.Bot;

/** Gdy bot działa, to on "wciska" W, spację i shift. */
@Mixin(KeyboardInput.class)
public class KeyboardInputMixin extends Input {
    @Inject(method = "tick", at = @At("TAIL"))
    private void ghostbuilder$tick(CallbackInfo ci) {
        if (!Bot.running) return;
        this.playerInput = new PlayerInput(Bot.forward, false, false, false, Bot.jump, Bot.sneak, false);
        this.movementVector = new Vec2f(0.0f, Bot.forward ? 1.0f : 0.0f);
    }
}
