package io.github.trunone.network_tools;

import org.junit.Test;
import static org.junit.Assert.*;

public class NetworkUtilsTest {

    @Test
    public void testPingValidation() {
        assertEquals("Please enter a host.", NetworkUtils.ping(null));
        assertEquals("Please enter a host.", NetworkUtils.ping(""));
        assertEquals("Please enter a host.", NetworkUtils.ping("   "));
    }

    @Test
    public void testTracerouteValidation() {
        assertEquals("Please enter a host.", NetworkUtils.traceroute(null));
        assertEquals("Please enter a host.", NetworkUtils.traceroute(""));
        assertEquals("Please enter a host.", NetworkUtils.traceroute("   "));
    }

    @Test
    public void testInvalidHost() {
        String expectedError = "Invalid host. Only letters, digits, dots, hyphens, and colons are allowed, and it must not start with a hyphen.";
        assertEquals(expectedError, NetworkUtils.ping("google.com; ls"));
        assertEquals(expectedError, NetworkUtils.traceroute("google.com && echo 1"));
    }

    @Test
    public void testOptionLikeHostIsRejected() {
        String expectedError = "Invalid host. Only letters, digits, dots, hyphens, and colons are allowed, and it must not start with a hyphen.";
        assertEquals(expectedError, NetworkUtils.ping("-V", 1, 1));
        assertEquals(expectedError, NetworkUtils.ping("-c1000000", 1, 1));
        assertEquals(expectedError, NetworkUtils.traceroute("-t", 1, 1));
        assertEquals(expectedError, NetworkUtils.dnsLookup("-V"));
        assertEquals(expectedError, NetworkUtils.scanPorts("-V", 80, 80, 100));
    }

    @Test
    public void testPingArgumentBounds() {
        assertTrue(NetworkUtils.ping("127.0.0.1", 0, 1).contains("Invalid count"));
        assertTrue(NetworkUtils.ping("127.0.0.1", 21, 1).contains("Invalid count"));
        assertTrue(NetworkUtils.ping("127.0.0.1", 1, 0).contains("Invalid timeout"));
        assertTrue(NetworkUtils.ping("127.0.0.1", 1, 11).contains("Invalid timeout"));
    }

    @Test
    public void testIperfValidation() {
        assertEquals("Please enter a server.", NetworkUtils.iperfClient(null, 5201, 10, 1, false, false));
        assertEquals("Please enter a server.", NetworkUtils.iperfClient("", 5201, 10, 1, false, false));
        assertTrue(NetworkUtils.iperfClient("invalid host", 5201, 10, 1, false, false)
                .contains("Invalid host"));
        assertTrue(NetworkUtils.iperfClient("example.com", 0, 10, 1, false, false)
                .contains("Invalid port"));
        assertTrue(NetworkUtils.iperfClient("example.com", 5201, 0, 1, false, false)
                .contains("Invalid duration"));
        assertTrue(NetworkUtils.iperfClient("example.com", 5201, 61, 1, false, false)
                .contains("Invalid duration"));
        assertTrue(NetworkUtils.iperfClient("example.com", 5201, 10, 0, false, false)
                .contains("Invalid streams"));
        assertTrue(NetworkUtils.iperfClient("example.com", 5201, 10, 17, false, false)
                .contains("Invalid streams"));
    }

    @Test
    public void testFormatIperfResult() {
        String json = "{\"end\":{\"sum_sent\":{\"bytes\":125000000,\"bits_per_second\":100000000},"
                + "\"sum_received\":{\"bytes\":120000000,\"bits_per_second\":96000000}}}";
        String result = NetworkUtils.formatIperfResult(
                json, "example.com", 5201, 10, 1, false, false);
        assertTrue(result.contains("iPerf3 TCP example.com:5201"));
        assertTrue(result.contains("direction: upload"));
        assertTrue(result.contains("Sender:   100.00 Mbps"));
        assertTrue(result.contains("Receiver: 96.00 Mbps"));
    }

    @Test
    public void testFormatIperfUdpResult() {
        String json = "{\"end\":{\"sum_sent\":{\"bytes\":1000000,\"bits_per_second\":8000000},"
                + "\"sum_received\":{\"bytes\":900000,\"bits_per_second\":7200000},"
                + "\"sum\":{\"jitter_ms\":1.5,\"lost_percent\":10.0}}}";
        String result = NetworkUtils.formatIperfResult(
                json, "example.com", 5201, 5, 2, true, true);
        assertTrue(result.contains("iPerf3 UDP"));
        assertTrue(result.contains("direction: download"));
        assertTrue(result.contains("Jitter:   1.50 ms, lost: 10.00%"));
    }

    @Test
    public void testUdpTracerouteValidation() {
        assertEquals("Please enter a host.", NetworkUtils.tracerouteUdp(null, 30, 1));
        assertEquals("Please enter a host.", NetworkUtils.tracerouteUdp("", 30, 1));
        assertTrue(NetworkUtils.tracerouteUdp("invalid host", 30, 1).contains("Invalid host"));
        assertTrue(NetworkUtils.tracerouteUdp("8.8.8.8", 0, 1).contains("Invalid max hops"));
        assertTrue(NetworkUtils.tracerouteUdp("8.8.8.8", 31, 1).contains("Invalid max hops"));
        assertTrue(NetworkUtils.tracerouteUdp("8.8.8.8", 30, 0).contains("Invalid timeout"));
        assertTrue(NetworkUtils.tracerouteUdp("8.8.8.8", 30, 6).contains("Invalid timeout"));
    }

    @Test
    public void testTracerouteArgumentBounds() {
        assertTrue(NetworkUtils.traceroute("127.0.0.1", 0, 1).contains("Invalid max hops"));
        assertTrue(NetworkUtils.traceroute("127.0.0.1", 31, 1).contains("Invalid max hops"));
        assertTrue(NetworkUtils.traceroute("127.0.0.1", 1, 0).contains("Invalid timeout"));
        assertTrue(NetworkUtils.traceroute("127.0.0.1", 1, 6).contains("Invalid timeout"));
    }

    @Test
    public void testParseIpFromPingOutputIpv4() {
        String output1 = "64 bytes from 192.168.1.1: icmp_seq=1 ttl=64 time=0.04 ms";
        assertEquals("192.168.1.1", NetworkUtils.parseIpFromPingOutput(output1));

        String output2 = "From 10.0.0.1 icmp_seq=1 Time to live exceeded";
        assertEquals("10.0.0.1", NetworkUtils.parseIpFromPingOutput(output2));

        String output3 = "64 bytes from router.local (192.168.1.254): icmp_seq=1 ttl=64 time=1.2 ms";
        assertEquals("192.168.1.254", NetworkUtils.parseIpFromPingOutput(output3));
    }

    @Test
    public void testParseIpFromPingOutputIpv6() {
        String output1 = "64 bytes from 2001:db8::1: icmp_seq=1 ttl=64 time=0.04 ms";
        assertEquals("2001:db8::1", NetworkUtils.parseIpFromPingOutput(output1));

        String output2 = "From 2001:db8::1 icmp_seq=1 Time to live exceeded";
        assertEquals("2001:db8::1", NetworkUtils.parseIpFromPingOutput(output2));
    }

    @Test
    public void testDnsLookupValidation() {
        assertEquals("Please enter a host.", NetworkUtils.dnsLookup(null));
        assertEquals("Please enter a host.", NetworkUtils.dnsLookup(""));
        assertEquals("Please enter a host.", NetworkUtils.dnsLookup("   "));
        assertTrue(NetworkUtils.dnsLookup("invalid host; ls").contains("Invalid host"));
    }

    @Test
    public void testDnsLookupLoopback() {
        String result = NetworkUtils.dnsLookup("localhost");
        assertTrue(result.contains("DNS Lookup for localhost:"));
        assertTrue(result.contains("127.0.0.1") || result.contains("::1"));
    }

    @Test
    public void testPortScannerValidation() {
        assertEquals("Please enter a host.", NetworkUtils.scanPorts(null, 80, 80, 100));
        assertEquals("Please enter a host.", NetworkUtils.scanPorts("", 80, 80, 100));
        assertTrue(NetworkUtils.scanPorts("invalid host; ls", 80, 80, 100).contains("Invalid host"));

        assertTrue(NetworkUtils.scanPorts("127.0.0.1", -1, 80, 100).contains("Invalid port range"));
        assertTrue(NetworkUtils.scanPorts("127.0.0.1", 100, 80, 100).contains("Invalid port range"));
        assertTrue(NetworkUtils.scanPorts("127.0.0.1", 1, 70000, 100).contains("Invalid port range"));
        assertTrue(NetworkUtils.scanPorts("127.0.0.1", 1, 1500, 100).contains("Port range too large"));
        assertTrue(NetworkUtils.scanPorts("127.0.0.1", 1, 1001, 100).contains("Port range too large"));
    }

    @Test
    public void testCalculateSubnetValidation() {
        assertEquals("Please enter an IP address.", NetworkUtils.calculateSubnet(null, 24));
        assertEquals("Please enter an IP address.", NetworkUtils.calculateSubnet("", 24));
        assertTrue(NetworkUtils.calculateSubnet("192.168.1.1", -1).contains("Invalid prefix length"));
        assertTrue(NetworkUtils.calculateSubnet("192.168.1.1", 33).contains("Invalid prefix length"));
        assertTrue(NetworkUtils.calculateSubnet("192.168.1", 24).contains("Invalid IPv4 address format"));
        assertTrue(NetworkUtils.calculateSubnet("192.168.1.300", 24).contains("Invalid octet"));
    }

    @Test
    public void testCalculateSubnetClassC() {
        String result = NetworkUtils.calculateSubnet("192.168.1.50", 24);
        assertTrue(result.contains("Subnet Mask: 255.255.255.0"));
        assertTrue(result.contains("Wildcard Mask: 0.0.0.255"));
        assertTrue(result.contains("Network Address: 192.168.1.0"));
        assertTrue(result.contains("Broadcast Address: 192.168.1.255"));
        assertTrue(result.contains("Usable Host Range: 192.168.1.1 - 192.168.1.254"));
        assertTrue(result.contains("Total Hosts: 256"));
        assertTrue(result.contains("Usable Hosts: 254"));
    }

    @Test
    public void testCalculateSubnetSlash30() {
        String result = NetworkUtils.calculateSubnet("10.0.0.5", 30);
        assertTrue(result.contains("Subnet Mask: 255.255.255.252"));
        assertTrue(result.contains("Network Address: 10.0.0.4"));
        assertTrue(result.contains("Broadcast Address: 10.0.0.7"));
        assertTrue(result.contains("Usable Host Range: 10.0.0.5 - 10.0.0.6"));
        assertTrue(result.contains("Total Hosts: 4"));
        assertTrue(result.contains("Usable Hosts: 2"));
    }

    @Test
    public void testCalculateSubnetSlash31() {
        String result = NetworkUtils.calculateSubnet("192.168.1.1", 31);
        assertTrue(result.contains("Subnet Mask: 255.255.255.254"));
        assertTrue(result.contains("Network Address: 192.168.1.0"));
        assertTrue(result.contains("Broadcast Address: 192.168.1.1"));
        assertTrue(result.contains("Total Hosts: 2"));
        assertTrue(result.contains("Usable Hosts: 2"));
    }

    @Test
    public void testCalculateSubnetSlash32() {
        String result = NetworkUtils.calculateSubnet("10.0.0.1", 32);
        assertTrue(result.contains("Subnet Mask: 255.255.255.255"));
        assertTrue(result.contains("Network Address: 10.0.0.1"));
        assertTrue(result.contains("Broadcast Address: 10.0.0.1"));
        assertTrue(result.contains("Total Hosts: 1"));
        assertTrue(result.contains("Usable Hosts: 1"));
    }

    @Test
    public void testParseMac() {
        assertNull(NetworkUtils.parseMac(null));
        assertNull(NetworkUtils.parseMac(""));
        assertNull(NetworkUtils.parseMac("00:11:22:33:44"));
        assertNull(NetworkUtils.parseMac("00:11:22:33:44:55:66"));
        assertNull(NetworkUtils.parseMac("00:11:22:33:44:ZZ"));

        byte[] macColon = NetworkUtils.parseMac("00:1A:2B:3C:4D:5E");
        assertNotNull(macColon);
        assertEquals(6, macColon.length);
        assertEquals((byte) 0x00, macColon[0]);
        assertEquals((byte) 0x1A, macColon[1]);
        assertEquals((byte) 0x5E, macColon[5]);

        byte[] macDash = NetworkUtils.parseMac("00-1a-2b-3c-4d-5e");
        assertNotNull(macDash);
        assertArrayEquals(macColon, macDash);
    }

    @Test
    public void testWakeOnLanValidation() {
        assertEquals("Please enter a MAC address.", NetworkUtils.sendWakeOnLan(null, "255.255.255.255", 9));
        assertEquals("Please enter a MAC address.", NetworkUtils.sendWakeOnLan("", "255.255.255.255", 9));
        assertTrue(NetworkUtils.sendWakeOnLan("invalid-mac", "255.255.255.255", 9).contains("Invalid MAC address"));
    }

    @Test
    public void testIpGeoValidation() {
        assertTrue(NetworkUtils.getIpGeoInfo("invalid host; ls").contains("Invalid host or IP"));
    }

    @Test
    public void testFormatIpGeoJson() {
        String sampleJson = "{" +
                "\"ip\":\"8.8.8.8\"," +
                "\"success\":true," +
                "\"type\":\"IPv4\"," +
                "\"continent\":\"North America\"," +
                "\"continent_code\":\"NA\"," +
                "\"country\":\"United States\"," +
                "\"country_code\":\"US\"," +
                "\"region\":\"California\"," +
                "\"city\":\"San Jose\"," +
                "\"postal\":\"95025\"," +
                "\"latitude\":37.339," +
                "\"longitude\":-121.894," +
                "\"connection\":{\"asn\":15169,\"isp\":\"Google LLC\",\"org\":\"Google LLC\"}," +
                "\"timezone\":{\"id\":\"America/Los_Angeles\",\"utc\":\"-08:00\"}" +
                "}";
        String formatted = NetworkUtils.formatIpGeoJson(sampleJson);
        assertTrue(formatted.contains("IP Address:   8.8.8.8"));
        assertTrue(formatted.contains("Country:      United States (US)"));
        assertTrue(formatted.contains("City:         San Jose"));
        assertTrue(formatted.contains("ASN:          AS15169"));
        assertTrue(formatted.contains("ISP:          Google LLC"));
    }

    @Test
    public void testFormatIpGeoJsonError() {
        String errorJson = "{\"success\":false,\"message\":\"Reserved IP address\"}";
        String formatted = NetworkUtils.formatIpGeoJson(errorJson);
        assertTrue(formatted.contains("Error: Reserved IP address"));
    }

    @Test
    public void testFormatIpGeoJsonWithoutAsn() {
        String sampleJson = "{\"ip\":\"8.8.8.8\",\"success\":true,"
                + "\"connection\":{\"isp\":\"Google LLC\",\"org\":\"Google LLC\"}}";
        String formatted = NetworkUtils.formatIpGeoJson(sampleJson);
        assertTrue(formatted.contains("ISP:          Google LLC"));
        assertFalse(formatted.contains("ASnull"));
    }

    @Test
    public void testWhoisValidation() {
        assertEquals("Please enter a domain or IP address.", NetworkUtils.whois(null));
        assertEquals("Please enter a domain or IP address.", NetworkUtils.whois(""));
        assertEquals("Please enter a domain or IP address.", NetworkUtils.whois("   "));
        assertTrue(NetworkUtils.whois("example.com; rm -rf").contains("Invalid host or IP"));
    }

    @Test
    public void testExtractReferralServer() {
        String whoisOutput = "domain: EXAMPLE.COM\nwhois: whois.iana.org\nstatus: active";
        assertEquals("whois.iana.org", NetworkUtils.extractReferralServer(whoisOutput));

        String whoisRefer = "domain: EXAMPLE.COM\nrefer: whois.verisign-grs.com\n";
        assertEquals("whois.verisign-grs.com", NetworkUtils.extractReferralServer(whoisRefer));

        String indented = "domain: EXAMPLE.COM\n   Registrar WHOIS Server: whois.example-registrar.com\n";
        assertEquals("whois.example-registrar.com", NetworkUtils.extractReferralServer(indented));

        String arin = "NetHandle: NET-8-8-8-0-2\nReferralServer: rwhois://rwhois.example.net:4321\n";
        assertNull(NetworkUtils.extractReferralServer(arin));

        String noRefer = "domain: EXAMPLE.COM\nstatus: active";
        assertNull(NetworkUtils.extractReferralServer(noRefer));
    }

    @Test
    public void testArpTableExecution() {
        String result = NetworkUtils.getArpTable();
        assertNotNull(result);
        assertTrue(result.contains("SYSTEM NEIGHBOR CACHE"));
        assertTrue(result.contains("REACHABLE LOCAL HOSTS (ACTIVE PROBE)"));
    }

    @Test
    public void testArpTableWithContextNull() {
        String result = NetworkUtils.getArpTable(null);
        assertNotNull(result);
        assertTrue(result.contains("SYSTEM NEIGHBOR CACHE"));
    }

    @Test
    public void testHttpInspectValidation() {
        assertEquals("Please enter a URL or host.", NetworkUtils.httpInspect(null));
        assertEquals("Please enter a URL or host.", NetworkUtils.httpInspect(""));
        assertEquals("Please enter a URL or host.", NetworkUtils.httpInspect("   "));
    }

    @Test
    public void testIpv4Conversion() {
        assertEquals(0xC0A80101L, NetworkUtils.ipv4ToLong("192.168.1.1"));
        assertEquals("192.168.1.1", NetworkUtils.longToIpv4(0xC0A80101L));
        assertEquals("0.0.0.0", NetworkUtils.longToIpv4(0));
        assertEquals("255.255.255.255", NetworkUtils.longToIpv4(0xFFFFFFFFL));
    }

    @Test
    public void testLanScanValidation() {
        assertTrue(NetworkUtils.scanLan("", 0).contains("Invalid timeout"));
        assertTrue(NetworkUtils.scanLan("192.168.1.0", 300).contains("Enter the subnet as CIDR"));
        assertTrue(NetworkUtils.scanLan("192.168.1.0/33", 300).contains("Invalid prefix"));
        assertTrue(NetworkUtils.scanLan("192.168.1.300/24", 300).contains("Invalid IPv4 address"));
        assertTrue(NetworkUtils.scanLan("10.0.0.0/16", 300).contains("Range too large"));
    }

    @Test
    public void testPingTcpValidation() {
        assertEquals("Invalid host. Only letters, digits, dots, hyphens, and colons are allowed, and it must not start with a hyphen.",
                NetworkUtils.pingTcp("-V", 443, 1, 1000));
        assertTrue(NetworkUtils.pingTcp("127.0.0.1", 0, 1, 1000).contains("Invalid port"));
        assertTrue(NetworkUtils.pingTcp("127.0.0.1", 443, 0, 1000).contains("Invalid count"));
        assertTrue(NetworkUtils.pingTcp("127.0.0.1", 443, 1, 50).contains("Invalid timeout"));
    }

    @Test
    public void testPingTcpOpenPort() throws Exception {
        try (java.net.ServerSocket server = new java.net.ServerSocket(0)) {
            Thread acceptor = new Thread(() -> {
                try (java.net.Socket client = server.accept()) {
                    // Accept and close.
                } catch (Exception ignored) {
                }
            });
            acceptor.start();
            String result = NetworkUtils.pingTcp("127.0.0.1", server.getLocalPort(), 1, 1000);
            assertTrue(result.contains("1/1 reachable"));
            assertTrue(result.contains("open"));
            acceptor.join(2000);
        }
    }

    @Test
    public void testPingHttpLocalServer() throws Exception {
        try (java.net.ServerSocket serverSocket = new java.net.ServerSocket(0)) {
            Thread serverThread = new Thread(() -> {
                try (java.net.Socket client = serverSocket.accept()) {
                    java.io.BufferedReader in = new java.io.BufferedReader(
                            new java.io.InputStreamReader(client.getInputStream()));
                    String line;
                    while ((line = in.readLine()) != null && !line.isEmpty()) {
                        // Read request headers.
                    }
                    java.io.OutputStream out = client.getOutputStream();
                    out.write(("HTTP/1.1 200 OK\r\nContent-Length: 2\r\n\r\nOK")
                            .getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    out.flush();
                } catch (Exception ignored) {
                }
            });
            serverThread.start();
            String result = NetworkUtils.pingHttp(
                    "http://127.0.0.1:" + serverSocket.getLocalPort() + "/", 1, 2);
            assertTrue(result.contains("1/1 responded"));
            assertTrue(result.contains("200"));
            serverThread.join(2000);
        }
    }

    @Test
    public void testSpeedTestLocalServer() throws Exception {
        byte[] body = new byte[100 * 1024];
        try (java.net.ServerSocket serverSocket = new java.net.ServerSocket(0)) {
            Thread serverThread = new Thread(() -> {
                try (java.net.Socket client = serverSocket.accept()) {
                    java.io.BufferedReader in = new java.io.BufferedReader(
                            new java.io.InputStreamReader(client.getInputStream()));
                    String line;
                    while ((line = in.readLine()) != null && !line.isEmpty()) {
                        // Read request headers.
                    }
                    java.io.OutputStream out = client.getOutputStream();
                    out.write(("HTTP/1.1 200 OK\r\nContent-Length: " + body.length + "\r\n\r\n")
                            .getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    out.write(body);
                    out.flush();
                } catch (Exception ignored) {
                }
            });
            serverThread.start();
            String result = NetworkUtils.speedTest(
                    "http://127.0.0.1:" + serverSocket.getLocalPort() + "/test");
            assertTrue(result.contains("Downloaded:"));
            assertTrue(result.contains("Mbps"));
            serverThread.join(2000);
        }
    }

    @Test
    public void testSpeedTestMultiLocalServer() throws Exception {
        byte[] body = new byte[50 * 1024];
        try (java.net.ServerSocket serverSocket = new java.net.ServerSocket(0)) {
            Thread serverThread = new Thread(() -> {
                for (int i = 0; i < 2; i++) {
                    try (java.net.Socket client = serverSocket.accept()) {
                        java.io.BufferedReader in = new java.io.BufferedReader(
                                new java.io.InputStreamReader(client.getInputStream()));
                        String line;
                        while ((line = in.readLine()) != null && !line.isEmpty()) {
                            // Read request headers.
                        }
                        java.io.OutputStream out = client.getOutputStream();
                        out.write(("HTTP/1.1 200 OK\r\nContent-Length: " + body.length + "\r\n\r\n")
                                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
                        out.write(body);
                        out.flush();
                    } catch (Exception ignored) {
                        return;
                    }
                }
            });
            serverThread.start();
            String result = NetworkUtils.speedTestMulti(
                    "http://127.0.0.1:" + serverSocket.getLocalPort() + "/test", 2, 3);
            assertTrue(result.contains("2 streams"));
            assertTrue(result.contains("Downloaded:"));
            assertTrue(result.contains("Mbps"));
            serverThread.join(2000);
        }
    }

    @Test
    public void testSsdpParsing() {
        String response = "HTTP/1.1 200 OK\r\n"
                + "SERVER: Test/1.0 UPnP/1.1 MiniUPnPd/2.0\r\n"
                + "ST: upnp:rootdevice\r\n"
                + "USN: uuid:test::upnp:rootdevice\r\n"
                + "LOCATION: http://192.168.1.1/desc.xml\r\n\r\n";
        assertEquals("Test/1.0 UPnP/1.1 MiniUPnPd/2.0",
                NetworkUtils.ssdpHeader(response, "server"));
        assertEquals("upnp:rootdevice", NetworkUtils.ssdpHeader(response, "ST"));
        String formatted = NetworkUtils.formatSsdpResponse(response, "192.168.1.1");
        assertTrue(formatted.contains("Device: 192.168.1.1"));
        assertTrue(formatted.contains("Location: http://192.168.1.1/desc.xml"));
    }

    @Test
    public void testHttpInspectExecution() throws Exception {
        java.net.ServerSocket serverSocket = new java.net.ServerSocket(0);
        int port = serverSocket.getLocalPort();
        Thread serverThread = new Thread(() -> {
            try (java.net.Socket client = serverSocket.accept()) {
                java.io.BufferedReader in = new java.io.BufferedReader(new java.io.InputStreamReader(client.getInputStream()));
                String line;
                while ((line = in.readLine()) != null && !line.isEmpty()) {
                    // read request headers
                }
                java.io.OutputStream out = client.getOutputStream();
                String response = "HTTP/1.1 200 OK\r\nX-Test-Header: NetworkToolsRule\r\nContent-Length: 2\r\n\r\nOK";
                out.write(response.getBytes());
                out.flush();
            } catch (Exception ignored) {
            }
        });
        serverThread.start();
        try {
            String result = NetworkUtils.httpInspect("http://127.0.0.1:" + port + "/test");
            assertTrue(result.contains("Response: 200"));
            assertTrue(result.contains("X-Test-Header: NetworkToolsRule"));
        } finally {
            serverSocket.close();
            serverThread.join(2000);
        }
    }
}
