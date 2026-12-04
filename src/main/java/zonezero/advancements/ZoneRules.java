package zonezero.advancements;

/** Pure rules shared by tracking and test code. No mutation of the host's gameplay. */
public final class ZoneRules {
    private ZoneRules() {}
    public static final int[] DEATHS = {1,10,30,50,75,100,150,200,250,300,350,400,450,486,500,550,600,650,700,750,800,850,900,950,1000};
    public static final int[] GENETICS = {1,10,20,30,40,46};
    public static final int[] GUNS = {1,10,20,30,40,50,60,70,80,90,93};
    public static final int[] ECONOMY = {1,100,500,1000,5000,10000,50000,100000};
    private static final int[] RADII = {400,800,1200,1600,2000,2400,3001};

    // Return zero outside the seven player-visible rings, including invalid positions.
    public static int zone(double x, double z) {
        if (!Double.isFinite(x) || !Double.isFinite(z)) return 0;
        double d2 = x*x + z*z;
        for (int i=0;i<RADII.length;i++) {
            double r = RADII[i];
            if (d2 <= r*r) return i+1;
        }
        return 0;
    }
    /** Vanilla full moon (phase 0) and night time; no client clock needed. */
    public static boolean fullMoonNight(long dayTime) {
        long day=Math.floorDiv(dayTime,24000L);
        long time=Math.floorMod(dayTime,24000L);
        return Math.floorMod(day,8L)==0 && time>=13000 && time<23000;
    }
    /** Five confirmed kills within a rolling ten-second game-tick window. */
    public static boolean addBurstKill(java.util.ArrayDeque<Long> kills,long now) {
        return addBurstKill(kills,now,5);
    }
    /** Rolling ten-second window, shared by both confirmed-kill achievements. */
    public static boolean addBurstKill(java.util.ArrayDeque<Long> kills,long now,int required) {
        if (!kills.isEmpty() && now<kills.peekLast()) kills.clear();
        while (!kills.isEmpty() && now-kills.peekFirst()>200) kills.removeFirst();
        kills.addLast(now);
        return kills.size()>=required;
    }
    /** Three separate modes, each with a different final kill, within ten seconds. */
    public static boolean noteTripleMode(long[] modes,int mode,long tick) {
        if (modes.length!=3 || mode<0 || mode>=3 || tick<0) return false;
        for (long t:modes) if (t>tick) {java.util.Arrays.fill(modes,-1);break;}
        modes[mode]=tick;
        for (long t:modes) if(t<0 || tick-t>200) return false;
        return true;
    }
    public static final long DEFAULT_AFK_MILLIS=5*60_000L;
    public static final long FORTNIGHT_MILLIS=14L*24*60*60_000L;
    /** Nine personally attributed phantom kills in a rolling real-time 30-second window. */
    public static boolean addWindowKill(java.util.ArrayDeque<Long> kills,long now,long window,int required) {
        if (window<0 || required<=0) return false;
        if (!kills.isEmpty() && now<kills.peekLast()) kills.clear();
        while (!kills.isEmpty() && now-kills.peekFirst()>window) kills.removeFirst();
        kills.addLast(now);
        return kills.size()>=required;
    }
    public static boolean activeHoursExceeded(long millis,int hours) {
        return millis>hours*60L*60_000L;
    }
    public static boolean returnAfterFortnight(long lastLogout,long now) {
        return lastLogout>0 && now>lastLogout && now-lastLogout>FORTNIGHT_MILLIS;
    }
    /** Uses the vanilla monotonic last-action clock, not movement from server physics.
        An inactivity gap resets even if the next check observes a resumed action. */
    public static final class ActiveSession {
        private long start,lastAction;
        private boolean idle;
        public ActiveSession(long login) { start=lastAction=login; }
        public long update(long now,long input,long timeout) {
            if (timeout<=0) throw new IllegalArgumentException("AFK timeout");
            if (now<lastAction) {
                start=lastAction=now;idle=false;
                return 0;
            }
            long action=Math.min(now,Math.max(lastAction,input));
            if (action>lastAction) {
                if (idle || action-lastAction>=timeout) start=action;
                lastAction=action;
            }
            if (now-lastAction>=timeout) {
                idle=true;
                return 0;
            }
            idle=false;
            return Math.max(0,now-start);
        }
    }
    public static boolean newEffectDuration(int before,int after) {
        return before!=-1 && (after==-1 || (after>0 && after>before));
    }
    public static boolean confirmedHeadshot(boolean server,boolean headshot,boolean killed,
                                                boolean attacker,boolean sameDamage,boolean sameTick) {
        return server && headshot && killed && attacker && sameDamage && sameTick;
    }
    public static boolean confirmedRevive(boolean wasDowned,boolean stillDowned,boolean alive,boolean validRescuer) {
        return wasDowned && !stillDowned && alive && validRescuer;
    }
    public static boolean concreteBreak(boolean survival,boolean emptyMain,boolean emptyOff,boolean concrete,
                                        boolean removed,boolean stillConcrete) {
        return survival && emptyMain && emptyOff && concrete && removed && !stillConcrete;
    }
    public static boolean longRangeArrow(double distanceSquared) {
        return Double.isFinite(distanceSquared) && distanceSquared >= 30.0*30.0;
    }
    public static int mergeCounter(int saved,int verified) {
        return Math.max(0,Math.max(saved,verified));
    }
    private static final java.time.ZoneId TAIPEI=java.time.ZoneId.of("Asia/Taipei");
    /** Real Taiwanese clock, not Minecraft day time or the server's OS timezone. */
    public static boolean isThreeTwelve(java.time.Instant instant) {
        var time=instant.atZone(TAIPEI);
        return time.getHour()==3 && time.getMinute()==12;
    }
    public static final String C4_PROJECTILE="lrtactical:sticky_grenade_entity";
    /** Exact item and subtype; no names, damage amounts or radius heuristics. */
    public static boolean isRocketCategory(Object type) { return "rpg".equals(type); }
    public static boolean isC4Item(String item,String throwableId) {
        return "lrtactical:throwable".equals(item) && "lrtactical:c4".equals(throwableId);
    }
    public static boolean fakerHealth(float health,float max) {
        return Float.isFinite(health) && Float.isFinite(max) && max>0 && health>0 && health<=max*0.10F;
    }
}
