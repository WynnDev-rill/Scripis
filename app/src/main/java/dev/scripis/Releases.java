package dev.scripis;

import java.io.IOException;
import java.net.URI;
import javax.net.ssl.HttpsURLConnection;

final class Releases {
    static final String PAGE = "https://github.com/WynnDev-rill/Scripis/releases";

    static String latest(String page) throws IOException {
        var connection = (HttpsURLConnection) URI.create(page + "/latest").toURL().openConnection();
        try {
            connection.setInstanceFollowRedirects(false);
            connection.setUseCaches(false);
            connection.setConnectTimeout(8000);
            connection.setReadTimeout(8000);
            connection.setRequestProperty("User-Agent", "Scripis-Android");
            int code = connection.getResponseCode();
            if (code < 300 || code >= 400) throw new IOException("GitHub HTTP " + code);
            return parse(page, connection.getHeaderField("Location"));
        } finally {
            connection.disconnect();
        }
    }

    static String parse(String page, String location) throws IOException {
        if (location == null) throw new IOException("Missing release location");
        String target = URI.create(page + "/latest").resolve(location).toString();
        if (target.equalsIgnoreCase(page)) return null;
        String prefix = page + "/tag/";
        if (!target.regionMatches(true, 0, prefix, 0, prefix.length())) throw new IOException("Unexpected location");
        String tag = target.substring(prefix.length());
        if (!tag.matches("v?[0-9]{1,9}\\.[0-9]{1,9}\\.[0-9]{1,9}")) throw new IOException("Unknown tag");
        return tag;
    }

    static boolean newer(String tag, String installed) {
        String[] parts = tag.replaceFirst("^v", "").split("\\.");
        String[] current = installed.split("\\.");
        for (int index = 0; index < 3; index++) {
            int diff = Integer.compare(Integer.parseInt(parts[index]), Integer.parseInt(current[index]));
            if (diff != 0) return diff > 0;
        }
        return false;
    }
}
