package zonezero.advancements.mixin;

import net.minecraft.advancements.DisplayInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zonezero.advancements.ZoneZeroAdvancements;

/** The NeoForge earned event still fires; bridges checking this flag skip only historical awards. */
@Mixin(DisplayInfo.class)
public abstract class BackfillAnnouncementMixin {
    @Inject(method="shouldAnnounceChat",at=@At("HEAD"),cancellable=true,require=1)
    private void zz$muteHistoricalAward(CallbackInfoReturnable<Boolean> cir) {
        if (ZoneZeroAdvancements.isSilentDisplay((DisplayInfo)(Object)this)) cir.setReturnValue(false);
    }
}
