package thunder.hack.injection;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import thunder.hack.features.modules.render.Trails;
import thunder.hack.utility.interfaces.IEntity;

import java.util.ArrayList;
import java.util.List;

@Mixin(Entity.class)
public abstract class MixinEntity implements IEntity {
    @org.spongepowered.asm.mixin.Shadow private net.minecraft.world.phys.AABB bb;
    @org.spongepowered.asm.mixin.injection.Inject(method="getBoundingBox", at=@org.spongepowered.asm.mixin.injection.At("HEAD"), cancellable=true)
    private void thunderhack$hitBoxes(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<net.minecraft.world.phys.AABB> result) {
        var client = net.minecraft.client.Minecraft.getInstance();
        var entity = (net.minecraft.world.entity.Entity) (Object) this;
        if (client.player == null || client.level == null || entity.level() != client.level || entity == client.player) return;
        if (thunder.hack.core.manager.client.ModuleManager.hitBox.isEnabled()
                && (!thunder.hack.core.manager.client.ModuleManager.aura.isEnabled() || thunder.hack.features.modules.combat.HitBox.affectToAura.getValue()))
            result.setReturnValue(bb.inflate(thunder.hack.features.modules.combat.HitBox.XZExpand.getValue() / 2f,
                    thunder.hack.features.modules.combat.HitBox.YExpand.getValue() / 2f,
                    thunder.hack.features.modules.combat.HitBox.XZExpand.getValue() / 2f));
    }

    @Unique
    private final List<Trails.Trail> thunderhack$trails = new ArrayList<>();

    @Override
    public List<Trails.Trail> getTrails() {
        return thunderhack$trails;
    }

    @Override
    public BlockPos thunderHack_Recode$getVelocityBP() {
        return ((Entity) (Object) this).getOnPos();
    }

    @org.spongepowered.asm.mixin.injection.Inject(method="isInWater", at=@org.spongepowered.asm.mixin.injection.At("HEAD"), cancellable=true)
    private void thunderhack$water(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> result) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if ((Object)this == mc.player && mc.player != null && thunder.hack.core.manager.client.ModuleManager.noWaterCollision.isEnabled()) result.setReturnValue(false);
    }

    @org.spongepowered.asm.mixin.injection.Inject(method="isInLava", at=@org.spongepowered.asm.mixin.injection.At("HEAD"), cancellable=true)
    private void thunderhack$lava(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> result) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if ((Object)this == mc.player && mc.player != null && thunder.hack.core.manager.client.ModuleManager.noWaterCollision.isEnabled()) result.setReturnValue(false);
    }

    @org.spongepowered.asm.mixin.injection.Inject(method="setSwimming", at=@org.spongepowered.asm.mixin.injection.At("HEAD"), cancellable=true)
    private void thunderhack$swim(boolean swimming, org.spongepowered.asm.mixin.injection.callback.CallbackInfo result) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (swimming && (Object)this == mc.player && mc.player != null && thunder.hack.core.manager.client.ModuleManager.noWaterCollision.isEnabled()) result.cancel();
    }

    @org.spongepowered.asm.mixin.injection.Inject(method="getBlockSpeedFactor", at=@org.spongepowered.asm.mixin.injection.At("HEAD"), cancellable=true)
    private void thunderhack$blockSpeed(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Float> result) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        var mod = thunder.hack.core.manager.client.ModuleManager.noSlow;
        if ((Object)this != mc.player || mc.player == null || mc.level == null || !mod.isEnabled()) return;
        var here = mc.level.getBlockState(mc.player.blockPosition());
        var below = mc.level.getBlockState(mc.player.getBlockPosBelowThatAffectsMyMovement());
        if (mod.soulSand.getValue() && (here.is(net.minecraft.world.level.block.Blocks.SOUL_SAND) || below.is(net.minecraft.world.level.block.Blocks.SOUL_SAND))
                || mod.honey.getValue() && (here.is(net.minecraft.world.level.block.Blocks.HONEY_BLOCK) || below.is(net.minecraft.world.level.block.Blocks.HONEY_BLOCK))) result.setReturnValue(1f);
    }

    @org.spongepowered.asm.mixin.injection.Inject(method="makeStuckInBlock", at=@org.spongepowered.asm.mixin.injection.At("HEAD"), cancellable=true)
    private void thunderhack$slowBlocks(net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.phys.Vec3 multiplier, org.spongepowered.asm.mixin.injection.callback.CallbackInfo result) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        var mod = thunder.hack.core.manager.client.ModuleManager.noSlow;
        if ((Object)this != mc.player || mc.player == null || !mod.isEnabled()) return;
        if (mod.sweetBerryBush.getValue() && state.is(net.minecraft.world.level.block.Blocks.SWEET_BERRY_BUSH)
                || mod.cobweb.getValue() && state.is(net.minecraft.world.level.block.Blocks.COBWEB)
                || mod.powderSnow.getValue() && state.is(net.minecraft.world.level.block.Blocks.POWDER_SNOW)) result.cancel();
    }
}
