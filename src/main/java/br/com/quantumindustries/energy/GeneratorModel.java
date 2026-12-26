package br.com.quantumindustries.energy;

/** Gameplay calibration; QKS UM are not SI torque. Rates are milli-FE per tick. */
public final class GeneratorModel {
    public static final int SCALE=1000, FIELD_START=24, MAX_FIELD=24, MAX_HEAT=100, MAX_LOAD=40;
    private GeneratorModel(){}
    // Motor at 18 UM, 12 rad/s and 0.05 s costs at most 21.6 FE of work at this scale;
    // its prepaid 24 FE/t covers the work and losses. Generation has a lower conversion factor.
    public static final double MOTOR_FE_PER_WORK = 2.0, GENERATOR_FE_PER_WORK = 1.8;
    public static int workLimitedRate(int requestedMilliFe, double resistingWork) {
        if (!Double.isFinite(resistingWork) || resistingWork <= 0) return 0;
        return (int)Math.min(Math.max(0, requestedMilliFe), Math.floor(resistingWork * GENERATOR_FE_PER_WORK * SCALE));
    }
    public static int dynamoRate(double rpm){
        return (int)Math.round(1500*Math.clamp(Math.abs(rpm)/12.0,0,1));
    }
    public static int grossRate(double rpm){
        double speed=Math.abs(rpm);
        if(speed<12||speed>=90)return 0;
        double gross=speed<50?9*(speed-12)/38: speed<=60?9:9*(90-speed)/30;
        return (int)Math.round(gross*SCALE);
    }
    public static int netRate(double rpm){return Math.max(0,grossRate(rpm)-SCALE);}
    /** The regulator brakes the rotor harder as it speeds up, so the shaft settles near the best range by itself. */
    public static int load(boolean energized,int buffer,int capacity,double rpm){
        if(!energized)return 0;
        double speed=Math.abs(rpm),brake=Math.max(0,speed-60);
        // A full reserve leaves only the field to pay, but the rotor still must not run away and overheat.
        if(buffer>=capacity)return (int)Math.clamp(Math.round(4*brake),2,MAX_LOAD);
        return (int)Math.clamp(Math.round(2+Math.max(0,speed-44)+3*brake),2,MAX_LOAD);
    }
    public static int heat(int previous,double rpm){
        return Math.clamp(previous+(Math.abs(rpm)>65?2:-1),0,MAX_HEAT);
    }
}
