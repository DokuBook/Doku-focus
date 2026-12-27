package io.dokubook.focus;
import java.util.Random;
public final class PromoFeedTest {
    public static void main(String[] args) throws Exception {
        if(!PromoFeed.validUrl("https://example.org/promotions.txt"))throw new AssertionError("HTTPS");
        if(PromoFeed.validUrl("http://example.org/test")||PromoFeed.validUrl("https://example.org/x?a=1")||
            PromoFeed.validUrl("https://user:pass@example.org/x")||PromoFeed.validUrl("https://example.org/x#frag"))
            throw new AssertionError("reject HTTP/query/credentials/fragment");
        String text=PromoFeed.choose("# comment\r\n\n دعوت به خواندن کتاب \r\n",new Random(7));
        if(!text.equals("دعوت به خواندن کتاب"))throw new AssertionError("line parser");
        try{PromoFeed.choose("# comment\n\n",new Random());throw new AssertionError("empty feed");}
        catch(java.io.IOException expected){}
        System.out.println("PASS: feed URL validation, Persian text, empty-feed fallback");
    }
}
