package zonezero.advancements.mixin;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zonezero.advancements.ZoneZeroAdvancements;

/** Format the one vanilla announcement rather than broadcasting a second message. */
@Mixin(AdvancementType.class)
public abstract class AdvancementAnnouncementMixin {
    @Inject(method="createAnnouncement",at=@At("RETURN"),cancellable=true,require=1)
    private void zz$format(AdvancementHolder holder, ServerPlayer player, CallbackInfoReturnable<MutableComponent> cir) {
        if (!ZoneZeroAdvancements.isOwnAnnouncement(holder)) return;
        holder.value().display().ifPresent(display ->
            cir.setReturnValue(ZoneZeroAdvancements.formatAnnouncement(player.getDisplayName(),display)));
    }
}
