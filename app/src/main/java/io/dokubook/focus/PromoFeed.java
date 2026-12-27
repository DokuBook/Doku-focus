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
        c.setRequestProperty("Accept","text/plain");
        c.setRequestProperty("User-Agent","DokuFocus/0.2");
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
    static String validated(String body) throws IOException {
        if(body.indexOf('\ufffd')>=0 || body.indexOf('<')>=0 || body.indexOf('>')>=0
            || body.indexOf(0)>=0 || body.getBytes(StandardCharsets.UTF_8).length>65536)
            throw new IOException("Malformed feed");
        Set<String> rows=new LinkedHashSet<>();
        for(String line:body.replace("\ufeff","").split("\\r?\\n")){
            String s=line.trim();
            if(s.isEmpty()||s.startsWith("#"))continue;
            if(s.length()>400)throw new IOException("Line too long");
            rows.add(s);
        }
        if(rows.isEmpty())throw new IOException("Empty feed");
        return String.join("\n",rows);
    }
    static String choose(String body,Random random) throws IOException {
        String[] rows=validated(body).split("\n");
        return rows[random.nextInt(rows.length)];
    }
}
