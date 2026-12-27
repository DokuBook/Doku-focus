package io.dokubook.focus;
import java.io.*;
import java.nio.file.*;
public class RotationTest {
 public static void main(String[] args) throws Exception {
    int index=0;
    for(int i=1;i<=100;i++){
        index=PromoFeed.nextSlot(index);
        if((index==0)!=(i%10==0))throw new AssertionError(i);
    }
    String raw=Files.readString(Path.of("app/src/main/res/raw/ads.csv"));
    if(PromoFeed.parse(raw).isEmpty())throw new AssertionError();
    String cache=PromoFeed.validated("id,text\nold,a\nkept,b");
    cache=PromoFeed.validated("id,text\nnew,x\nkept,y");
    for(String invalid:new String[]{"","<html>error</html>","id,text","id,text\nx,"+"x".repeat(401),"id,text\nx,\ufffd","id,text\na,t\na,y","id,text\n=BAD,x","id,text\nb,a,y"}){
        try{cache=PromoFeed.validated(invalid);throw new AssertionError();}
        catch(IOException expected){}
    }
    if(!cache.equals("id,text\nnew,x\nkept,y"))throw new AssertionError();
    System.out.println("PASS: 100 slots, bundled ads, replacement and rejected feeds");
 }
}
