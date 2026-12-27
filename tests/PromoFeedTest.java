package io.dokubook.focus;
import java.util.Random;
public final class PromoFeedTest {
    public static void main(String[] args) throws Exception {
        if(!PromoFeed.validUrl("https://example.org/promotions.txt"))throw new AssertionError("HTTPS");
        if(PromoFeed.validUrl("http://example.org/test")||PromoFeed.validUrl("https://example.org/x?a=1")||
            PromoFeed.validUrl("https://user:pass@example.org/x")||PromoFeed.validUrl("https://example.org/x#frag"))
            throw new AssertionError("reject HTTP/query/credentials/fragment");
        PromoFeed.Ad ad=PromoFeed.choose("\ufeffid,text\r\nabc,\"کتاب, \"\"داستان\"\"\"\r\n",new Random(7));
        if(!ad.id.equals("abc")||!ad.text.equals("کتاب, \"داستان\""))throw new AssertionError("CSV");
        try{PromoFeed.choose("# comment\n\n",new Random());throw new AssertionError("empty feed");}
        catch(java.io.IOException expected){}
        System.out.println("PASS: feed URL validation, Persian text, empty-feed fallback");
    }
}
