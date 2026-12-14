# Android Network Tools

A simple Android application providing various network diagnostic tools.

## Features

- **Local Network Information:** View detailed information about your device's network interfaces, IP addresses, and gateway.
- **Ping:** Test reachability with ICMP, a TCP connection to a chosen port, or an HTTP request, with customizable count and timeout.
- **Traceroute:** Trace the path packets take to a destination host with configurable max hops and timeout.
- **ARP / Neighbor Discovery:** Inspect the neighbor cache when the OS allows it and probe the gateway for reachability. Note that Android 10+ blocks apps from reading the kernel ARP/neighbor cache, so MAC addresses are not available without root or Shizuku.
- **LAN Scan:** Sweep a local IPv4 subnet (or the current network) and list reachable hosts, reverse-DNS names, and latency.
- **Watcher:** Poll a host continuously and keep a timestamped up/down log while the screen is open.
- **DNS Lookup:** Query DNS records to resolve hostnames to IP addresses.
- **Port Scanner:** Scan TCP ports on a target host within a configurable range and timeout.
- **Subnet Calculator:** Calculate network address, broadcast address, netmask, wildcard mask, and usable host IP ranges for IPv4 subnets.
- **Wake-on-LAN:** Send magic packets to remotely wake up devices on the local network.
- **IP Geolocation:** Find your public IP address or lookup geolocation details (country, city, region, coordinates, ISP, ASN, timezone) for any IP or hostname.
- **WHOIS Lookup:** Query WHOIS domain and IP registration information via port 43 with referral chasing.
- **HTTP Headers:** Inspect HTTP/HTTPS endpoint reachability, response latency, HTTP status code, and response headers.
- **Bonjour:** Browse common mDNS/Bonjour service types on the local network and resolve their host and port.
- **UPnP:** Discover UPnP/DLNA devices with an SSDP M-SEARCH.
- **Speed Test:** Measure HTTP download throughput and time to first byte against a URL of your choice.
- **GeoPing:** Ping a host from several locations through the check-host.net service.
- **Wi-Fi:** Show the current connection and scan nearby access points (requires the location permission and location services, as Android requires for Wi-Fi scan results).
- **Share:** Send the console output of any tool to another app.

All console output can be selected and copied, and the toolbar share action sends the current result as plain text.

**Notes and limitations:**

- LAN Scan and the neighbor tools report reachability; Android does not expose MAC addresses or the kernel ARP table to apps.
- The Speed Test is a single HTTP download, not an iPerf client.
- The Watcher runs while its screen is open; it does not start a background service.
- GeoPing uses the public check-host.net API and needs an internet connection.

## Tech Stack

- **Language:** Java
- **UI Framework:** Android Material Design 3
- **Build System:** Gradle

## Build and test

```bash
./gradlew assembleDebug        # debug APK
./gradlew testDebugUnitTest    # JVM unit tests
./gradlew lintDebug            # Android lint
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## License

This project is released under the Unlicense. See the [LICENSE](LICENSE) file for details.
