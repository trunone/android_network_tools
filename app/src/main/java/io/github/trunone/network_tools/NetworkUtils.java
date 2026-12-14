package io.github.trunone.network_tools;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.RouteInfo;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

public class NetworkUtils {

    private static final boolean NATIVE_AVAILABLE;

    static {
        boolean available;
        try {
            System.loadLibrary("networktools");
            available = true;
        } catch (UnsatisfiedLinkError e) {
            available = false;
        }
        NATIVE_AVAILABLE = available;
    }

    private static native String nativeUdpTraceroute(String host, int maxHops,
                                                     int timeoutMs, long networkHandle);

    private static native String nativeIperfClient(String host, int port, int duration,
                                                   int streams, boolean reverse,
                                                   boolean udp);

    private static final String INVALID_HOST =
            "Invalid host. Only letters, digits, dots, hyphens, and colons are allowed, and it must not start with a hyphen.";

    public static String ping(String host) {
        return ping(host, 4, 1);
    }

    public static String ping(String host, int count, int timeout) {
        if (host == null || host.trim().isEmpty()) {
            return "Please enter a host.";
        }
        String cleanHost = host.trim();
        if (!isValidHost(cleanHost)) {
            return INVALID_HOST;
        }
        if (count < 1 || count > 20) {
            return "Invalid count. Must be between 1 and 20.";
        }
        if (timeout < 1 || timeout > 10) {
            return "Invalid timeout. Must be between 1 and 10 seconds.";
        }
        long processTimeout = 5L + (long) count * timeout;
        return executeCommand(processTimeout,
                "ping", "-c", String.valueOf(count), "-W", String.valueOf(timeout), cleanHost);
    }

    public static String traceroute(String host) {
        return traceroute(host, 30, 1);
    }

    public static String traceroute(String host, int maxHops, int timeout) {
        if (host == null || host.trim().isEmpty()) {
            return "Please enter a host.";
        }
        String cleanHost = host.trim();
        if (!isValidHost(cleanHost)) {
            return INVALID_HOST;
        }
        if (maxHops < 1 || maxHops > 30) {
            return "Invalid max hops. Must be between 1 and 30.";
        }
        if (timeout < 1 || timeout > 5) {
            return "Invalid timeout. Must be between 1 and 5 seconds.";
        }
        StringBuilder result = new StringBuilder();
        result.append("Traceroute to ").append(cleanHost).append("\n");

        for (int ttl = 1; ttl <= maxHops; ttl++) {
            if (Thread.currentThread().isInterrupted()) {
                result.append("Trace stopped.\n");
                break;
            }
            String output = executeCommand(timeout + 2L,
                    "ping", "-c", "1", "-t", String.valueOf(ttl),
                    "-W", String.valueOf(timeout), cleanHost);

            boolean replied = output.contains("bytes from");
            boolean timeToLiveExceeded = output.contains("From ");

            if (replied && !timeToLiveExceeded) {
                result.append(ttl).append("\t").append(parseIpFromPingOutput(output)).append("\n");
                result.append("Destination reached.\n");
                break;
            }
            if (replied || timeToLiveExceeded) {
                result.append(ttl).append("\t").append(parseIpFromPingOutput(output)).append("\n");
            } else {
                result.append(ttl).append("\t*\n");
            }
        }
        return result.toString();
    }

    public static String tracerouteUdp(String host, int maxHops, int timeoutSeconds) {
        return tracerouteUdp(host, maxHops, timeoutSeconds, 0L);
    }

    public static String tracerouteUdp(String host, int maxHops, int timeoutSeconds,
                                       long networkHandle) {
        if (host == null || host.trim().isEmpty()) {
            return "Please enter a host.";
        }
        String cleanHost = host.trim();
        if (!isValidHost(cleanHost)) {
            return INVALID_HOST;
        }
        if (maxHops < 1 || maxHops > 30) {
            return "Invalid max hops. Must be between 1 and 30.";
        }
        if (timeoutSeconds < 1 || timeoutSeconds > 5) {
            return "Invalid timeout. Must be between 1 and 5 seconds.";
        }
        if (!NATIVE_AVAILABLE) {
            return "UDP traceroute is not available in this build.\n";
        }
        try {
            String result = nativeUdpTraceroute(cleanHost, maxHops,
                    timeoutSeconds * 1000, networkHandle);
            return "UDP traceroute to " + cleanHost + "\n" + result;
        } catch (UnsatisfiedLinkError | SecurityException e) {
            return "UDP traceroute failed: " + e.getMessage() + "\n";
        }
    }

    public static String iperfClient(String host, int port, int duration, int streams,
                                     boolean reverse, boolean udp) {
        if (host == null || host.trim().isEmpty()) {
            return "Please enter a server.";
        }
        String cleanHost = host.trim();
        if (!isValidHost(cleanHost)) {
            return INVALID_HOST;
        }
        if (port < 1 || port > 65535) {
            return "Invalid port. Must be between 1 and 65535.";
        }
        if (duration < 1 || duration > 60) {
            return "Invalid duration. Must be between 1 and 60 seconds.";
        }
        if (streams < 1 || streams > 16) {
            return "Invalid streams. Must be between 1 and 16.";
        }
        if (!NATIVE_AVAILABLE) {
            return "iPerf3 is not available in this build.";
        }
        try {
            String result = nativeIperfClient(cleanHost, port, duration, streams,
                    reverse, udp);
            if (result.startsWith("ERROR:")) {
                return result.substring(6);
            }
            return formatIperfResult(result, cleanHost, port, duration, streams,
                    reverse, udp);
        } catch (UnsatisfiedLinkError | SecurityException e) {
            return "iPerf3 failed: " + e.getMessage();
        }
    }

    static String formatIperfResult(String json, String host, int port, int duration,
                                    int streams, boolean reverse, boolean udp) {
        try {
            org.json.JSONObject root = new org.json.JSONObject(json);
            String error = root.optString("error", "");
            if (!error.isEmpty()) {
                return "iPerf3 error: " + error;
            }
            org.json.JSONObject end = root.optJSONObject("end");
            if (end == null) {
                return json;
            }
            org.json.JSONObject sent = end.optJSONObject("sum_sent");
            org.json.JSONObject received = end.optJSONObject("sum_received");
            double sentMbps = sent != null
                    ? sent.optDouble("bits_per_second", 0.0) / 1_000_000.0 : 0.0;
            double receivedMbps = received != null
                    ? received.optDouble("bits_per_second", 0.0) / 1_000_000.0 : 0.0;
            double sentMb = sent != null ? sent.optDouble("bytes", 0.0) / 1_000_000.0 : 0.0;
            double receivedMb = received != null
                    ? received.optDouble("bytes", 0.0) / 1_000_000.0 : 0.0;
            if (sentMbps <= 0 && receivedMbps <= 0) {
                return "iPerf3 returned no data. The server may not support this "
                        + "protocol or the requested rate.\n";
            }

            StringBuilder sb = new StringBuilder();
            sb.append("iPerf3 ").append(udp ? "UDP" : "TCP").append(" ")
              .append(host).append(":").append(port).append("\n");
            sb.append("Duration: ").append(duration).append(" s, streams: ")
              .append(streams).append(", direction: ")
              .append(reverse ? "download" : "upload").append("\n\n");
            if (sentMbps > 0) {
                sb.append(String.format(Locale.US, "Sender:   %.2f Mbps (%.2f MB)\n",
                        sentMbps, sentMb));
            }
            if (receivedMbps > 0) {
                sb.append(String.format(Locale.US, "Receiver: %.2f Mbps (%.2f MB)\n",
                        receivedMbps, receivedMb));
            }
            org.json.JSONObject sum = end.optJSONObject("sum");
            if (udp && sum != null) {
                sb.append(String.format(Locale.US, "Jitter:   %.2f ms, lost: %.2f%%\n",
                        sum.optDouble("jitter_ms", 0.0),
                        sum.optDouble("lost_percent", 0.0)));
            }
            return sb.toString();
        } catch (Exception e) {
            return json;
        }
    }

    static String parseIpFromPingOutput(String output) {
        if (output == null) {
            return "";
        }
        try {
            String lower = output.toLowerCase(Locale.ROOT);
            int fromIdx = lower.indexOf("bytes from ");
            if (fromIdx != -1) {
                String sub = output.substring(fromIdx + 11).trim();
                return extractIpCandidate(sub);
            }
            fromIdx = output.indexOf("From ");
            if (fromIdx != -1) {
                String sub = output.substring(fromIdx + 5).trim();
                return extractIpCandidate(sub);
            }
        } catch (Exception e) {
            // ignore
        }
        return output.trim().replace("\n", " ");
    }

    private static String extractIpCandidate(String sub) {
        String[] tokens = sub.split("\\s+");
        if (tokens.length == 0 || tokens[0].isEmpty()) {
            return sub;
        }
        String firstToken = tokens[0];
        if (firstToken.endsWith(":")) {
            firstToken = firstToken.substring(0, firstToken.length() - 1);
        }
        if (tokens.length > 1 && tokens[1].startsWith("(") && tokens[1].endsWith("):")) {
            return tokens[1].substring(1, tokens[1].length() - 2);
        }
        if (tokens.length > 1 && tokens[1].startsWith("(") && tokens[1].endsWith(")")) {
            return tokens[1].substring(1, tokens[1].length() - 1);
        }
        if (firstToken.startsWith("(") && firstToken.endsWith(")")) {
            firstToken = firstToken.substring(1, firstToken.length() - 1);
        }
        return firstToken;
    }

    public static String getArpTable() {
        return getArpTable(null);
    }

    public static String getArpTable(Context context) {
        StringBuilder result = new StringBuilder();
        List<String> rawArpLines = new ArrayList<>();
        boolean procArpSuccess = false;

        try (BufferedReader br = new BufferedReader(new java.io.FileReader("/proc/net/arp"))) {
            String line;
            while ((line = br.readLine()) != null) {
                rawArpLines.add(line);
            }
            procArpSuccess = true;
        } catch (Exception e) {
            // /proc/net/arp is restricted on Android 10+ (API 29+) by SELinux
        }

        String ipNeighOutput = executeCommand(5, "ip", "neigh");
        if (ipNeighOutput == null || ipNeighOutput.trim().isEmpty() || ipNeighOutput.startsWith("Error")) {
            String ipNeighborOutput = executeCommand(5, "ip", "neighbor");
            if (ipNeighborOutput != null && !ipNeighborOutput.trim().isEmpty() && !ipNeighborOutput.startsWith("Error")) {
                ipNeighOutput = ipNeighborOutput;
            }
        }

        result.append("--- SYSTEM NEIGHBOR CACHE ---\n\n");

        boolean foundEntries = false;
        if (procArpSuccess && rawArpLines.size() > 1) {
            result.append("From /proc/net/arp:\n");
            for (String l : rawArpLines) {
                result.append(l).append("\n");
            }
            result.append("\n");
            foundEntries = true;
        }

        if (ipNeighOutput != null && !ipNeighOutput.trim().isEmpty() && !ipNeighOutput.contains("Permission denied")) {
            result.append("From 'ip neigh':\n");
            result.append(ipNeighOutput.trim()).append("\n\n");
            foundEntries = true;
        }

        // Active neighbor probe for gateway and local network
        result.append("--- REACHABLE LOCAL HOSTS (ACTIVE PROBE) ---\n");
        List<String> activeNeighbors = discoverLocalNeighbors(context);
        if (!activeNeighbors.isEmpty()) {
            for (String neighbor : activeNeighbors) {
                result.append(neighbor).append("\n");
            }
            foundEntries = true;
        } else {
            result.append("No active neighbors responded to local probe.\n");
        }

        if (!procArpSuccess) {
            result.append("\nNote: Android 10+ (API 29+) blocks apps from reading the kernel ARP/neighbor cache,"
                    + " so MAC addresses and the full ARP table are not available without root or Shizuku."
                    + " The list above is a reachability probe of your gateway and the usual gateway addresses.\n");
        }

        return result.toString();
    }

    private static List<String> discoverLocalNeighbors(Context context) {
        List<String> neighbors = new ArrayList<>();
        List<String> probeIps = new ArrayList<>();

        // 1. Identify gateway IP
        if (context != null) {
            try {
                ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
                if (cm != null) {
                    Network activeNetwork = cm.getActiveNetwork();
                    if (activeNetwork != null) {
                        LinkProperties lp = cm.getLinkProperties(activeNetwork);
                        if (lp != null) {
                            for (RouteInfo route : lp.getRoutes()) {
                                if (route.isDefaultRoute() && route.getGateway() != null) {
                                    String gw = route.getGateway().getHostAddress();
                                    if (gw != null && !probeIps.contains(gw)) {
                                        probeIps.add(gw);
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        }

        // 2. Identify local IPv4 interfaces
        String localIp = null;
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            if (interfaces != null) {
                for (NetworkInterface nif : Collections.list(interfaces)) {
                    if (nif.isLoopback() || !nif.isUp()) continue;
                    for (InterfaceAddress ifAddr : nif.getInterfaceAddresses()) {
                        InetAddress addr = ifAddr.getAddress();
                        if (addr instanceof java.net.Inet4Address) {
                            localIp = addr.getHostAddress();
                            break;
                        }
                    }
                    if (localIp != null) break;
                }
            }
        } catch (Exception ignored) {
        }

        // Add common router/gateway fallback if on standard subnet
        if (localIp != null && localIp.contains(".")) {
            String subnetPrefix = localIp.substring(0, localIp.lastIndexOf('.') + 1);
            String gw1 = subnetPrefix + "1";
            if (!probeIps.contains(gw1) && !gw1.equals(localIp)) {
                probeIps.add(gw1);
            }
            String gw254 = subnetPrefix + "254";
            if (!probeIps.contains(gw254) && !gw254.equals(localIp)) {
                probeIps.add(gw254);
            }
        }

        // Probe targets via ICMP/Socket
        for (String ip : probeIps) {
            try {
                InetAddress addr = InetAddress.getByName(ip);
                boolean reachable = false;
                try {
                    reachable = addr.isReachable(500);
                } catch (Exception ignored) {
                }

                if (!reachable) {
                    // Try connecting to a common port (e.g. 53 DNS or 80 HTTP) to trigger ARP resolution
                    try (java.net.Socket s = new java.net.Socket()) {
                        s.connect(new java.net.InetSocketAddress(ip, 53), 200);
                        reachable = true;
                    } catch (Exception e) {
                        if (e.getMessage() != null && (e.getMessage().contains("refused") || e.getMessage().contains("reset"))) {
                            reachable = true; // Connection refused means host is alive and sent RST
                        }
                    }
                }

                if (reachable) {
                    String hostName = addr.getHostName();
                    neighbors.add("• " + ip + (hostName != null && !hostName.equals(ip) ? " (" + hostName + ")" : "") + " [REACHABLE]");
                }
            } catch (Exception ignored) {
            }
        }

        return neighbors;
    }

    public static String getLocalNetworkInfo(Context context) {
        StringBuilder result = new StringBuilder();

        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            if (interfaces != null) {
                for (NetworkInterface networkInterface : Collections.list(interfaces)) {
                    if (networkInterface.isLoopback() || !networkInterface.isUp()) {
                        continue;
                    }

                    result.append("Interface: ").append(networkInterface.getName()).append("\n");
                    result.append("Display Name: ").append(networkInterface.getDisplayName()).append("\n");

                    byte[] mac = networkInterface.getHardwareAddress();
                    if (mac != null) {
                        StringBuilder sb = new StringBuilder();
                        for (int i = 0; i < mac.length; i++) {
                            sb.append(String.format("%02X%s", mac[i], (i < mac.length - 1) ? ":" : ""));
                        }
                        result.append("MAC: ").append(sb.toString()).append("\n");
                    }

                    List<InterfaceAddress> interfaceAddresses = networkInterface.getInterfaceAddresses();
                    for (InterfaceAddress addr : interfaceAddresses) {
                        InetAddress inetAddress = addr.getAddress();
                        result.append("IP: ").append(inetAddress.getHostAddress());

                        short prefixLength = addr.getNetworkPrefixLength();
                        result.append("/").append(prefixLength);
                        result.append("\n");
                    }
                    result.append("\n");
                }
            }
        } catch (Exception e) {
            result.append("Error getting network interfaces: ").append(e.getMessage()).append("\n");
        }

        result.append("----------------------------\n");
        result.append("Gateway Information:\n");
        if (context != null) {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            Network activeNetwork = cm.getActiveNetwork();
            if (activeNetwork != null) {
                LinkProperties lp = cm.getLinkProperties(activeNetwork);
                if (lp != null) {
                    for (RouteInfo route : lp.getRoutes()) {
                        if (route.isDefaultRoute()) {
                            InetAddress gateway = route.getGateway();
                            result.append("Default Gateway: ")
                                    .append(gateway != null ? gateway.getHostAddress() : "none")
                                    .append("\n");
                            result.append("Interface: ").append(route.getInterface()).append("\n");
                        } else {
                            result.append("Route: ").append(route.getDestination().toString())
                                    .append(" via ").append(route.getGateway() != null ? route.getGateway().getHostAddress() : "link")
                                    .append("\n");
                        }
                    }
                } else {
                    result.append("Could not retrieve link properties.\n");
                }
            } else {
                result.append("No active network found.\n");
            }
        } else {
             result.append("Context is null, cannot retrieve gateway info via ConnectivityManager.\n");
             result.append("Attempting 'ip route' (may fail on modern Android):\n");
             result.append(executeCommand(5, "ip", "route"));
        }

        return result.toString();
    }

    public static String dnsLookup(String host) {
        if (host == null || host.trim().isEmpty()) {
            return "Please enter a host.";
        }
        String cleanHost = host.trim();
        if (!isValidHost(cleanHost)) {
            return INVALID_HOST;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("DNS Lookup for ").append(cleanHost).append(":\n\n");
        try {
            InetAddress[] addresses = InetAddress.getAllByName(cleanHost);
            sb.append("Found ").append(addresses.length).append(" address(es):\n");
            for (InetAddress addr : addresses) {
                sb.append("• ").append(addr.getHostAddress());
                String canonical = addr.getCanonicalHostName();
                if (canonical != null && !canonical.equalsIgnoreCase(addr.getHostAddress())) {
                    sb.append(" (").append(canonical).append(")");
                }
                sb.append("\n");
            }
        } catch (Exception e) {
            sb.append("DNS lookup failed: ").append(e.getMessage()).append("\n");
        }
        return sb.toString();
    }

    public static String scanPorts(String host, int startPort, int endPort, int timeoutMs) {
        if (host == null || host.trim().isEmpty()) {
            return "Please enter a host.";
        }
        String cleanHost = host.trim();
        if (!isValidHost(cleanHost)) {
            return INVALID_HOST;
        }
        if (startPort < 1 || startPort > 65535 || endPort < 1 || endPort > 65535 || startPort > endPort) {
            return "Invalid port range. Ports must be between 1 and 65535, with start <= end.";
        }
        if (endPort - startPort + 1 > 1000) {
            return "Port range too large. Maximum 1000 ports at a time.";
        }
        if (timeoutMs <= 0) {
            timeoutMs = 200;
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Scanning ").append(cleanHost).append(" (ports ").append(startPort).append("-").append(endPort).append(")...\n\n");
        int openCount = 0;
        int scannedCount = 0;
        boolean interrupted = false;

        for (int port = startPort; port <= endPort; port++) {
            if (Thread.currentThread().isInterrupted()) {
                interrupted = true;
                break;
            }
            try (java.net.Socket socket = new java.net.Socket()) {
                socket.connect(new java.net.InetSocketAddress(cleanHost, port), timeoutMs);
                sb.append("Port ").append(port).append(" is OPEN\n");
                openCount++;
            } catch (Exception e) {
                // Closed or filtered
            }
            scannedCount++;
        }
        if (interrupted) {
            sb.append("\nScan stopped after ").append(scannedCount).append(" port(s). ")
              .append(openCount).append(" open port(s) found.\n");
        } else {
            sb.append("\nScan complete. ").append(openCount).append(" open port(s) found.\n");
        }
        return sb.toString();
    }

    public static String calculateSubnet(String ip, int prefixLength) {
        if (ip == null || ip.trim().isEmpty()) {
            return "Please enter an IP address.";
        }
        String cleanIp = ip.trim();
        if (prefixLength < 0 || prefixLength > 32) {
            return "Invalid prefix length. Must be between 0 and 32.";
        }

        String[] parts = cleanIp.split("\\.");
        if (parts.length != 4) {
            return "Invalid IPv4 address format. Subnet calculator supports IPv4 (e.g. 192.168.1.1).";
        }

        int ipInt = 0;
        for (int i = 0; i < 4; i++) {
            try {
                int octet = Integer.parseInt(parts[i]);
                if (octet < 0 || octet > 255) {
                    return "Invalid octet: " + octet + ". Must be 0-255.";
                }
                ipInt = (ipInt << 8) | octet;
            } catch (NumberFormatException e) {
                return "Invalid IPv4 address: " + cleanIp;
            }
        }

        int netmaskInt = prefixLength == 0 ? 0 : (0xFFFFFFFF << (32 - prefixLength));
        int wildcardInt = ~netmaskInt;
        int networkInt = ipInt & netmaskInt;
        int broadcastInt = networkInt | wildcardInt;

        String netmaskStr = intToIpv4(netmaskInt);
        String wildcardStr = intToIpv4(wildcardInt);
        String networkStr = intToIpv4(networkInt);
        String broadcastStr = intToIpv4(broadcastInt);

        long totalHosts = prefixLength == 32 ? 1 : (1L << (32 - prefixLength));
        long usableHosts = prefixLength >= 31 ? (prefixLength == 31 ? 2 : 1) : Math.max(0, totalHosts - 2);

        String firstUsable;
        String lastUsable;
        if (prefixLength == 32) {
            firstUsable = networkStr;
            lastUsable = networkStr;
        } else if (prefixLength == 31) {
            firstUsable = networkStr;
            lastUsable = broadcastStr;
        } else {
            firstUsable = intToIpv4(networkInt + 1);
            lastUsable = intToIpv4(broadcastInt - 1);
        }

        StringBuilder sb = new StringBuilder();
        sb.append("IP Address: ").append(cleanIp).append("\n");
        sb.append("Prefix Length: /").append(prefixLength).append("\n");
        sb.append("Subnet Mask: ").append(netmaskStr).append("\n");
        sb.append("Wildcard Mask: ").append(wildcardStr).append("\n");
        sb.append("Network Address: ").append(networkStr).append("\n");
        sb.append("Broadcast Address: ").append(broadcastStr).append("\n");
        sb.append("Usable Host Range: ").append(firstUsable).append(" - ").append(lastUsable).append("\n");
        sb.append("Total Hosts: ").append(totalHosts).append("\n");
        sb.append("Usable Hosts: ").append(usableHosts).append("\n");

        return sb.toString();
    }

    private static String intToIpv4(int val) {
        return ((val >>> 24) & 0xFF) + "." +
               ((val >>> 16) & 0xFF) + "." +
               ((val >>> 8) & 0xFF) + "." +
               (val & 0xFF);
    }

    public static String sendWakeOnLan(String macStr, String broadcastIp, int port) {
        if (macStr == null || macStr.trim().isEmpty()) {
            return "Please enter a MAC address.";
        }
        String cleanMac = macStr.trim();
        byte[] macBytes = parseMac(cleanMac);
        if (macBytes == null) {
            return "Invalid MAC address. Expected format: XX:XX:XX:XX:XX:XX or XX-XX-XX-XX-XX-XX.";
        }

        String targetIp = (broadcastIp == null || broadcastIp.trim().isEmpty()) ? "255.255.255.255" : broadcastIp.trim();
        if (port <= 0 || port > 65535) {
            port = 9; // standard WOL port
        }

        try {
            // Magic packet = 6 bytes of 0xFF followed by 16 repetitions of target MAC (102 bytes total)
            byte[] bytes = new byte[6 + 16 * macBytes.length];
            for (int i = 0; i < 6; i++) {
                bytes[i] = (byte) 0xFF;
            }
            for (int i = 6; i < bytes.length; i += macBytes.length) {
                System.arraycopy(macBytes, 0, bytes, i, macBytes.length);
            }

            InetAddress address = InetAddress.getByName(targetIp);
            java.net.DatagramPacket packet = new java.net.DatagramPacket(bytes, bytes.length, address, port);
            try (java.net.DatagramSocket socket = new java.net.DatagramSocket()) {
                socket.setBroadcast(true);
                socket.send(packet);
            }

            return "Wake-on-LAN magic packet sent successfully to " + cleanMac + " via " + targetIp + ":" + port + ".";
        } catch (Exception e) {
            return "Failed to send Wake-on-LAN packet: " + e.getMessage();
        }
    }

    public static byte[] parseMac(String macStr) {
        if (macStr == null) {
            return null;
        }
        String[] parts = macStr.split("[:\\-]");
        if (parts.length != 6) {
            return null;
        }
        byte[] mac = new byte[6];
        try {
            for (int i = 0; i < 6; i++) {
                if (parts[i].length() == 0 || parts[i].length() > 2) {
                    return null;
                }
                mac[i] = (byte) Integer.parseInt(parts[i], 16);
            }
            return mac;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static String getIpGeoInfo(String query) {
        String target = (query == null) ? "" : query.trim();
        if (!target.isEmpty() && !isValidHost(target)) {
            return "Invalid host or IP. Only alphanumeric characters, dots, hyphens, and colons are allowed.";
        }

        String urlStr = target.isEmpty() ? "https://ipwho.is/" : "https://ipwho.is/" + target;
        java.net.HttpURLConnection conn = null;
        try {
            java.net.URL url = new java.net.URL(urlStr);
            conn = (java.net.HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(6000);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 NetworkTools/1.0");

            int responseCode = conn.getResponseCode();
            if (responseCode != 200) {
                return "HTTP Error: Received response code " + responseCode;
            }

            StringBuilder response = new StringBuilder();
            try (BufferedReader in = new BufferedReader(new InputStreamReader(conn.getInputStream()))) {
                String inputLine;
                while ((inputLine = in.readLine()) != null) {
                    response.append(inputLine);
                }
            }

            return formatIpGeoJson(response.toString());
        } catch (Exception e) {
            return "Failed to fetch IP Geolocation information: " + e.getMessage();
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    static String formatIpGeoJson(String jsonStr) {
        try {
            org.json.JSONObject obj = new org.json.JSONObject(jsonStr);
            if (!obj.optBoolean("success", true) && obj.has("message")) {
                return "Error: " + obj.optString("message");
            }

            StringBuilder sb = new StringBuilder();
            sb.append("IP Address:   ").append(obj.optString("ip", "N/A")).append("\n");
            sb.append("Type:         ").append(obj.optString("type", "N/A")).append("\n");
            sb.append("Continent:    ").append(obj.optString("continent", "N/A"))
              .append(" (").append(obj.optString("continent_code", "")).append(")\n");
            sb.append("Country:      ").append(obj.optString("country", "N/A"))
              .append(" (").append(obj.optString("country_code", "")).append(")\n");
            sb.append("Region/State: ").append(obj.optString("region", "N/A")).append("\n");
            sb.append("City:         ").append(obj.optString("city", "N/A")).append("\n");
            sb.append("Postal Code:  ").append(obj.optString("postal", "N/A")).append("\n");
            sb.append("Coordinates:  ").append(obj.optDouble("latitude", 0.0))
              .append(", ").append(obj.optDouble("longitude", 0.0)).append("\n");

            org.json.JSONObject conn = obj.optJSONObject("connection");
            if (conn != null) {
                String asn = conn.optString("asn", "");
                if (!asn.isEmpty()) {
                    sb.append("ASN:          AS").append(asn).append("\n");
                }
                sb.append("ISP:          ").append(conn.optString("isp", "N/A")).append("\n");
                sb.append("Organization: ").append(conn.optString("org", "N/A")).append("\n");
            }

            org.json.JSONObject tz = obj.optJSONObject("timezone");
            if (tz != null) {
                sb.append("Timezone:     ").append(tz.optString("id", "N/A"))
                  .append(" (").append(tz.optString("utc", "")).append(")\n");
            }

            return sb.toString();
        } catch (Exception e) {
            return jsonStr;
        }
    }

    public static String whois(String query) {
        if (query == null || query.trim().isEmpty()) {
            return "Please enter a domain or IP address.";
        }
        String cleanQuery = query.trim().toLowerCase(Locale.ROOT);
        if (cleanQuery.startsWith("http://")) cleanQuery = cleanQuery.substring(7);
        if (cleanQuery.startsWith("https://")) cleanQuery = cleanQuery.substring(8);
        int slashIdx = cleanQuery.indexOf('/');
        if (slashIdx != -1) cleanQuery = cleanQuery.substring(0, slashIdx);

        if (!isValidHost(cleanQuery)) {
            return "Invalid host or IP. Only letters, digits, dots, hyphens, and colons are allowed, and it must not start with a hyphen.";
        }

        // Determine default WHOIS server
        String whoisServer = "whois.iana.org";
        if (cleanQuery.matches(".*\\.(com|net)$")) {
            whoisServer = "whois.verisign-grs.com";
        } else if (cleanQuery.matches(".*\\.org$")) {
            whoisServer = "whois.pir.org";
        } else if (cleanQuery.matches(".*\\.io$")) {
            whoisServer = "whois.nic.io";
        } else if (cleanQuery.matches("^[0-9.]+$") || cleanQuery.contains(":")) {
            whoisServer = "whois.arin.net";
        }

        String response = queryWhoisServer(whoisServer, cleanQuery);
        // Check for referral server
        String referralServer = extractReferralServer(response);
        if (referralServer != null && !referralServer.equalsIgnoreCase(whoisServer)) {
            String referralResponse = queryWhoisServer(referralServer, cleanQuery);
            if (referralResponse != null && !referralResponse.trim().isEmpty() && !referralResponse.startsWith("Error")) {
                return "Query: " + cleanQuery + " (Server: " + referralServer + ")\n\n" + referralResponse;
            }
        }

        return "Query: " + cleanQuery + " (Server: " + whoisServer + ")\n\n" + response;
    }

    static String extractReferralServer(String whoisResponse) {
        if (whoisResponse == null) return null;
        for (String line : whoisResponse.split("\n")) {
            String trimmed = line.trim();
            String lower = trimmed.toLowerCase(Locale.ROOT);
            if (lower.startsWith("whois:") || lower.startsWith("refer:")
                    || lower.startsWith("referralserver:")
                    || lower.startsWith("registrar whois server:")) {
                int colonIdx = trimmed.indexOf(':');
                if (colonIdx != -1) {
                    String server = trimmed.substring(colonIdx + 1).trim();
                    if (server.startsWith("whois://")) {
                        server = server.substring(8);
                    }
                    if (server.contains("://")) {
                        continue;
                    }
                    if (isValidHost(server)) {
                        return server;
                    }
                }
            }
        }
        return null;
    }

    private static String queryWhoisServer(String server, String query) {
        StringBuilder sb = new StringBuilder();
        try (java.net.Socket socket = new java.net.Socket()) {
            socket.connect(new java.net.InetSocketAddress(server, 43), 7000);
            socket.setSoTimeout(7000);

            java.io.OutputStream out = socket.getOutputStream();
            out.write((query + "\r\n").getBytes());
            out.flush();

            BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append("\n");
            }
            return sb.toString();
        } catch (Exception e) {
            return "Error querying WHOIS server (" + server + "): " + e.getMessage();
        }
    }

    public static String httpInspect(String urlInput) {
        if (urlInput == null || urlInput.trim().isEmpty()) {
            return "Please enter a URL or host.";
        }
        String cleanUrl = urlInput.trim();
        if (!cleanUrl.matches("(?i)^https?://.*")) {
            cleanUrl = "https://" + cleanUrl;
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Inspecting: ").append(cleanUrl).append("\n\n");
        long startTime = System.currentTimeMillis();

        java.net.HttpURLConnection conn = null;
        try {
            java.net.URL url = new java.net.URL(cleanUrl);
            conn = (java.net.HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(8000);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Android NetworkTools/1.0)");

            conn.connect();
            long latency = System.currentTimeMillis() - startTime;
            int responseCode = conn.getResponseCode();
            String responseMessage = conn.getResponseMessage();

            sb.append("Response: ").append(responseCode).append(" ").append(responseMessage != null ? responseMessage : "").append("\n");
            sb.append("Latency:  ").append(latency).append(" ms\n\n");
            sb.append("--- Headers ---\n");

            java.util.Map<String, List<String>> headers = conn.getHeaderFields();
            for (java.util.Map.Entry<String, List<String>> entry : headers.entrySet()) {
                String key = entry.getKey();
                if (key == null) {
                    // The status line was already printed above.
                    continue;
                }
                if (key.startsWith("X-Android-")) {
                    // Synthetic headers added by the platform HTTP stack.
                    continue;
                }
                for (String val : entry.getValue()) {
                    sb.append(key).append(": ").append(val).append("\n");
                }
            }

            return sb.toString();
        } catch (Exception e) {
            return sb.append("Request failed: ").append(e.getMessage()).toString();
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    /**
     * Repeated TCP connect attempts. A refused connection also proves the host
     * is reachable, which mirrors how PingTools reports TCP ping results.
     */
    public static String pingTcp(String host, int port, int count, int timeoutMs) {
        if (host == null || host.trim().isEmpty()) {
            return "Please enter a host.";
        }
        String cleanHost = host.trim();
        if (!isValidHost(cleanHost)) {
            return INVALID_HOST;
        }
        if (port < 1 || port > 65535) {
            return "Invalid port. Must be between 1 and 65535.";
        }
        if (count < 1 || count > 20) {
            return "Invalid count. Must be between 1 and 20.";
        }
        if (timeoutMs < 100 || timeoutMs > 10000) {
            return "Invalid timeout. Must be between 100 and 10000 ms.";
        }

        InetAddress address;
        try {
            address = InetAddress.getByName(cleanHost);
        } catch (Exception e) {
            return "Unable to resolve host: " + e.getMessage();
        }

        StringBuilder sb = new StringBuilder();
        sb.append("TCP ping ").append(cleanHost).append(":").append(port)
          .append(" (").append(count).append(" attempts, ").append(timeoutMs).append(" ms timeout)\n\n");

        int reachable = 0;
        long totalMs = 0;
        long minMs = Long.MAX_VALUE;
        long maxMs = 0;

        for (int attempt = 1; attempt <= count; attempt++) {
            if (Thread.currentThread().isInterrupted()) {
                sb.append("\nStopped.\n");
                break;
            }
            long start = System.nanoTime();
            String state;
            try (java.net.Socket socket = new java.net.Socket()) {
                socket.connect(new java.net.InetSocketAddress(address, port), timeoutMs);
                state = "open";
            } catch (java.net.ConnectException refused) {
                state = "closed";
            } catch (java.net.SocketTimeoutException timeout) {
                state = "timeout";
            } catch (Exception e) {
                state = "error: " + e.getMessage();
            }
            long elapsedMs = (System.nanoTime() - start) / 1_000_000L;

            if ("open".equals(state) || "closed".equals(state)) {
                reachable++;
                totalMs += elapsedMs;
                minMs = Math.min(minMs, elapsedMs);
                maxMs = Math.max(maxMs, elapsedMs);
            }
            sb.append(attempt).append("\t").append(cleanHost).append(":").append(port)
              .append("\t").append(state).append("\t").append(elapsedMs).append(" ms\n");
        }

        sb.append("\n").append(reachable).append("/").append(count).append(" reachable");
        if (reachable > 0) {
            sb.append(", avg ").append(totalMs / reachable).append(" ms")
              .append(" (min ").append(minMs).append(", max ").append(maxMs).append(")");
        }
        sb.append("\n");
        return sb.toString();
    }

    /**
     * Repeated HTTP requests that report the status code and time to first byte.
     */
    public static String pingHttp(String urlInput, int count, int timeoutSeconds) {
        if (urlInput == null || urlInput.trim().isEmpty()) {
            return "Please enter a URL or host.";
        }
        String cleanUrl = urlInput.trim();
        if (!cleanUrl.matches("(?i)^https?://.*")) {
            cleanUrl = "https://" + cleanUrl;
        }
        if (count < 1 || count > 10) {
            return "Invalid count. Must be between 1 and 10.";
        }
        if (timeoutSeconds < 1 || timeoutSeconds > 10) {
            return "Invalid timeout. Must be between 1 and 10 seconds.";
        }

        java.net.URL url;
        try {
            url = new java.net.URL(cleanUrl);
        } catch (Exception e) {
            return "Invalid URL: " + e.getMessage();
        }

        StringBuilder sb = new StringBuilder();
        sb.append("HTTP ping ").append(cleanUrl)
          .append(" (").append(count).append(" attempts, ").append(timeoutSeconds).append(" s timeout)\n\n");

        int reachable = 0;
        long totalMs = 0;
        long minMs = Long.MAX_VALUE;
        long maxMs = 0;

        for (int attempt = 1; attempt <= count; attempt++) {
            if (Thread.currentThread().isInterrupted()) {
                sb.append("\nStopped.\n");
                break;
            }
            java.net.HttpURLConnection conn = null;
            long start = System.currentTimeMillis();
            try {
                conn = (java.net.HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setInstanceFollowRedirects(false);
                conn.setConnectTimeout(timeoutSeconds * 1000);
                conn.setReadTimeout(timeoutSeconds * 1000);
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Android NetworkTools/1.0)");
                conn.connect();

                int code = conn.getResponseCode();
                String message = conn.getResponseMessage();
                long elapsedMs = System.currentTimeMillis() - start;

                if (code > 0) {
                    reachable++;
                    totalMs += elapsedMs;
                    minMs = Math.min(minMs, elapsedMs);
                    maxMs = Math.max(maxMs, elapsedMs);
                }
                sb.append(attempt).append("\t").append(code)
                  .append(message != null ? " " + message : "")
                  .append("\t").append(elapsedMs).append(" ms\n");
            } catch (java.net.SocketTimeoutException timeout) {
                sb.append(attempt).append("\ttimeout\t").append(System.currentTimeMillis() - start).append(" ms\n");
            } catch (Exception e) {
                sb.append(attempt).append("\terror: ").append(e.getMessage()).append("\n");
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        }

        sb.append("\n").append(reachable).append("/").append(count).append(" responded");
        if (reachable > 0) {
            sb.append(", avg ").append(totalMs / reachable).append(" ms")
              .append(" (min ").append(minMs).append(", max ").append(maxMs).append(")");
        }
        sb.append("\n");
        return sb.toString();
    }

    /**
     * One ICMP probe formatted for the watcher log.
     */
    public static String pingOnce(String host, int timeoutSeconds) {
        String result = ping(host, 1, timeoutSeconds).trim();
        if (result.startsWith("Invalid") || result.startsWith("Please")) {
            return result;
        }
        if (result.contains("time=")) {
            int start = result.indexOf("time=") + 5;
            int end = result.indexOf(" ms", start);
            if (end > start) {
                return "UP     " + result.substring(start, end) + " ms";
            }
            return "UP";
        }
        if (result.contains("1 received") || result.contains("1 packets transmitted, 1 received")) {
            return "UP";
        }
        return "DOWN";
    }

    /**
     * Receives streaming LAN scan results so the screen can show progress and
     * let the user cancel a sweep.
     */
    public interface LanScanListener {
        void onHost(String line);

        void onProgress(int completed, int total);

        boolean isCancelled();
    }

    /**
     * Sweeps a private IPv4 range. MAC addresses are not available to apps on
     * Android 10+, so this reports reachability, reverse-DNS names and latency.
     */
    public static String scanLan(String cidrInput, int timeoutMs) {
        return scanLan(cidrInput, timeoutMs, null);
    }

    public static String scanLan(String cidrInput, int timeoutMs, LanScanListener listener) {
        if (timeoutMs < 100 || timeoutMs > 5000) {
            return "Invalid timeout. Must be between 100 and 5000 ms.";
        }

        CidrRange range;
        try {
            range = resolveCidr(cidrInput);
        } catch (IllegalArgumentException e) {
            return e.getMessage();
        }

        long first = range.network;
        long last = range.broadcast;
        if (range.prefix <= 30) {
            first++;
            last--;
        }
        long totalHosts = last - first + 1;
        if (totalHosts <= 0) {
            return "The selected range has no usable hosts.";
        }
        if (totalHosts > 1024) {
            return "Range too large. Maximum 1024 hosts at a time.";
        }

        StringBuilder sb = new StringBuilder();
        if (listener == null) {
            sb.append("Scanning ").append(longToIpv4(range.network)).append("/").append(range.prefix)
              .append(" (").append(totalHosts).append(" hosts, ").append(timeoutMs).append(" ms timeout)\n\n");
        }

        long started = System.currentTimeMillis();
        int threads = (int) Math.min(48, Math.max(4, totalHosts));
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Future<LanHost>> futures = new ArrayList<>();
        List<LanHost> hosts = new ArrayList<>();
        boolean cancelled = false;
        int completed = 0;
        try {
            for (long ip = first; ip <= last; ip++) {
                final String ipText = longToIpv4(ip);
                futures.add(pool.submit(() -> probeLanHost(ipText, timeoutMs)));
            }
            pool.shutdown();

            for (Future<LanHost> future : futures) {
                if (Thread.currentThread().isInterrupted()
                        || (listener != null && listener.isCancelled())) {
                    cancelled = true;
                    break;
                }
                try {
                    LanHost host = future.get();
                    completed++;
                    if (host != null && host.reachable) {
                        hosts.add(host);
                        if (listener != null) {
                            listener.onHost(formatLanHost(host));
                        }
                    }
                    if (listener != null) {
                        listener.onProgress(completed, (int) totalHosts);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    cancelled = true;
                    break;
                } catch (Exception ignored) {
                    completed++;
                    // A cancelled or failed probe is simply skipped.
                }
            }

            if (cancelled) {
                String stopped = "\nScan stopped after " + completed + " host(s).\n";
                if (listener != null) {
                    listener.onHost(stopped);
                } else {
                    sb.append(stopped);
                }
            } else if (listener != null) {
                if (hosts.isEmpty()) {
                    listener.onHost("No hosts responded. Check that the subnet is correct and that the network allows host discovery.\n");
                }
                long elapsed = System.currentTimeMillis() - started;
                listener.onHost("\nFound " + hosts.size() + " reachable host(s) in "
                        + String.format(Locale.US, "%.1f", elapsed / 1000.0) + " s.\n");
            } else {
                hosts.sort((a, b) -> Long.compare(ipv4ToLong(a.address), ipv4ToLong(b.address)));
                if (hosts.isEmpty()) {
                    sb.append("No hosts responded. Check that the subnet is correct and that the network allows host discovery.\n");
                } else {
                    for (LanHost host : hosts) {
                        sb.append(formatLanHost(host));
                    }
                }
                long elapsed = System.currentTimeMillis() - started;
                sb.append("\nFound ").append(hosts.size()).append(" reachable host(s) in ")
                  .append(String.format(Locale.US, "%.1f", elapsed / 1000.0)).append(" s.\n");
            }
        } finally {
            pool.shutdownNow();
        }
        return listener != null ? "" : sb.toString();
    }

    private static String formatLanHost(LanHost host) {
        if (host.hostName == null || host.hostName.isEmpty()) {
            return String.format(Locale.US, "%-15s  %d ms\n", host.address, host.rttMs);
        }
        return String.format(Locale.US, "%-15s  %-24s  %d ms\n",
                host.address, host.hostName, host.rttMs);
    }

    private static LanHost probeLanHost(String ip, int timeoutMs) {
        long start = System.nanoTime();
        try {
            InetAddress address = InetAddress.getByName(ip);
            boolean reachable = false;
            try {
                reachable = address.isReachable(Math.max(100, timeoutMs));
            } catch (Exception ignored) {
            }

            if (!reachable) {
                int[] ports = {443, 80, 22, 53};
                for (int port : ports) {
                    try (java.net.Socket socket = new java.net.Socket()) {
                        socket.connect(new java.net.InetSocketAddress(address, port),
                                Math.max(80, timeoutMs / 2));
                        reachable = true;
                        break;
                    } catch (java.net.ConnectException refused) {
                        reachable = true;
                        break;
                    } catch (Exception ignored) {
                        // Filtered port: try the next one.
                    }
                }
            }

            if (!reachable) {
                return new LanHost(ip, "", false, 0);
            }

            long rttMs = (System.nanoTime() - start) / 1_000_000L;
            String hostName = "";
            try {
                String resolved = address.getCanonicalHostName();
                if (resolved != null && !resolved.equals(ip)) {
                    hostName = resolved;
                }
            } catch (Exception ignored) {
            }
            return new LanHost(ip, hostName, true, rttMs);
        } catch (Exception e) {
            return new LanHost(ip, "", false, 0);
        }
    }

    private static CidrRange resolveCidr(String input) {
        if (input == null || input.trim().isEmpty()) {
            return detectLocalRange();
        }
        String clean = input.trim();
        int slash = clean.indexOf('/');
        if (slash == -1) {
            throw new IllegalArgumentException(
                    "Enter the subnet as CIDR, for example 192.168.1.0/24.");
        }
        String ipPart = clean.substring(0, slash);
        int prefix;
        try {
            prefix = Integer.parseInt(clean.substring(slash + 1));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid prefix length.");
        }
        if (prefix < 0 || prefix > 32) {
            throw new IllegalArgumentException("Invalid prefix length. Must be between 0 and 32.");
        }
        long ip = ipv4ToLong(ipPart.trim());
        long mask = maskForPrefix(prefix);
        long network = ip & mask;
        long broadcast = network | (~mask & 0xFFFFFFFFL);
        return new CidrRange(network, broadcast, prefix);
    }

    private static CidrRange detectLocalRange() {
        try {
            CidrRange best = null;
            int bestRank = Integer.MAX_VALUE;
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            for (NetworkInterface nif : Collections.list(interfaces)) {
                if (nif.isLoopback() || !nif.isUp()) {
                    continue;
                }
                String name = nif.getName() == null ? "" : nif.getName();
                int rank = name.startsWith("wlan") ? 0
                        : name.startsWith("eth") ? 1
                        : name.startsWith("rmnet") ? 3
                        : 2;
                if (rank >= bestRank) {
                    continue;
                }
                for (InterfaceAddress interfaceAddress : nif.getInterfaceAddresses()) {
                    if (interfaceAddress.getAddress() instanceof java.net.Inet4Address) {
                        String hostAddress = interfaceAddress.getAddress().getHostAddress();
                        if (hostAddress.startsWith("169.254.")) {
                            continue;
                        }
                        int prefix = interfaceAddress.getNetworkPrefixLength();
                        long ip = ipv4ToLong(hostAddress);
                        long mask = maskForPrefix(prefix);
                        long network = ip & mask;
                        long broadcast = network | (~mask & 0xFFFFFFFFL);
                        best = new CidrRange(network, broadcast, prefix);
                        bestRank = rank;
                        break;
                    }
                }
            }
            if (best != null) {
                return best;
            }
        } catch (Exception ignored) {
        }
        throw new IllegalArgumentException(
                "Could not detect the local network. Enter a CIDR such as 192.168.1.0/24.");
    }

    private static long maskForPrefix(int prefix) {
        return prefix == 0 ? 0 : (0xFFFFFFFFL << (32 - prefix)) & 0xFFFFFFFFL;
    }

    static String validateHost(String host) {
        if (host == null || host.trim().isEmpty()) {
            return "Please enter a host.";
        }
        return isValidHost(host.trim()) ? null : INVALID_HOST;
    }

    static long ipv4ToLong(String ip) {
        String[] parts = ip.split("\\.", -1);
        if (parts.length != 4) {
            throw new IllegalArgumentException("Invalid IPv4 address: " + ip);
        }
        long value = 0;
        for (String part : parts) {
            int octet;
            try {
                octet = Integer.parseInt(part);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Invalid IPv4 address: " + ip);
            }
            if (octet < 0 || octet > 255) {
                throw new IllegalArgumentException("Invalid IPv4 address: " + ip);
            }
            value = (value << 8) | octet;
        }
        return value;
    }

    static String longToIpv4(long value) {
        return ((value >>> 24) & 0xFF) + "." +
               ((value >>> 16) & 0xFF) + "." +
               ((value >>> 8) & 0xFF) + "." +
               (value & 0xFF);
    }

    /**
     * Sends an SSDP M-SEARCH and formats the devices that answer.
     */
    public static String discoverUpnp(int timeoutMs) {
        if (timeoutMs < 500 || timeoutMs > 10000) {
            timeoutMs = 3000;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("UPnP / SSDP discovery (").append(timeoutMs / 1000).append(" s)\n\n");

        java.net.DatagramSocket socket = null;
        try {
            socket = new java.net.DatagramSocket();
            socket.setSoTimeout(300);
            String request = "M-SEARCH * HTTP/1.1\r\n"
                    + "HOST: 239.255.255.250:1900\r\n"
                    + "MAN: \"ssdp:discover\"\r\n"
                    + "MX: 2\r\n"
                    + "ST: ssdp:all\r\n\r\n";
            byte[] payload = request.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            InetAddress ssdpAddress = InetAddress.getByName("239.255.255.250");
            socket.send(new java.net.DatagramPacket(payload, payload.length, ssdpAddress, 1900));
            try {
                Thread.sleep(250);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            socket.send(new java.net.DatagramPacket(payload, payload.length, ssdpAddress, 1900));

            byte[] buffer = new byte[8192];
            Map<String, String> devices = new LinkedHashMap<>();
            long deadline = System.currentTimeMillis() + timeoutMs;
            while (System.currentTimeMillis() < deadline) {
                try {
                    java.net.DatagramPacket packet = new java.net.DatagramPacket(buffer, buffer.length);
                    socket.receive(packet);
                    String response = new String(packet.getData(), 0, packet.getLength(),
                            java.nio.charset.StandardCharsets.UTF_8);
                    String key = ssdpHeader(response, "USN");
                    if (key == null || key.isEmpty()) {
                        key = ssdpHeader(response, "LOCATION");
                    }
                    if (key == null || key.isEmpty()) {
                        key = packet.getAddress().getHostAddress();
                    }
                    if (!devices.containsKey(key)) {
                        devices.put(key, formatSsdpResponse(response,
                                packet.getAddress().getHostAddress()));
                    }
                } catch (java.net.SocketTimeoutException ignored) {
                    // Keep listening until the deadline.
                }
            }

            if (devices.isEmpty()) {
                sb.append("No UPnP devices responded. The network may block multicast, use AP isolation, or have no UPnP devices.\n");
            } else {
                for (String device : devices.values()) {
                    sb.append(device).append("\n");
                }
                sb.append("Found ").append(devices.size()).append(" device(s).\n");
            }
        } catch (Exception e) {
            sb.append("SSDP discovery failed: ").append(e.getMessage()).append("\n");
        } finally {
            if (socket != null) {
                socket.close();
            }
        }
        return sb.toString();
    }

    static String ssdpHeader(String response, String headerName) {
        if (response == null) {
            return null;
        }
        String prefix = headerName.toLowerCase(Locale.ROOT) + ":";
        for (String line : response.split("\r\n|\n")) {
            String trimmed = line.trim();
            if (trimmed.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                return trimmed.substring(prefix.length()).trim();
            }
        }
        return null;
    }

    static String formatSsdpResponse(String response, String sourceIp) {
        StringBuilder sb = new StringBuilder();
        sb.append("Device: ").append(sourceIp).append("\n");
        String server = ssdpHeader(response, "SERVER");
        if (server != null && !server.isEmpty()) {
            sb.append("  Server:   ").append(server).append("\n");
        }
        String type = ssdpHeader(response, "ST");
        if (type != null && !type.isEmpty()) {
            sb.append("  Type:     ").append(type).append("\n");
        }
        String usn = ssdpHeader(response, "USN");
        if (usn != null && !usn.isEmpty()) {
            sb.append("  USN:      ").append(usn).append("\n");
        }
        String location = ssdpHeader(response, "LOCATION");
        if (location != null && !location.isEmpty()) {
            sb.append("  Location: ").append(location).append("\n");
        }
        return sb.toString();
    }

    /**
     * Simple HTTP download throughput measurement (not iPerf).
     */
    public static String speedTest(String urlInput) {
        if (urlInput == null || urlInput.trim().isEmpty()) {
            return "Please enter a URL.";
        }
        String cleanUrl = urlInput.trim();
        if (!cleanUrl.matches("(?i)^https?://.*")) {
            cleanUrl = "https://" + cleanUrl;
        }

        java.net.HttpURLConnection conn = null;
        try {
            java.net.URL url = new java.net.URL(cleanUrl);
            conn = (java.net.HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(20000);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Android NetworkTools/1.0)");
            conn.setRequestProperty("Accept-Encoding", "identity");

            long start = System.currentTimeMillis();
            conn.connect();
            int code = conn.getResponseCode();
            long ttfb = System.currentTimeMillis() - start;
            String message = conn.getResponseMessage();

            StringBuilder sb = new StringBuilder();
            sb.append("Speed test ").append(cleanUrl).append("\n\n");
            sb.append("Response: ").append(code)
              .append(message != null ? " " + message : "").append("\n");
            sb.append("Latency (TTFB): ").append(ttfb).append(" ms\n");

            if (code >= 400) {
                return sb.append("The server returned an error, no download measured.\n").toString();
            }

            long contentLength = conn.getContentLengthLong();
            long limit = 20L * 1024 * 1024;
            long total = 0;
            byte[] buffer = new byte[8192];
            try (java.io.InputStream input = conn.getInputStream()) {
                int read;
                while ((read = input.read(buffer)) != -1) {
                    total += read;
                    if (total >= limit) {
                        break;
                    }
                }
            }

            long elapsedMs = Math.max(1, System.currentTimeMillis() - start);
            double seconds = elapsedMs / 1000.0;
            double megabitsPerSecond = (total * 8.0) / 1_000_000.0 / seconds;

            sb.append("Downloaded: ").append(String.format(Locale.US, "%.2f", total / 1048576.0)).append(" MB")
              .append(" in ").append(String.format(Locale.US, "%.2f", seconds)).append(" s\n");
            if (contentLength > limit) {
                sb.append("Stopped after 20 MB of a larger file.\n");
            }
            sb.append("Throughput: ").append(String.format(Locale.US, "%.2f", megabitsPerSecond)).append(" Mbps\n");
            return sb.toString();
        } catch (Exception e) {
            return "Speed test failed: " + e.getMessage();
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    /**
     * Multi-stream HTTP download test sustained for a few seconds.
     */
    public static String speedTestMulti(String urlInput, int streams, int seconds) {
        if (urlInput == null || urlInput.trim().isEmpty()) {
            return "Please enter a URL.";
        }
        String cleanUrl = urlInput.trim();
        if (!cleanUrl.matches("(?i)^https?://.*")) {
            cleanUrl = "https://" + cleanUrl;
        }
        streams = Math.max(1, Math.min(8, streams));
        seconds = Math.max(3, Math.min(15, seconds));
        final String targetUrl = cleanUrl;

        long deadline = System.currentTimeMillis() + seconds * 1000L;
        long start = System.currentTimeMillis();
        long perStreamLimit = 10L * 1024 * 1024;
        AtomicLong totalBytes = new AtomicLong();
        AtomicLong firstByteMs = new AtomicLong();
        CountDownLatch done = new CountDownLatch(streams);
        ExecutorService pool = Executors.newFixedThreadPool(streams);

        for (int i = 0; i < streams; i++) {
            pool.submit(() -> {
                java.net.HttpURLConnection conn = null;
                try {
                    conn = (java.net.HttpURLConnection) new java.net.URL(targetUrl).openConnection();
                    conn.setRequestMethod("GET");
                    conn.setConnectTimeout(8000);
                    conn.setReadTimeout(15000);
                    conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Android NetworkTools/1.0)");
                    conn.setRequestProperty("Accept-Encoding", "identity");
                    conn.connect();
                    int code = conn.getResponseCode();
                    if (code >= 400) {
                        return;
                    }
                    long first = System.currentTimeMillis() - start;
                    firstByteMs.compareAndSet(0, first);

                    long readThisStream = 0;
                    byte[] buffer = new byte[8192];
                    try (java.io.InputStream input = conn.getInputStream()) {
                        int read;
                        while ((read = input.read(buffer)) != -1) {
                            totalBytes.addAndGet(read);
                            readThisStream += read;
                            if (System.currentTimeMillis() >= deadline
                                    || readThisStream >= perStreamLimit) {
                                break;
                            }
                        }
                    }
                } catch (Exception ignored) {
                    // A failed stream does not discard the others.
                } finally {
                    if (conn != null) {
                        conn.disconnect();
                    }
                    done.countDown();
                }
            });
        }

        try {
            done.await(seconds + 12L, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            pool.shutdownNow();
        }

        long elapsedMs = Math.max(1, System.currentTimeMillis() - start);
        double elapsed = elapsedMs / 1000.0;
        long bytes = totalBytes.get();
        double mbps = (bytes * 8.0) / 1_000_000.0 / elapsed;

        StringBuilder sb = new StringBuilder();
        sb.append("Speed test (").append(streams).append(" streams, max ")
          .append(seconds).append(" s)\n");
        sb.append(cleanUrl).append("\n\n");
        if (firstByteMs.get() > 0) {
            sb.append("Latency (TTFB): ").append(firstByteMs.get()).append(" ms\n");
        }
        sb.append("Downloaded: ")
          .append(String.format(Locale.US, "%.2f", bytes / 1048576.0)).append(" MB in ")
          .append(String.format(Locale.US, "%.2f", elapsed)).append(" s\n");
        sb.append("Throughput: ")
          .append(String.format(Locale.US, "%.2f", mbps)).append(" Mbps\n");
        if (bytes == 0) {
            sb.append("No data received. Check the URL and the connection.\n");
        }
        return sb.toString();
    }

    /**
     * Ping from several locations using check-host.net.
     */
    public static String geoPing(String host, int maxNodes) {
        if (host == null || host.trim().isEmpty()) {
            return "Please enter a host.";
        }
        String cleanHost = host.trim();
        if (!isValidHost(cleanHost)) {
            return INVALID_HOST;
        }
        if (maxNodes < 1 || maxNodes > 10) {
            maxNodes = 5;
        }

        try {
            String startUrl = "https://check-host.net/check-ping?host="
                    + java.net.URLEncoder.encode(cleanHost, "UTF-8")
                    + "&max_nodes=" + maxNodes;
            org.json.JSONObject start = fetchJson(startUrl);
            String requestId = start.optString("request_id", "");
            org.json.JSONObject nodes = start.optJSONObject("nodes");
            if (requestId.isEmpty() || nodes == null) {
                return "GeoPing is unavailable: " + start.optString("error", "unexpected response");
            }

            org.json.JSONObject results = null;
            for (int attempt = 0; attempt < 12; attempt++) {
                Thread.sleep(1500);
                results = fetchJson("https://check-host.net/check-result/" + requestId);
                boolean pending = false;
                java.util.Iterator<String> iterator = nodes.keys();
                while (iterator.hasNext()) {
                    if (results.optJSONArray(iterator.next()) == null) {
                        pending = true;
                        break;
                    }
                }
                if (!pending) {
                    break;
                }
            }
            if (results == null) {
                return "GeoPing timed out waiting for results.";
            }

            StringBuilder sb = new StringBuilder();
            sb.append("GeoPing ").append(cleanHost).append(" (").append(nodes.length()).append(" nodes)\n\n");
            int replied = 0;
            java.util.Iterator<String> iterator = nodes.keys();
            while (iterator.hasNext()) {
                String node = iterator.next();
                org.json.JSONArray meta = nodes.optJSONArray(node);
                String location = meta != null
                        ? meta.optString(2, "") + ", " + meta.optString(1, "")
                        : node;

                String status = "no response";
                String latency = "";
                org.json.JSONArray nodeResult = results.optJSONArray(node);
                if (nodeResult != null && nodeResult.length() > 0) {
                    org.json.JSONArray attempts = nodeResult.optJSONArray(0);
                    if (attempts != null && attempts.length() > 0) {
                        org.json.JSONArray attempt = attempts.optJSONArray(0);
                        if (attempt != null) {
                            String resultStatus = attempt.optString(0, "");
                            if ("OK".equalsIgnoreCase(resultStatus)) {
                                status = "OK";
                                latency = String.format(Locale.US, "%.1f ms",
                                        attempt.optDouble(1, 0.0) * 1000.0);
                                replied++;
                            } else {
                                status = resultStatus;
                            }
                        }
                    }
                }
                sb.append(String.format(Locale.US, "%-32s %-10s %s\n", location, status, latency));
            }
            sb.append("\n").append(replied).append("/").append(nodes.length()).append(" nodes replied.\n");
            return sb.toString();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "GeoPing stopped.\n";
        } catch (Exception e) {
            return "GeoPing failed: " + e.getMessage() + "\n";
        }
    }

    private static org.json.JSONObject fetchJson(String url) throws Exception {
        java.net.HttpURLConnection conn = null;
        try {
            conn = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("User-Agent", "Android NetworkTools/1.0");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);
            int code = conn.getResponseCode();
            if (code != 200) {
                throw new java.io.IOException("HTTP " + code);
            }
            StringBuilder body = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(conn.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    body.append(line);
                }
            }
            return new org.json.JSONObject(body.toString());
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private static final class CidrRange {
        final long network;
        final long broadcast;
        final int prefix;

        CidrRange(long network, long broadcast, int prefix) {
            this.network = network;
            this.broadcast = broadcast;
            this.prefix = prefix;
        }
    }

    private static final class LanHost {
        final String address;
        final String hostName;
        final boolean reachable;
        final long rttMs;

        LanHost(String address, String hostName, boolean reachable, long rttMs) {
            this.address = address;
            this.hostName = hostName;
            this.reachable = reachable;
            this.rttMs = rttMs;
        }
    }

    private static boolean isValidHost(String host) {
        return host != null
                && !host.isEmpty()
                && !host.startsWith("-")
                && host.matches("^[a-zA-Z0-9.:-]+$");
    }

    /**
     * Runs a command without a shell, so user input can never be interpreted as
     * shell syntax. Stdout and stderr are merged and the process is killed when
     * it exceeds the timeout.
     */
    private static String executeCommand(long timeoutSeconds, String... command) {
        StringBuilder output = new StringBuilder();
        Process process = null;
        try {
            ProcessBuilder builder = new ProcessBuilder(command);
            builder.redirectErrorStream(true);
            process = builder.start();

            Process running = process;
            Thread reader = new Thread(() -> {
                try (BufferedReader readerStream =
                             new BufferedReader(new InputStreamReader(running.getInputStream()))) {
                    String line;
                    while ((line = readerStream.readLine()) != null) {
                        synchronized (output) {
                            output.append(line).append('\n');
                        }
                    }
                } catch (Exception ignored) {
                    // Process was killed or the stream closed.
                }
            });
            reader.setDaemon(true);
            reader.start();

            if (!waitFor(process, timeoutSeconds)) {
                process.destroy();
                synchronized (output) {
                    output.append("Command timed out after ")
                            .append(timeoutSeconds).append("s.\n");
                }
            }
            reader.join(1000);
        } catch (Exception e) {
            output.append("Error executing command: ").append(e.getMessage());
        } finally {
            if (process != null && isRunning(process)) {
                process.destroy();
            }
        }
        return output.toString();
    }

    /**
     * Process.waitFor(long, TimeUnit) is only available from API 26 while this
     * app supports API 24, so poll the exit value instead.
     */
    private static boolean waitFor(Process process, long timeoutSeconds) {
        long deadline = System.currentTimeMillis() + timeoutSeconds * 1000L;
        while (true) {
            if (!isRunning(process)) {
                return true;
            }
            if (System.currentTimeMillis() >= deadline) {
                return false;
            }
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
    }

    private static boolean isRunning(Process process) {
        try {
            process.exitValue();
            return false;
        } catch (IllegalThreadStateException e) {
            return true;
        }
    }
}
