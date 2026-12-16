package com.fintrack.apiservice.common.ratelimit;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Objects;

@Component
public class ClientIpAddressResolver {

    private static final Logger log = LoggerFactory.getLogger(ClientIpAddressResolver.class);
    private static final String CLOUDFRONT_VIEWER_ADDRESS = "CloudFront-Viewer-Address";

    private final boolean trustCloudFrontViewerAddress;

    public ClientIpAddressResolver(@Value("${fintrack.http.trust-cloudfront-viewer-address:false}") boolean trustCloudFrontViewerAddress) {
        this.trustCloudFrontViewerAddress = trustCloudFrontViewerAddress;
    }

    public String resolve(HttpServletRequest request) {
        Objects.requireNonNull(request, "request must not be null");

        String remoteAddress = request.getRemoteAddr();

        if (!trustCloudFrontViewerAddress) {
            log.debug("Resolved client IP {} from remoteAddr (CloudFront header not trusted)", remoteAddress);
            return remoteAddress;
        }

        String viewerAddress = request.getHeader(CLOUDFRONT_VIEWER_ADDRESS);

        if (!StringUtils.hasText(viewerAddress)) {
            log.debug("Resolved client IP {} from remoteAddr ({} header absent)", remoteAddress, CLOUDFRONT_VIEWER_ADDRESS);
            return remoteAddress;
        }

        String clientIpAddress = extractIpAddress(viewerAddress.trim());

        if (clientIpAddress != null) {
            log.debug("Resolved client IP {} from {} header (remoteAddr={})",
                    clientIpAddress, CLOUDFRONT_VIEWER_ADDRESS, remoteAddress);
            return clientIpAddress;
        }

        log.debug("Resolved client IP {} from remoteAddr (malformed {} header={})",
                remoteAddress, CLOUDFRONT_VIEWER_ADDRESS, viewerAddress);
        return remoteAddress;
    }

    private String extractIpAddress(String viewerAddress) {
        if (viewerAddress.startsWith("[")) {
            int closingBracket = viewerAddress.indexOf(']');

            if (closingBracket <= 1 || closingBracket + 1 >= viewerAddress.length()
                    || viewerAddress.charAt(closingBracket + 1) != ':') {
                return null;
            }

            return isValidPort(viewerAddress.substring(closingBracket + 2))
                    ? viewerAddress.substring(1, closingBracket)
                    : null;
        }

        int portSeparator = viewerAddress.lastIndexOf(':');

        if (portSeparator <= 0 || viewerAddress.indexOf(':') != portSeparator) {
            return null;
        }

        return isValidPort(viewerAddress.substring(portSeparator + 1))
                ? viewerAddress.substring(0, portSeparator)
                : null;
    }

    private boolean isValidPort(String value) {
        try {
            int port = Integer.parseInt(value);
            return port >= 1 && port <= 65535;
        } catch (NumberFormatException exception) {
            return false;
        }
    }
}