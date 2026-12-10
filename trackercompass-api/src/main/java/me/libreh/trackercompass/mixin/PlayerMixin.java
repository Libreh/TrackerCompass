package me.libreh.trackercompass.mixin;

import me.libreh.trackercompass.api.TrackerCompassRegistry;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public class PlayerMixin {
    @Inject(method = "destroyVanishingCursedItems", at = @At("TAIL"))
    private void destroyTrackers(CallbackInfo ci) {
        Inventory inv = ((Player) (Object) this).getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (TrackerCompassRegistry.isAny(inv.getItem(i))) {
                inv.removeItemNoUpdate(i);
            }
        }
    }
}
