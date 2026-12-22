package br.com.quantumindustries.orders;

import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.matter.AtomicBank;
import br.com.quantumindustries.menu.BankMenu;
import br.com.quantumindustries.menu.FacilityMenu;
import br.com.quantumindustries.menu.PlantMenu;
import br.com.quantumindustries.production.PlantBlockEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.level.block.entity.BlockEntity;

/** A server-side lease on a specific machine and desk, never reconstructed from a client position. */
public record RemotePanel(QuantumComputer desk, BlockEntity target) {
    public boolean valid(ServerPlayer user) {
        var level = user.level();
        var pos = target.getBlockPos();
        var base = desk.getBlockPos();
        if (target.isRemoved() || desk.isRemoved() || !desk.canUse(user) || !level.hasChunkAt(base)
                || level.getBlockEntity(base) != desk || !level.hasChunkAt(pos) || level.getBlockEntity(pos) != target
                || !level.getWorldBorder().isWithinBounds(pos) || !level.mayInteract(user, pos)) return false;
        if (target instanceof WorkCell cell && cell.reservedForDesk()) return false;
        if (!WorkshopRadio.owned(target, user.getUUID())
                && !(target instanceof PlantBlockEntity local && local.canUse(user))
                && !(target instanceof AtomicBank bank && bank.canUse(user))) return false;
        var bus = WorkshopNetwork.scan(level, base);
        return !bus.conflict() && !bus.oversized() && (target == desk.cabinet() || bus.reaches(pos));
    }

    public boolean open(ServerPlayer user) {
        if (!valid(user)) return false;
        var pos = target.getBlockPos();
        if (target instanceof PlantBlockEntity plant) {
            return user.openMenu(new SimpleMenuProvider((id, inv, player) ->
                    new PlantMenu(id, inv, pos, plant.station(), this), plant.statusTitle()), buf -> {
                buf.writeBlockPos(pos);
                buf.writeEnum(plant.station());
            }).isPresent();
        }
        if (target instanceof AtomicBank bank) {
            return user.openMenu(new SimpleMenuProvider((id, inv, player) ->
                    new BankMenu(id, inv, pos, this), bank.statusTitle()), pos).isPresent();
        }
        if (target instanceof Facility machine) {
            return user.openMenu(new SimpleMenuProvider((id, inv, player) ->
                    new FacilityMenu(id, inv, pos, this), machine.statusTitle()), pos).isPresent();
        }
        return false;
    }
}
