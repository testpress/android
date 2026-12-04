package in.testpress.testpress.ui.utils;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class LiveClassesContentRedirect {
    private static final Pattern CONTENT_PATH = Pattern.compile("^/(events/live-classes|contents)/(\\d+)/?$");

    private LiveClassesContentRedirect() {
    }

    public static String getContentId(String url, String baseUrl, String whiteLabeledHostUrl) {
        URI uri = parseUri(url);
        if (uri == null || uri.getHost() == null || !isInstituteHost(uri.getHost(), baseUrl, whiteLabeledHostUrl)) {
            return null;
        }

        String scheme = uri.getScheme();
        if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) {
            return null;
        }

        Matcher matcher = CONTENT_PATH.matcher(uri.getPath() == null ? "" : uri.getPath());
        return matcher.matches() ? matcher.group(2) : null;
    }

    private static boolean isInstituteHost(String host, String baseUrl, String whiteLabeledHostUrl) {
        return host.equalsIgnoreCase(getHost(baseUrl)) || host.equalsIgnoreCase(getHost(whiteLabeledHostUrl));
    }

    private static String getHost(String url) {
        URI uri = parseUri(url);
        return uri == null ? null : uri.getHost();
    }

    private static URI parseUri(String url) {
        if (url == null) {
            return null;
        }
        try {
            return new URI(url);
        } catch (URISyntaxException e) {
            return null;
        }
    }
}
