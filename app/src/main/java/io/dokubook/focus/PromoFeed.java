package io.dokubook.focus;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** One auditable HTTPS GET only, no identifiers, cookies, analytics or ad SDK.
 * Redirects are rejected. Plain text, bounded size; no HTML/JS execution. */
final class PromoFeed {
    static boolean validUrl(String value) {
        try {
            URI u=new URI(value);
            return "https".equalsIgnoreCase(u.getScheme()) && u.getHost()!=null &&
                u.getUserInfo()==null && u.getFragment()==null && u.getRawQuery()==null;
        } catch (Exception e) { return false; }
    }
    static int nextSlot(int prior){return (prior+1)%10;}
    static String fetch(String value) throws IOException {
        if (!validUrl(value)) throw new IOException("HTTPS URL required (no query or credentials)");
        HttpURLConnection c=(HttpURLConnection)new URL(value).openConnection();
        c.setRequestMethod("GET");
        c.setInstanceFollowRedirects(false);
        c.setConnectTimeout(3500);
        c.setReadTimeout(3500);
        c.setUseCaches(false);
        c.setRequestProperty("Accept","text/plain, text/csv");
        c.setRequestProperty("User-Agent","DokuFocus/0.3.1");
        c.setRequestProperty("Cookie","");
        try {
            if(c.getResponseCode()!=200) throw new IOException("Feed status");
            if(c.getContentLengthLong()>65536) throw new IOException("Feed too large");
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            try(InputStream in=c.getInputStream()) {
                byte[] b=new byte[4096]; int n;
                while((n=in.read(b))!=-1) {
                    if(out.size()+n>65536) throw new IOException("Feed too large");
                    out.write(b,0,n);
                }
            }
            return validated(out.toString(StandardCharsets.UTF_8.name()));
        } finally { c.disconnect(); }
    }
    static final class Ad {
        final String id,text;
        Ad(String id,String text){ this.id=id;this.text=text; }
    }
    // One record per line. IDs use a restricted alphabet. Quoted text supports commas and double quotes.
    static List<Ad> parse(String body) throws IOException {
        if(body.getBytes(StandardCharsets.UTF_8).length>65536 || body.indexOf('\ufffd')>=0 ||
            body.indexOf(0)>=0)throw new IOException("Malformed feed");
        String[] lines=body.replaceFirst("^\ufeff","").split("\\r?\\n");
        if(lines.length==0 || !lines[0].equals("id,text"))throw new IOException("Header");
        List<Ad> ads=new ArrayList<>();
        Set<String> seen=new HashSet<>();
        for(int i=1;i<lines.length;i++){
            String line=lines[i].trim();
            if(line.isEmpty())continue;
            int comma=line.indexOf(',');
            if(comma<1)throw new IOException("Row");
            String id=line.substring(0,comma), text=line.substring(comma+1).trim();
            if(!id.matches("[A-Za-z0-9][A-Za-z0-9_-]{0,63}")||!seen.add(id))throw new IOException("ID");
            if(text.startsWith("\"")&&text.endsWith("\"")&&text.length()>=2){
                text=text.substring(1,text.length()-1);
                if(text.replace("\"\"","").contains("\""))throw new IOException("Quotes");
                text=text.replace("\"\"","\"").trim();
            }else if(text.contains(",")||text.contains("\""))throw new IOException("Fields");
            if(text.isEmpty()||text.length()>400||text.contains("<")||text.contains(">")||text.contains("\r"))
                throw new IOException("Text");
            ads.add(new Ad(id,text));
        }
        if(ads.isEmpty())throw new IOException("Empty feed");
        return ads;
    }
    static String validated(String body)throws IOException {parse(body);return body;}
    static Ad choose(String body,Random random)throws IOException{
        List<Ad> ads=parse(body);return ads.get(random.nextInt(ads.size()));
    }
}
