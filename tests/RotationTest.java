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
    String raw=Files.readString(Path.of("app/src/main/res/raw/promotions.txt"));
    if(PromoFeed.validated(raw).split("\n").length!=5)throw new AssertionError();
    String cache=PromoFeed.validated("old\nkept");
    cache=PromoFeed.validated("new\nkept");
    for(String invalid:new String[]{"","<html>error</html>","# only","x".repeat(401),"\ufffd"}){
        try{cache=PromoFeed.validated(invalid);throw new AssertionError();}
        catch(IOException expected){}
    }
    if(!cache.equals("new\nkept"))throw new AssertionError();
    System.out.println("PASS: 100 slots, 5 local messages, replacement and rejected feeds");
 }
}
