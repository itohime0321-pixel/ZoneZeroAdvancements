package zonezero.advancements;

import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import java.lang.reflect.Method;
import java.util.Optional;

/** Use the actual spawned TaCZ projectile and server gun index; optional dependency. */
final class RocketKillBridge {
    private static Method getGunId,getIndex,getType;
    private static boolean unavailable,warned;
    private RocketKillBridge() {}

    static boolean isOwnedRocketProjectile(Entity direct,ServerPlayer player) {
        if (unavailable || !(direct instanceof Projectile projectile)
                || projectile.getOwner()!=player
                || !"tacz:bullet".equals(BuiltInRegistries.ENTITY_TYPE.getKey(projectile.getType()).toString()))
            return false;
        try {
            if (getGunId==null) {
                var loader=RocketKillBridge.class.getClassLoader();
                Class<?> api=Class.forName("com.tacz.guns.api.TimelessAPI",false,loader);
                Class<?> index=Class.forName("com.tacz.guns.resource.index.CommonGunIndex",false,loader);
                Method gunId=projectile.getClass().getMethod("getGunId");
                Method common=api.getMethod("getCommonGunIndex",ResourceLocation.class);
                Method category=index.getMethod("getType");
                if (gunId.getReturnType()!=ResourceLocation.class
                        || common.getReturnType()!=Optional.class || category.getReturnType()!=String.class)
                    throw new NoSuchMethodException("TaCZ gun index signature changed");
                getIndex=common;getType=category;getGunId=gunId;
            }
            if (!(getGunId.invoke(projectile) instanceof ResourceLocation id)) return false;
            // Query the current index, rather than guessing from an ammo ID,
            // blast radius, weapon name, or the player's current held item.
            if (!(getIndex.invoke(null,id) instanceof Optional<?> index) || index.isEmpty()) return false;
            return ZoneRules.isRocketCategory(getType.invoke(index.get()));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            if (getGunId==null) unavailable=true;
            if (!warned) {
                warned=true;
                LogUtils.getLogger().warn("ZoneZero: could not verify TaCZ launcher category; rocket kills will not be guessed.",e);
            }
            return false;
        }
    }
}
