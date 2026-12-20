package com.example.bannerimages.image;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.URL;
import java.time.Duration;
import java.util.Locale;

/**
 * Downloads a URL into memory with limits. Blocking: call from a worker thread, never the server thread.
 * No Minecraft classes are used here.
 */
public final class ImageDownloader {
    private static final int MAX_REDIRECTS = 5;
    private static final int CONNECT_TIMEOUT_MS = 10_000;
    private static final int READ_TIMEOUT_MS = 20_000;
    private static final long BODY_DEADLINE_NANOS = Duration.ofSeconds(30).toNanos();
    private static final String USER_AGENT = "Mozilla/5.0 (compatible; BannerImagesMod/1.0)";

    private ImageDownloader() {}

    public static byte[] download(String url, long maxBytes, boolean allowPrivateAddresses) throws ImageException {
        URI uri = parse(url);

        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            checkUri(uri, allowPrivateAddresses);
            HttpURLConnection conn = null;
            try {
                URL target = uri.toURL();
                conn = (HttpURLConnection) target.openConnection();
                conn.setInstanceFollowRedirects(false); // redirects are followed by hand so each hop is checked
                conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
                conn.setReadTimeout(READ_TIMEOUT_MS);
                conn.setRequestProperty("User-Agent", USER_AGENT);
                conn.setRequestProperty("Accept", "image/*,*/*;q=0.8");

                int status = conn.getResponseCode();
                if (status >= 300 && status < 400) {
                    String location = conn.getHeaderField("Location");
                    if (location == null) throw new ImageException("The link redirected nowhere.");
                    try {
                        uri = uri.resolve(location);
                    } catch (IllegalArgumentException e) {
                        throw new ImageException("The link redirected to an invalid address.");
                    }
                    continue;
                }
                if (status != 200) {
                    throw new ImageException("The server answered HTTP " + status + " for that link.");
                }
                long declared = conn.getContentLengthLong();
                if (declared > maxBytes) {
                    throw new ImageException("That file is too big (limit " + describe(maxBytes) + ").");
                }
                try (InputStream body = conn.getInputStream()) {
                    return readLimited(body, maxBytes);
                }
            } catch (MalformedURLException | IllegalArgumentException e) {
                throw new ImageException("That doesn't look like a valid link.");
            } catch (IOException e) {
                throw new ImageException("Could not download from that link.", e);
            } finally {
                if (conn != null) conn.disconnect();
            }
        }
        throw new ImageException("Too many redirects.");
    }

    private static byte[] readLimited(InputStream in, long maxBytes) throws IOException, ImageException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[16 * 1024];
        long deadline = System.nanoTime() + BODY_DEADLINE_NANOS;
        int n;
        while ((n = in.read(buf)) != -1) {
            if (out.size() + n > maxBytes) {
                throw new ImageException("That file is too big (limit " + describe(maxBytes) + ").");
            }
            out.write(buf, 0, n);
            if (System.nanoTime() > deadline) throw new ImageException("The download took too long.");
        }
        return out.toByteArray();
    }

    private static String describe(long bytes) {
        return bytes >= 1024 * 1024 ? (bytes / 1024 / 1024) + " MB" : (bytes / 1024) + " KB";
    }

    static URI parse(String url) throws ImageException {
        try {
            URI uri = new URI(url.trim());
            checkScheme(uri);
            return uri;
        } catch (java.net.URISyntaxException e) {
            throw new ImageException("That doesn't look like a valid link.");
        }
    }

    private static void checkScheme(URI uri) throws ImageException {
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("http") && !scheme.equals("https")) {
            throw new ImageException("Only http:// and https:// links are allowed.");
        }
        if (uri.getHost() == null || uri.getHost().isEmpty()) {
            throw new ImageException("That link has no host name.");
        }
        if (uri.getUserInfo() != null) {
            throw new ImageException("Links with a username or password aren't allowed.");
        }
    }

    private static void checkUri(URI uri, boolean allowPrivate) throws ImageException {
        checkScheme(uri);
        checkHost(uri.getHost(), allowPrivate);
    }

    /**
     * Refuses hosts that resolve to internal addresses, so a player can't use the server to poke
     * at its own network (localhost, LAN, cloud metadata endpoints).
     */
    static void checkHost(String host, boolean allowPrivate) throws ImageException {
        if (allowPrivate) return;
        InetAddress[] addresses;
        try {
            addresses = InetAddress.getAllByName(host);
        } catch (UnknownHostException e) {
            throw new ImageException("Couldn't find that website.");
        }
        for (InetAddress a : addresses) {
            if (!isPublic(a)) throw new ImageException("That link points to a private address, which isn't allowed.");
        }
    }

    static boolean isPublic(InetAddress a) {
        if (a.isAnyLocalAddress() || a.isLoopbackAddress() || a.isLinkLocalAddress()
                || a.isSiteLocalAddress() || a.isMulticastAddress()) {
            return false;
        }
        byte[] b = a.getAddress();
        if (b.length == 4) {
            int b0 = b[0] & 0xff;
            int b1 = b[1] & 0xff;
            if (b0 == 0) return false;                         // 0.0.0.0/8
            if (b0 == 100 && b1 >= 64 && b1 <= 127) return false; // 100.64.0.0/10 carrier-grade NAT
            if (b0 == 192 && b1 == 0 && (b[2] & 0xff) == 0) return false; // 192.0.0.0/24
            if (b0 >= 240) return false;                       // reserved + broadcast
        } else if (b.length == 16) {
            if ((b[0] & 0xfe) == 0xfc) return false;           // fc00::/7 unique local
        }
        return true;
    }
}
