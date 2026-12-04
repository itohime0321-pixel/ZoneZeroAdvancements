package zonezero.advancements;

import com.mojang.logging.LogUtils;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;

/** Optional LRTactical 1.21.1 integration. Never load its classes when absent. */
final class C4KillBridge {
    private static boolean warned;
    private C4KillBridge() {}

    static boolean isOwnedC4Explosion(DamageSource source,ServerPlayer player) {
        // The actual 0.4.3 CustomExplosion uses vanilla explosion damage with
        // the sticky projectile as its direct entity and the owner as its cause.
        if (!source.is(DamageTypeTags.IS_EXPLOSION) || source.getEntity()!=player
                || !(source.getDirectEntity() instanceof Projectile projectile)
                || projectile.getOwner()!=player
                || !ZoneRules.C4_PROJECTILE.equals(BuiltInRegistries.ENTITY_TYPE.getKey(projectile.getType()).toString()))
            return false;
        try {
            // ThrowableItemEntity extends Projectile and exposes public getItem().
            // Using its stored stack rather than the player's current hand prevents
            // a grenade, TNT, or another sticky device from masquerading as C4.
            Object result=projectile.getClass().getMethod("getItem").invoke(projectile);
            if (!(result instanceof ItemStack stack) || stack.isEmpty()) return false;
            var custom=stack.get(DataComponents.CUSTOM_DATA);
            return custom!=null && ZoneRules.isC4Item(
                    BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),
                    custom.copyTag().getString("ThrowableId"));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
            // An incompatible optional mod update must not interrupt death handling
            // or award generic explosion kills by guessing.
            if (!warned) {
                warned=true;
                LogUtils.getLogger().warn("ZoneZero: unable to confirm LRTactical C4 identity; C4 kills will not be guessed.",error);
            }
            return false;
        }
    }
}
