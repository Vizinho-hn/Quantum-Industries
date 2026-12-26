package br.com.quantumindustries.mixin;

import br.com.quantumindustries.orders.MachineBoosts;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

@Pseudo
@Mixin(targets = {
        "com.leclowndu93150.thaumaturge.content.infusion.BlockEntityInfusionMatrix",
        "me.jddev0.ep.block.entity.AssemblingMachineBlockEntity",
        "me.jddev0.ep.block.entity.PoweredFurnaceBlockEntity",
        "me.jddev0.ep.block.entity.CompressorBlockEntity",
        "me.jddev0.ep.block.entity.FluidTransposerBlockEntity",
        "rearth.oritech.block.base.entity.MachineBlockEntity",
        "mekanism.common.tile.prefab.TileEntityProgressMachine",
        "mekanism.common.tile.factory.TileEntityFactory",
        "com.klikli_dev.occultism.common.blockentity.GoldenSacrificialBowlBlockEntity"
}, remap = false)
abstract class MachineTargetMixin implements MachineBoosts.Target {
    @Unique private MachineBoosts.Channel quantumindustries$channel;
    @Override public MachineBoosts.Channel qiChannel() { return quantumindustries$channel; }
    @Override public void qiChannel(MachineBoosts.Channel channel) { quantumindustries$channel = channel; }
}
