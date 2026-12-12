package pl.ghostbuilder.mixin;

import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.ghostbuilder.GhostBuilder;
import pl.ghostbuilder.Painter;

/** Ctrl + scroll zmienia tryb różdżki (jak w Litematice). */
@Mixin(Mouse.class)
public class MouseMixin {
    @Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true)
    private void ghostbuilder$scroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (vertical != 0 && GhostBuilder.wandActive() && Painter.ctrlDown()) {
            Painter.cycle(vertical > 0 ? -1 : 1);
            ci.cancel();
        }
    }
}
