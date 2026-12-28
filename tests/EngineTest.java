package io.dokubook.focus;

public final class EngineTest {
    private static int assertions;
    static void yes(boolean condition,String name) {
        assertions++; if(!condition)throw new AssertionError(name);
    }
    public static void main(String[] args) {
        long wall=1_000_000,elapsed=100_000;
        Engine.Rule rule=new Engine.Rule("test","Test",5000,120000,true,0,0,true);
        Engine.State s=new Engine.State();
        yes(rule.activeAt(0)&&rule.activeAt(1439),"all day");
        Engine.Rule daytime=new Engine.Rule("x","X",5000,120000,false,9*60,18*60,true);
        yes(!daytime.activeAt(539)&&daytime.activeAt(540)&&daytime.activeAt(1079)&&!daytime.activeAt(1080),"half-open daylight schedule");
        Engine.Rule overnight=new Engine.Rule("y","Y",5000,120000,false,22*60,6*60,true);
        yes(overnight.activeAt(0)&&overnight.activeAt(1320)&&overnight.activeAt(359)&&!overnight.activeAt(360)&&!overnight.activeAt(720),"overnight");
        Engine.Rule disabled=new Engine.Rule("z","Z",5000,120000,true,0,0,false);
        yes(!disabled.activeAt(500),"disabled");
        yes(!Engine.advance(rule,s,wall,elapsed,1,2000,true)&&s.usedMs==2000,"partial quota");
        yes(!Engine.advance(rule,s,wall+30000,elapsed+30000,1,30000,false)&&s.usedMs==2000,"background doesn't count");
        yes(Engine.advance(rule,s,wall+33000,elapsed+33000,1,3000,true)&&s.usedMs==5000,"accumulated quota exhausted");
        yes(s.remaining(wall+33000,elapsed+33000,1)==120000,"cooldown starts on exhaustion");
        yes(s.remaining(wall+8000000,elapsed+34000,1)==119000,"wall clock changes don't bypass cooldown in same boot");
        yes(!Engine.advance(rule,s,wall+34000,elapsed+34000,1,1000,true)&&s.usedMs==5000,"locked time doesn't count");
        yes(s.remaining(wall+93000,9000,2)==60000,"reboot fallback wall deadline");
        yes(Engine.normalize(s,wall+93000,9000,2)&&s.boot==2&&s.remaining(wall+1_000_000,10_000,2)==59000,"reanchor on new boot");
        yes(!Engine.advance(rule,s,wall+153000,69000,2,1000,true)&&s.usedMs==0&&!s.hasCooldown(),"expiry grants fresh quota without charging blocked delta");
        yes(!Engine.advance(rule,s,wall+154000,70000,2,1000,true)&&s.usedMs==1000,"new session consumes");
        Engine.State independent=new Engine.State();yes(independent.usedMs==0&&!independent.hasCooldown(),"independent app state");
        yes(!Engine.advance(daytime,independent,wall,elapsed,1,8000,false)&&independent.usedMs==0,"outside schedule unchanged");
        long m=Engine.MINUTE;
        Engine.Rule ig=new Engine.Rule("ig","Instagram",5*m,60*m,true,0,0,true);
        Engine.State partial=new Engine.State();
        Engine.advance(ig,partial,wall,elapsed,1,4*m,true);
        yes(partial.usedMs==4*m,"four minutes used");
        Engine.advance(ig,partial,wall+59*m,elapsed+59*m,1,0,false);
        yes(partial.usedMs==4*m,"59 minutes away leaves one minute");
        yes(!Engine.refillAfterBreak(ig,partial,wall+99*m,elapsed+60*m-1,1),"one ms short despite wall jump");
        Engine.advance(ig,partial,wall+60*m,elapsed+60*m,1,0,false);
        yes(partial.usedMs==0,"exactly one hour restores five");
        Engine.advance(ig,partial,wall,elapsed,1,4*m,true);
        Engine.advance(ig,partial,wall+40*m,elapsed+40*m,1,0,false);
        Engine.advance(ig,partial,wall+40*m+500,elapsed+40*m+500,1,500,true);
        Engine.advance(ig,partial,wall+61*m,elapsed+61*m,1,0,false);
        yes(partial.usedMs==4*m+500,"two short breaks do not combine");
        yes(Engine.advance(ig,partial,wall+62*m,elapsed+62*m,1,m,true),"full use locks");
        Engine.advance(ig,partial,wall+120*m,elapsed+120*m,1,0,false);
        yes(partial.remaining(wall+120*m,elapsed+120*m,1)==2*m,"blocked visit does not extend lock");
        Engine.State restart=new Engine.State();
        Engine.advance(ig,restart,wall,elapsed,1,4*m,true);
        Engine.refillAfterBreak(ig,restart,wall+30*m,1000,2);
        yes(restart.usedMs==4*m && restart.lastUseBoot==2,"reboot retains elapsed break");
        yes(Engine.refillAfterBreak(ig,restart,wall+30*m,1000+30*m,2)&&restart.usedMs==0,"break spans reboot");
        restart.usedMs=4*m;
        yes(Engine.refillAfterBreak(ig,restart,wall,elapsed,1)&&restart.usedMs==0,"legacy partial state");
        System.out.println("PASS: "+assertions+" engine assertions");
    }
}
