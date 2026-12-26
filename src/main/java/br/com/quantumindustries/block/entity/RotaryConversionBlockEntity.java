package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.thermal.ThermalInspectable;
import br.com.quantumindustries.thermal.ThermalSnapshot;
import br.com.quantumindustries.energy.ThermoelectricModel;
import br.com.quantumindustries.thermal.ThermalNetwork;
import java.util.List;
import br.com.quantumindustries.block.IndustrialConversionBlock;
import br.com.quantumindustries.block.IndustrialConversionBlock.Kind;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.energy.ConversionPower;
import br.com.quantumindustries.energy.GeneratorModel;
import br.com.quantumindustries.energy.TransferBudget;
import br.com.quantumindustries.gas.IndustrialGas;
import br.com.quantumindustries.mechanical.KineticDynamics;
import br.com.quantumindustries.mechanical.KineticNetworkManager;
import br.com.quantumindustries.mechanical.RotationalBlockEntity;
import br.com.quantumindustries.orders.MachineBoosts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** Sources pay for the following tick before advertising QKS torque. Generators are sinks. */
public final class RotaryConversionBlockEntity extends RotationalBlockEntity implements EnergyInspectable, MachineStatusInspectable,
        ThermalInspectable, MachineBoosts.Target {
    public static final int MOTOR_COST=24, MOTOR_CAPACITY=18, STEAM_COST=10, STEAM_CAPACITY=24, GENERATOR_LOAD=GeneratorModel.MAX_LOAD, GENERATOR_MAX=8;
    private static final int BUFFER=1200, TRANSFER=64;
    private static final int ROTOR_RESET_HEAT = 40;
    private static final int LEGACY_HEAT_CAPACITY = 1;
    private int lastRotorHeatDelta;
    private final SimpleEnergyHandler battery=new SimpleEnergyHandler(BUFFER,TRANSFER,TRANSFER);
    private final TransferBudget budget=new TransferBudget(TRANSFER);
    private String operator="";
    private boolean enabled=true;
    private long paidTick=Long.MIN_VALUE, activePaidTick=Long.MIN_VALUE;
    private int lastGenerated;
    private int excitation, field, generationRemainder, rotorHeat;
    private boolean thermalTrip;
    /** Steam engine governor: configured ceiling in RPM, persisted and editable in the QUI. */
    public static final int RPM_FLOOR = 10, RPM_CEILING = 360;
    private static final int RPM_HYSTERESIS = 10;
    private static final double BASE_MAX_ANGULAR_SPEED = RATED_SPEED;
    private boolean rpmThrottled, syncPending;
    private int lastSteamDebit, lastMotorDebit;
    private int rpmMax = RPM_CEILING;
    private final br.com.quantumindustries.energy.MachineEnergyPort energyPort =
        new br.com.quantumindustries.energy.MachineEnergyPort(this, battery, this::isMotor, this::generator, budget, this::setChanged);

    /** Work already covered by the 24 FE that the motor pays each tick. */
    private static final double RATED_WORK = MOTOR_COST / GeneratorModel.MOTOR_FE_PER_WORK;
    private MachineBoosts.Channel channel;
    private int gear = 1, governorDebit;
    private double prepaidWork;
    @Override public MachineBoosts.Channel qiChannel() { return channel; }
    @Override public void qiChannel(MachineBoosts.Channel value) { channel = value; }
    public boolean governed() { return IndustrialConversionBlock.governed(getBlockState()); }
    /** Speed multiple in force. The computer has to renew it every tick. */
    public int gear() { return gear; }
    public int governorDebit() { return governorDebit; }
    @Override public double overdrive() { return gear; }
    @Override public double availableDriveWork() {
        return isMotor() ? RATED_WORK + prepaidWork : Double.POSITIVE_INFINITY;
    }
    @Override public void spendDriveWork(double work) {
        if (isMotor()) prepaidWork = Math.max(0, prepaidWork - Math.max(0, work - RATED_WORK));
    }
    /** Buys only the work spent since the last tick, so an idle or coasting shaft costs next to nothing. */
    private void feedGovernor(boolean supplied) {
        governorDebit = 0;
        gear = supplied && governed() && channel != null ? channel.speed(null) : 1;
        if (gear == 1) return;
        double full = MOTOR_CAPACITY * gear * RATED_SPEED * gear * KineticNetworkManager.STEP_SECONDS - RATED_WORK;
        double missing = full - prepaidWork;
        if (missing < .5) return;
        governorDebit = channel.draw((int) Math.ceil(missing * GeneratorModel.MOTOR_FE_PER_WORK));
        prepaidWork += governorDebit / GeneratorModel.MOTOR_FE_PER_WORK;
    }

    public net.neoforged.neoforge.transfer.energy.EnergyHandler energyPort() { return energyPort; }

    public RotaryConversionBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.ROTARY_CONVERSION_ENTITY.get(),pos,state); }
    public Kind kind() { return ((IndustrialConversionBlock)getBlockState().getBlock()).kind(); }
    public boolean isMotor() { return kind()==Kind.MOTOR; }
    private boolean generator() { return kind()==Kind.GENERATOR; }
    public boolean isGenerator() { return generator(); }
    public boolean isEnabled() { return enabled; }
    public int rotorHeat() { return rotorHeat; }
    public boolean isThermalTrip() { return thermalTrip; }
    public int excitation() { return excitation; }
    public int field() { return field; }
    public int rpmMax() { return rpmMax; }
    public boolean throttled() { return rpmThrottled; }
    public int lastMotorDebit() { return lastMotorDebit; }
    public int lastSteamDebit() { return lastSteamDebit; }
    public double effectiveRpmLimit() { return KineticDynamics.toRpm(maxAngularSpeed() * gear); }

    private void updateGovernor() {
        double speed = Math.abs(rpm());
        // Keep a non-zero restart speed even at the 10 RPM minimum setting.
        if (speed >= rpmMax - .5) rpmThrottled = true;
        else if (speed <= rpmMax - Math.min(RPM_HYSTERESIS, rpmMax / 2)) rpmThrottled = false;
    }
    /** Adjusts the steam engine governor within the safe band; ignored for other kinds. */
    public void setRpmMax(int value) {
        if (kind() != Kind.STEAM_ENGINE || !(level instanceof ServerLevel) || isRemoved()) return;
        int clamped = Math.clamp(value, RPM_FLOOR, RPM_CEILING);
        if (clamped == rpmMax) return;
        rpmMax = clamped;
        updateGovernor();
        changed();
    }
    /** The steam engine can never spin past its configured governor speed. */
    @Override public double maxAngularSpeed() {
        if (kind() != Kind.STEAM_ENGINE) return BASE_MAX_ANGULAR_SPEED;
        return Math.min(BASE_MAX_ANGULAR_SPEED, rpmMax * Math.PI / 30.0);
    }
    public int lastGenerated() { return lastGenerated; }
    public boolean needsExcitation() { return generator() && enabled && field==0 && excitation<GeneratorModel.FIELD_START && authorized(); }
    private boolean authorized() { return ConversionAuthorization.permitted(level,operator,kind()); }
    public boolean bind(Player player) {
        if (!ConversionAuthorization.canBind(level,worldPosition,player,kind())) return false;
        if (!authorized()) { operator=player.getUUID().toString(); changed(); }
        return authorized();
    }
    public void toggle(Player player) {
        if (bind(player)) {
            enabled = !enabled;
            paidTick = activePaidTick = Long.MIN_VALUE;
            lastMotorDebit = lastSteamDebit = 0;
            rpmThrottled = false;
            changed();
        }
    }
    public Direction mechanicalFace() { return IndustrialConversionBlock.facing(getBlockState()).getClockWise(); }
    @Override public Direction.Axis axle() { return mechanicalFace().getAxis(); }
    @Override public boolean connectsMechanical(Direction side) { return side==mechanicalFace(); }
    @Override public boolean allowsCrank() { return false; }
    @Override public double kineticInertia() { return kind()==Kind.STEAM_ENGINE ? 4.0 : 2.8; }
    @Override public double kineticDrag() { return .24; }
    @Override public int sourceCapacity() {
        if (level==null || !enabled || !authorized() || (level.getGameTime()!=paidTick && level.getGameTime()!=activePaidTick)) return 0;
        return kind()==Kind.MOTOR ? MOTOR_CAPACITY * gear : kind()==Kind.STEAM_ENGINE ? STEAM_CAPACITY : 0;
    }
    @Override public int requestedLoad() {
        return generator() && enabled && authorized() && !thermalTrip
                ? GeneratorModel.load(field>0 || excitation>=GeneratorModel.FIELD_START,energy(),BUFFER,rpm()) : 0;
    }
    /** The regulator turns its whole load into braking torque. */
    @Override public double kineticLoadTorque() { return requestedLoad(); }
    @Override
    public ThermalSnapshot thermalSnapshot() {
        int ambient = level instanceof ServerLevel server
                ? ThermalNetwork.ambientAt(server, worldPosition) : ThermoelectricModel.AMBIENT;
        int temperature = ambient + rotorHeat;
        long net = (long) lastRotorHeatDelta * LEGACY_HEAT_CAPACITY;
        return new ThermalSnapshot(temperature, ambient, (long) temperature * LEGACY_HEAT_CAPACITY,
                LEGACY_HEAT_CAPACITY, Math.max(0, net), Math.max(0, -net), net,
                ambient + ROTOR_RESET_HEAT, ambient + GeneratorModel.MAX_HEAT, List.of());
    }

    @Override public int energy() { return kind()==Kind.STEAM_ENGINE ? 0 : (int)battery.getAmountAsLong(); }
    @Override public int capacity() { return kind()==Kind.STEAM_ENGINE ? 0 : BUFFER; }
    @Override public boolean acceptsBatteryDischarge() { return isMotor() || needsExcitation(); }
    @Override public Component inspectTitle() { return Component.translatable("block.quantumindustries."+kind().id); }
    @Override public Component inspectDetail() { return statusDetail(); }
    @Override public int receiveEnergy(int offered) {
        if (!(level instanceof ServerLevel server) || offered<=0) return 0;
        if (needsExcitation()) {
            int n=Math.min(Math.min(offered,budget.receiveRemaining(server.getGameTime())),GeneratorModel.FIELD_START-excitation);
            excitation+=n;budget.recordReceive(server.getGameTime(),n);if(n>0)setChanged();return n;
        }
        if (!isMotor()) return 0;
        int n;
        try(var tx=Transaction.openRoot()) {
            n=battery.insert(Math.min(offered,budget.receiveRemaining(server.getGameTime())),tx);
            if(n>0)tx.commit();
        }
        if(n>0){budget.recordReceive(server.getGameTime(),n);setChanged();}
        return n;
    }
    @Override public int extractEnergy(int offered) {
        if (!(level instanceof ServerLevel server) || !generator() || offered<=0) return 0;
        int n;
        try(var tx=Transaction.openRoot()) {
            n=battery.extract(Math.min(offered,budget.extractRemaining(server.getGameTime())),tx);
            if(n>0)tx.commit();
        }
        if(n>0){budget.recordExtract(server.getGameTime(),n);setChanged();}
        return n;
    }
    public static final int STEAM_RESERVE = 100;
    private int steamReserve, inletPressureKpa;
    private long lastSteamIntake = Long.MIN_VALUE;

    public int inletPressureKpa() { return inletPressureKpa; }

    private void recordSteamIntake(ServerLevel server, int pressureKpa) {
        inletPressureKpa = Math.clamp(pressureKpa, 0, GasTransporterBlockEntity.MAX_KPA);
        lastSteamIntake = server.getGameTime();
    }

    public int receiveGas(IndustrialGas gas, int amount, Direction side, int inletPressure) {
        if (!(level instanceof ServerLevel server) || isRemoved() || kind() != Kind.STEAM_ENGINE
                || gas != IndustrialGas.STEAM || amount <= 0 || inletPressure < 2
                || side != IndustrialConversionBlock.facing(getBlockState()).getOpposite()
                || !enabled || !authorized()) return 0;
        int accepted = Math.min(amount, STEAM_RESERVE - steamReserve);
        steamReserve += accepted;
        if (accepted > 0) {
            recordSteamIntake(server, inletPressure);
            setChanged();
        }
        return accepted;
    }

    public int steamReserve() { return steamReserve; }

    @Override public void setChanged() {
        super.setChanged();
        syncPending = true;
    }

    public void tick() {
        if (!(level instanceof ServerLevel server) || isRemoved()) return;
        if (inletPressureKpa > 0 && server.getGameTime() > lastSteamIntake + 10) {
            inletPressureKpa = 0;
            syncPending = true;
        }
        if (paidTick==server.getGameTime()) activePaidTick=paidTick;
        var snap=KineticNetworkManager.snapshot(server,worldPosition);
        applyKineticSnapshot(snap);
        int previousOutput = lastGenerated;
        lastGenerated = 0;
        if (generator()) {
            int oldField = field, oldExcitation = excitation, oldRemainder = generationRemainder;
            boolean oldTrip = thermalTrip;
            tickAlternator(snap.powered(), Math.abs(rpm()), KineticNetworkManager.claimLoadWork(server, worldPosition));
            if (lastGenerated > 0 || previousOutput != lastGenerated || oldField != field || oldExcitation != excitation
                    || oldRemainder != generationRemainder || oldTrip != thermalTrip || lastRotorHeatDelta != 0)
                setChanged();
        } else if (enabled && authorized() && paidTick != server.getGameTime() + 1) {
            if (isMotor() && energy()>=MOTOR_COST) {
                try(var tx=Transaction.openRoot()){
                    if(battery.extract(MOTOR_COST,tx)==MOTOR_COST){tx.commit();paidTick=server.getGameTime()+1;setChanged();}
                }
            } else if (kind()==Kind.STEAM_ENGINE) {
                // Governor with hysteresis: stop admitting steam at the limit and only
                // resume once the rotor has dropped clearly below it again.
                updateGovernor();
                if (!rpmThrottled) {
                    Direction inlet=IndustrialConversionBlock.facing(getBlockState()).getOpposite();
                    BlockPos source=worldPosition.relative(inlet);
                    if (steamReserve >= STEAM_COST) {
                        steamReserve -= STEAM_COST;
                        paidTick = server.getGameTime() + 1;
                        setChanged();
                    } else if (server.hasChunkAt(source) && server.getBlockEntity(source) instanceof SteamBoilerBlockEntity boiler
                            && boiler.steam() >= STEAM_COST) {
                        int pressure = boiler.outletPressureKpa();
                        if (boiler.takeSteam(STEAM_COST, inlet.getOpposite()) == STEAM_COST) {
                            recordSteamIntake(server, pressure);
                            paidTick = server.getGameTime() + 1;
                            setChanged();
                        }
                    }
                }
            }
        }
        if(generator()) ConversionPower.distribute(server,worldPosition,this::energy,this::extractEnergy,budget);
        if (isMotor()) feedGovernor(paidTick == server.getGameTime() + 1);
        lastMotorDebit = isMotor() && paidTick == server.getGameTime() + 1 ? MOTOR_COST : 0;
        lastSteamDebit = kind() == Kind.STEAM_ENGINE && paidTick == server.getGameTime() + 1 ? STEAM_COST : 0;
        if (syncPending && server.getGameTime() % 10 == 0) {
            syncPending = false;
            server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }
    private void tickAlternator(boolean powered,double speed,double work){
        int previousHeat = rotorHeat;
        // Without a field there are no currents to heat the rotor, so a tripped one cools down at any speed.
        rotorHeat=GeneratorModel.heat(rotorHeat,field>0?speed:0);
        lastRotorHeatDelta = rotorHeat - previousHeat;
        if(rotorHeat>=GeneratorModel.MAX_HEAT)thermalTrip=true;
        if(thermalTrip&&rotorHeat<=ROTOR_RESET_HEAT)thermalTrip=false;
        if(!enabled||!authorized()||!powered||thermalTrip){
            if(field>0)field--;generationRemainder=0;return;
        }
        // A field lost in a pause is lit again from the own reserve, once the shaft is fast enough to keep it.
        int missing=GeneratorModel.FIELD_START-excitation;
        if(field==0&&missing>0&&energy()>=missing&&GeneratorModel.netRate(speed)>0)try(var tx=Transaction.openRoot()){
            if(battery.extract(missing,tx)==missing){excitation+=missing;tx.commit();}
        }
        if(field==0&&excitation>=GeneratorModel.FIELD_START&&speed>=12){
            excitation-=GeneratorModel.FIELD_START;field=GeneratorModel.MAX_FIELD;
        }
        if(field==0){generationRemainder=0;return;}
        int gross=GeneratorModel.grossRate(speed);
        // Self-excitation is paid first. At low speed the field reserve decays.
        if(gross<GeneratorModel.SCALE)field--;
        if(energy()>=BUFFER||gross<=GeneratorModel.SCALE){generationRemainder=0;return;}
        int allowed = GeneratorModel.workLimitedRate(GeneratorModel.netRate(speed), work);
        if (allowed <= 0) { generationRemainder=0; return; }
        int scaled=allowed+generationRemainder;
        int produced=scaled/GeneratorModel.SCALE;
        generationRemainder=scaled%GeneratorModel.SCALE;
        if(produced>0)try(var tx=Transaction.openRoot()){
            lastGenerated=battery.insert(produced,tx);
            if(lastGenerated>0)tx.commit();
        }
        if(lastGenerated<produced||energy()>=BUFFER)generationRemainder=0;
    }
    @Override public Component statusTitle(){return inspectTitle();}
    @Override public Component statusDetail(){
        if(kind()==Kind.STEAM_ENGINE) return Component.translatable("message.quantumindustries.steam_engine.reserve", steamReserve, STEAM_RESERVE, Math.round(rpm()));
        if(generator())return Component.translatable("message.quantumindustries.alternator.status",energy(),capacity(),Math.round(rpm()),lastGenerated,field>0?field:excitation,GeneratorModel.FIELD_START,rotorHeat,
                Component.translatable("message.quantumindustries.alternator."+(thermalTrip?"overheat":!enabled?"disabled":field==0&&excitation<GeneratorModel.FIELD_START?"excitation":"ready")));
        return Component.translatable("message.quantumindustries.rotary_conversion.status",energy(),capacity(),Math.round(rpm()),lastGenerated);
    }
    @Override public State statusState(){return rotating()&&isSpinning()?State.WORKING:enabled?State.BLOCKED:State.IDLE;}
    @Override public float statusProgress(){return capacity()>0?(float)energy()/capacity():0;}
    @Override protected void saveAdditional(ValueOutput out){
        super.saveAdditional(out);out.putInt("steam_reserve",steamReserve);out.putInt("stored_fe",energy());out.putString("operator",operator);out.putBoolean("enabled",enabled);out.putInt("last_generated",lastGenerated);
        out.putInt("excitation",excitation);out.putInt("field",field);out.putInt("generation_remainder",generationRemainder);out.putInt("rotor_heat",rotorHeat);out.putBoolean("thermal_trip",thermalTrip);
        if (kind() == Kind.STEAM_ENGINE) out.putInt("rpm_max", rpmMax);
    }
    @Override protected void loadAdditional(ValueInput in){
        super.loadAdditional(in);steamReserve=Math.clamp(in.getIntOr("steam_reserve",0),0,STEAM_RESERVE);inletPressureKpa=in.getIntOr("inlet_pressure",0);battery.set(Math.clamp(in.getIntOr("stored_fe",0),0,BUFFER));operator=in.getStringOr("operator","");
        enabled=in.getBooleanOr("enabled",true);lastGenerated=Math.clamp(in.getIntOr("last_generated",0),0,GENERATOR_MAX);paidTick=activePaidTick=Long.MIN_VALUE;
        excitation=Math.clamp(in.getIntOr("excitation",0),0,GeneratorModel.FIELD_START);
        field=Math.clamp(in.getIntOr("field",0),0,GeneratorModel.MAX_FIELD);
        generationRemainder=Math.clamp(in.getIntOr("generation_remainder",0),0,GeneratorModel.SCALE-1);
        rotorHeat=Math.clamp(in.getIntOr("rotor_heat",0),0,GeneratorModel.MAX_HEAT);
        thermalTrip=in.getBooleanOr("thermal_trip",false);
        rpmMax=Math.clamp(in.getIntOr("rpm_max",RPM_CEILING),RPM_FLOOR,RPM_CEILING);
        lastMotorDebit = lastSteamDebit = 0;
        lastSteamIntake = Long.MIN_VALUE;
        rpmThrottled = false;
    }
    @Override public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider lookups) {
        var tag = super.getUpdateTag(lookups);
        if (kind() == Kind.STEAM_ENGINE) tag.putInt("inlet_pressure", inletPressureKpa);
        return tag;
    }

}
