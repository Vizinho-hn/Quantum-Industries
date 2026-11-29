package br.com.quantumindustries.assay;

/** Pure apparatus timeline (100 ticks = 5s) with strict 3-phase lift -> horiz -> settle clearance. */
public record AssayMotion(AssayCatalog.Method method,float ticks) {
    public static float ramp(float t,float a,float b){return Math.clamp((t-a)/(b-a),0f,1f);}
    public static float smooth(float t){return t*t*(3-2*t);}
    public float deployed(){return method==null?0:smooth(ramp(ticks,0,18))*(1-smooth(ramp(ticks,84,100)));}
    /** Phase 1 (t=0..7) & Phase 6 (t=94..100): Pure vertical lift out of / into center glass dish (y=16.25 <-> 19.35). */
    private float lift(){return method==null?0:smooth(ramp(ticks,0,7))*(1-smooth(ramp(ticks,94,100)));}
    /** Phase 2 (t=7..15) & Phase 5 (t=87..94): Pure horizontal travel while sample is elevated above all glass rims. */
    public float horiz(){return method==null?0:smooth(ramp(ticks,7,15))*(1-smooth(ramp(ticks,87,94)));}
    /** Phase 3 (t=15..21) & Phase 4 (t=82..87): Pure vertical descent onto / lift off target station. */
    private float settled(){return method==null?0:smooth(ramp(ticks,15,21))*(1-smooth(ramp(ticks,82,87)));}
    public float working(){return method==null?0:ramp(ticks,20,80);}
    public float pressure(){return method==AssayCatalog.Method.MECHANICAL?smooth(ramp(ticks,21,72))*(1-smooth(ramp(ticks,82,90))):0;}
    /** Permanent strain begins only once the ram reaches the undeformed sample (pressure >= 0.8). */
    public float deformation(){return method==AssayCatalog.Method.MECHANICAL?Math.clamp((smooth(ramp(ticks,21,72))-.8f)/.2f,0f,1f):0;}
    public float trayX(){
        if(method==null||method==AssayCatalog.Method.INSPECTION)return 0;
        float h=horiz();
        return switch(method){
            case MECHANICAL->-8f*h;
            case HEATING->7.3f*h;
            case REACTION->9f*h;
            default->0;
        };
    }
    public float trayZ(){
        if(method==null)return 0;
        float h=horiz();
        if(method==AssayCatalog.Method.HEATING){
            // Move right in X first, then curve into the open front firebox door (-Z -> +Z) so it never clips the side wall.
            float zCurve=smooth(ramp(h,0.35f,1.0f));
            return 3.55f*zCurve;
        }
        return method==AssayCatalog.Method.REACTION?-4f*h:0;
    }
    public float trayY(){
        if(method==null||method==AssayCatalog.Method.INSPECTION)return 0;
        float l=lift(),h=horiz(),s=settled();
        float arc=4f*h*(1f-h);
        return switch(method){
            // Lifts to +3.1 (y=19.35, well above y=17.35 dish rim), arcs to +4.1, then lowers vertically to 0 (y=16.25 platen).
            case MECHANICAL->l*(3.1f*(1f-s)+1.0f*arc);
            // Lifts to +3.1 (y=19.35), arcs to +3.6, then settles vertically to +2.6 (y=18.85 furnace grate).
            case HEATING->l*(3.1f*(1f-s)+2.6f*s+0.5f*arc);
            // Lifts to +3.1 at dish, climbs with h to +5.1 (y=21.35, above y=20.35 glass vessel rim), then lowers vertically into liquid at +1.15 (y=17.4).
            case REACTION->l*((3.1f+2.0f*h)*(1f-s)+1.15f*s+0.8f*arc);
            default->0;
        };
    }
    public float bellows(){
        if(method!=AssayCatalog.Method.HEATING)return 0;
        double phase=(ticks-18)*Math.PI/11.0;
        float wave=(float)(.5+.5*Math.sin(phase-.35*Math.sin(phase)));
        return wave*deployed();
    }
    public String phase(){return method==null?"ready":ticks<20?"preparing":ticks<80?"working":ticks<88?"observing":"returning";}
}
