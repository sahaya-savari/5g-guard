package com.guard5g.net;

import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import java.net.Inet4Address;
import java.net.Inet6Address;

/** Passive inspection of Android active internet transport and validation properties. */
public final class NetworkIntelligence {
    public record TransportState(
            boolean hasActiveNetwork,
            String activeTransport,
            boolean internetCapability,
            boolean validated,
            boolean captivePortal,
            boolean metered,
            boolean vpnDetected,
            boolean ipv4Available,
            boolean ipv6Available,
            boolean dnsAvailable,
            String privateDnsStatus
    ) {
        public String conciseSummary() {
            if (!hasActiveNetwork) return "No active internet network";
            String state = captivePortal ? "Sign-in required (captive portal)"
                    : !internetCapability ? "No internet capability reported"
                    : validated ? "Validated" : "Not validated by Android";
            return activeTransport + " - " + state + (metered ? " - Metered" : " - Unmetered");
        }
    }

    private NetworkIntelligence() { }

    public static TransportState inspect(ConnectivityManager cm) {
        if (cm == null) return classify(false, false, false, false, false, false, false, false, false, false, false, "Unavailable");
        try {
            Network active = cm.getActiveNetwork();
            if (active == null) return classify(false, false, false, false, false, false, false, false, false, false, false, "Unavailable");
            NetworkCapabilities caps = cm.getNetworkCapabilities(active);
            LinkProperties props = cm.getLinkProperties(active);
            if (caps == null) return classify(false, false, false, false, false, false, false, false, false, false, false, "Unavailable");
            boolean wifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
            boolean cellular = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR);
            boolean ethernet = caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET);
            boolean vpn = caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN);
            boolean internet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
            boolean validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
            boolean captive = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL);
            boolean metered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED);
            boolean hasV4 = false, hasV6 = false, hasDns = false;
            String privateDns = "Automatic / default";
            if (props != null) {
                for (LinkAddress addr : props.getLinkAddresses()) {
                    if (addr.getAddress() instanceof Inet4Address) hasV4 = true;
                    if (addr.getAddress() instanceof Inet6Address) hasV6 = true;
                }
                hasDns = !props.getDnsServers().isEmpty();
                if (props.isPrivateDnsActive()) {
                    String host = props.getPrivateDnsServerName();
                    privateDns = host != null && !host.isBlank() ? "Active (" + host + ")" : "Active (opportunistic)";
                } else {
                    privateDns = "Off";
                }
            }
            return classify(true, wifi, cellular, ethernet, vpn, internet, validated, captive, metered,
                    hasV4, hasV6, hasDns, privateDns);
        } catch (RuntimeException err) {
            return classify(false, false, false, false, false, false, false, false, false, false, false, false, "Unavailable");
        }
    }

    public static TransportState classify(boolean hasActive, boolean wifi, boolean cellular, boolean ethernet,
                                          boolean vpn, boolean internet, boolean validated, boolean captive,
                                          boolean metered, boolean hasV4, boolean hasV6, String privateDns) {
        return classify(hasActive, wifi, cellular, ethernet, vpn, internet, validated, captive, metered,
                hasV4, hasV6, true, privateDns);
    }

    public static TransportState classify(boolean hasActive, boolean wifi, boolean cellular, boolean ethernet,
                                          boolean vpn, boolean internet, boolean validated, boolean captive,
                                          boolean metered, boolean hasV4, boolean hasV6, boolean hasDns, String privateDns) {
        if (!hasActive) {
            return new TransportState(false, "Offline", false, false, false, true, false, false, false, false, "Unavailable");
        }
        String transport;
        if (wifi && vpn) transport = "Wi-Fi (via VPN)";
        else if (cellular && vpn) transport = "Cellular (via VPN)";
        else if (ethernet && vpn) transport = "Ethernet (via VPN)";
        else if (wifi) transport = "Wi-Fi";
        else if (cellular) transport = "Cellular";
        else if (ethernet) transport = "Ethernet";
        else if (vpn) transport = "VPN";
        else transport = "Other network";
        return new TransportState(true, transport, internet, validated, captive, metered, vpn,
                hasV4, hasV6, hasDns, privateDns == null ? "Unavailable" : privateDns);
    }
}
