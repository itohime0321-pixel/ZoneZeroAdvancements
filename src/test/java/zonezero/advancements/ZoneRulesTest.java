package zonezero.advancements;

/** No Minecraft boot required; runs through Gradle check. */
public final class ZoneRulesTest {
    private static void eq(int actual,int expected) {
        if(actual!=expected) throw new AssertionError(actual+" != "+expected);
    }
    public static void main(String[] args) {
        eq(ZoneRules.zone(0,0),1);
        int[] boundaries={400,800,1200,1600,2000,2400,3001};
        for(int i=0;i<boundaries.length;i++) {
            eq(ZoneRules.zone(-boundaries[i],0),i+1);
            eq(ZoneRules.zone(0,boundaries[i]),i+1);
            eq(ZoneRules.zone(boundaries[i]+0.01,0),i==6?0:i+2);
        }
        eq(ZoneRules.zone(300,300),2);
        eq(ZoneRules.zone(-300,-300),2);
        eq(ZoneRules.zone(Double.NaN,0),0);
        eq(ZoneRules.mergeCounter(0,46),46);
        eq(ZoneRules.mergeCounter(20,93),93);
        eq(ZoneRules.mergeCounter(93,10),93);
        eq(ZoneRules.mergeCounter(100,100),100);
        eq(ZoneRules.mergeCounter(-1,-1),0);
        if (!ZoneRules.fakerHealth(2,20) || ZoneRules.fakerHealth(2.01F,20)
                || ZoneRules.fakerHealth(0,20) || ZoneRules.fakerHealth(1,0)
                || ZoneRules.fakerHealth(Float.NaN,20))
            throw new AssertionError("Faker health boundaries");
        var faker=new java.util.ArrayDeque<Long>();
        if (ZoneRules.addBurstKill(faker,0,3) || ZoneRules.addBurstKill(faker,100,3)
                || !ZoneRules.addBurstKill(faker,200,3))
            throw new AssertionError("Faker qualifying burst");
        faker.clear();
        if (ZoneRules.addBurstKill(faker,0,3) || ZoneRules.addBurstKill(faker,100,3)
                || ZoneRules.addBurstKill(faker,201,3)) throw new AssertionError("Faker expired burst");
        if (ZoneRules.fullMoonNight(12999) || !ZoneRules.fullMoonNight(13000)
                || !ZoneRules.fullMoonNight(22999) || ZoneRules.fullMoonNight(23000)
                || ZoneRules.fullMoonNight(24000+18000)
                || !ZoneRules.fullMoonNight(8*24000L+18000)) throw new AssertionError("full moon boundaries");
        var burst=new java.util.ArrayDeque<Long>();
        for (long t:new long[]{0,50,100,150}) if (ZoneRules.addBurstKill(burst,t)) throw new AssertionError("early burst");
        if (!ZoneRules.addBurstKill(burst,200)) throw new AssertionError("inclusive 200 tick burst");
        burst.clear();
        for (long t:new long[]{0,50,100,150,201}) if (ZoneRules.addBurstKill(burst,t)) throw new AssertionError("expired burst");
        if (!ZoneRules.addBurstKill(burst,220)) throw new AssertionError("rolling burst");
        if (!ZoneRules.newEffectDuration(0,6000) || !ZoneRules.newEffectDuration(1,6000)
                || ZoneRules.newEffectDuration(6000,6000) || ZoneRules.newEffectDuration(6000,0)
                || ZoneRules.newEffectDuration(-1,6000) || !ZoneRules.newEffectDuration(6000,-1))
            throw new AssertionError("new thrombosis effect or duration extension");
        if (!ZoneRules.confirmedHeadshot(true,true,true,true,true,true)) throw new AssertionError("headshot success");
        for (int i=0;i<6;i++) {
            boolean[] v={true,true,true,true,true,true};v[i]=false;
            if (ZoneRules.confirmedHeadshot(v[0],v[1],v[2],v[3],v[4],v[5])) throw new AssertionError("headshot false positive "+i);
        }
        if (!ZoneRules.confirmedRevive(true,false,true,true) || ZoneRules.confirmedRevive(false,false,true,true)
                || ZoneRules.confirmedRevive(true,true,true,true) || ZoneRules.confirmedRevive(true,false,false,true)
                || ZoneRules.confirmedRevive(true,false,true,false)) throw new AssertionError("revive success/failure");
        if (!ZoneRules.concreteBreak(true,true,true,true,true,false)) throw new AssertionError("successful empty-hand concrete break");
        for (int i=0;i<6;i++) {
            boolean[] v={true,true,true,true,true,false};
            v[i]=!v[i];
            if (ZoneRules.concreteBreak(v[0],v[1],v[2],v[3],v[4],v[5]))
                throw new AssertionError("concrete false positive "+i);
        }
        if (ZoneRules.longRangeArrow(29.999*29.999) || !ZoneRules.longRangeArrow(900)
                || !ZoneRules.longRangeArrow(2500) || ZoneRules.longRangeArrow(Double.NaN))
            throw new AssertionError("arrow distance boundary");
        long[] modes={-1,-1,-1};
        if (ZoneRules.noteTripleMode(modes,0,0) || ZoneRules.noteTripleMode(modes,0,20)
                || ZoneRules.noteTripleMode(modes,1,100) || !ZoneRules.noteTripleMode(modes,2,220))
            throw new AssertionError("three distinct mode inclusive window");
        modes=new long[]{-1,-1,-1};
        if (ZoneRules.noteTripleMode(modes,0,0) || ZoneRules.noteTripleMode(modes,1,100)
                || ZoneRules.noteTripleMode(modes,2,201) || ZoneRules.noteTripleMode(modes,2,1))
            throw new AssertionError("expired or backwards mode window");
        var phantoms=new java.util.ArrayDeque<Long>();
        for (int i=0;i<8;i++) if(ZoneRules.addWindowKill(phantoms,3750L*i,30_000L,9))
            throw new AssertionError("phantom count early");
        if(!ZoneRules.addWindowKill(phantoms,30_000L,30_000L,9))
            throw new AssertionError("phantom inclusive 30 seconds");
        phantoms.clear();
        for(int i=0;i<8;i++) ZoneRules.addWindowKill(phantoms,3750L*i,30_000L,9);
        if(ZoneRules.addWindowKill(phantoms,30_001L,30_000L,9))
            throw new AssertionError("expired phantom window");
        phantoms.clear();
        for(int i=0;i<8;i++) ZoneRules.addWindowKill(phantoms,20_000L+i,30_000L,9);
        if(ZoneRules.addWindowKill(phantoms,10_000L,30_000L,9))
            throw new AssertionError("clock rewind cannot combine windows");
        long afk=ZoneRules.DEFAULT_AFK_MILLIS,hour=3_600_000L;
        var activity=new ZoneRules.ActiveSession(1000L);
        long duration=0;
        for(long now=61_000L;now<=1000L+8*hour;now+=60_000L)
            duration=activity.update(now,now,afk);
        if(duration!=8*hour || ZoneRules.activeHoursExceeded(duration,8)
                || !ZoneRules.activeHoursExceeded(duration,4)
                || !ZoneRules.activeHoursExceeded(activity.update(1001L+8*hour,1001L+8*hour,afk),8))
            throw new AssertionError("continuous 4/8h strict boundaries");
        // Idle exactly at threshold and the first resumed operation restarts the streak.
        activity=new ZoneRules.ActiveSession(1000L);
        if(activity.update(1000L+afk-1,1000L,afk)!=afk-1
                || activity.update(1000L+afk,1000L,afk)!=0
                || activity.update(1001L+afk,1001L+afk,afk)!=0
                || activity.update(2001L+afk,1001L+afk,afk)!=1000L)
            throw new AssertionError("AFK threshold and resume");
        activity=new ZoneRules.ActiveSession(1000L);
        if(activity.update(1000L+afk+100,1000L+afk+100,afk)!=0)
            throw new AssertionError("unpolled inactivity gap");
        if(new ZoneRules.ActiveSession(50L).update(50L,50L,afk)!=0)
            throw new AssertionError("relogin starts from zero");
        long last=1_000_000L;
        if(ZoneRules.returnAfterFortnight(0,last+ZoneRules.FORTNIGHT_MILLIS+1)
                || ZoneRules.returnAfterFortnight(last,last-1)
                || ZoneRules.returnAfterFortnight(last,last+ZoneRules.FORTNIGHT_MILLIS)
                || !ZoneRules.returnAfterFortnight(last,last+ZoneRules.FORTNIGHT_MILLIS+1))
            throw new AssertionError("verified last logout and strict 14-day threshold");
        if (!ZoneRules.isC4Item("lrtactical:throwable","lrtactical:c4")
                || ZoneRules.isC4Item("lrtactical:throwable","lrtactical:m67")
                || ZoneRules.isC4Item("lrtactical:throwable","lrtactical:rgn")
                || ZoneRules.isC4Item("lrtactical:throwable","other:c4")
                || ZoneRules.isC4Item("minecraft:tnt","lrtactical:c4")
                || ZoneRules.isC4Item("lrtactical:throwable","")
                || ZoneRules.isC4Item("lrtactical:throwable",null)
                || ZoneRules.isC4Item(null,"lrtactical:c4"))
            throw new AssertionError("C4 item identity and false positives");
        System.out.println("PASS: exact LRTactical C4 subtype, no generic throwables or TNT.");
        if (ZoneRules.isThreeTwelve(java.time.Instant.parse("2026-12-04T19:11:59Z"))
                || !ZoneRules.isThreeTwelve(java.time.Instant.parse("2026-12-04T19:12:00Z"))
                || !ZoneRules.isThreeTwelve(java.time.Instant.parse("2026-12-04T19:12:59.999Z"))
                || ZoneRules.isThreeTwelve(java.time.Instant.parse("2026-12-04T19:13:00Z"))
                || ZoneRules.isThreeTwelve(java.time.Instant.parse("2026-12-05T07:12:00Z")))
            throw new AssertionError("3:12 Taipei AM only and minute boundaries");
        if (!ZoneRules.isRocketCategory("rpg") || ZoneRules.isRocketCategory("rifle")
                || ZoneRules.isRocketCategory("shotgun") || ZoneRules.isRocketCategory("sniper")
                || ZoneRules.isRocketCategory("smg") || ZoneRules.isRocketCategory("pistol")
                || ZoneRules.isRocketCategory("mg") || ZoneRules.isRocketCategory(null))
            throw new AssertionError("only the server-defined RPG weapon category");
        System.out.println("PASS: RPG weapon category only, even if other guns have explosive ammo.");
        System.out.println("PASS: real Taipei 03:12 AM, entire minute, independent of OS timezone.");
        System.out.println("PASS: phantom window, active-session AFK and exact offline return boundaries.");
        System.out.println("PASS: seven radial boundaries and historical counter merges and Faker boundaries, full moon nights and rolling bursts, confirmed headshots and completed rescues, empty-hand concrete breaks and arrow distance");
    }
}
