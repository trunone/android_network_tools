# Android Network Tools

A simple Android application providing various network diagnostic tools.

## Features

- **Local Network Information:** View detailed information about your device's network interfaces, IP addresses, and gateway.
- **Ping:** Test reachability with ICMP, a TCP connection to a chosen port, or an HTTP request, with customizable count and timeout.
- **Traceroute:** Trace the path packets take to a destination host with configurable max hops and timeout, using ICMP or a native UDP probe (IPv4).
- **ARP / Neighbor Discovery:** Inspect the neighbor cache when the OS allows it and probe the gateway for reachability. Note that Android 10+ blocks apps from reading the kernel ARP/neighbor cache, so MAC addresses are not available without root or Shizuku.
- **LAN Scan:** Sweep a local IPv4 subnet (or the current network) and list reachable hosts, reverse-DNS names, and latency.
- **Watcher:** Poll a host continuously and keep a timestamped up/down log. It runs as a foreground service with a notification, so it keeps monitoring when the screen is off, and can beep when the host goes down.
- **DNS Lookup:** Query DNS records to resolve hostnames to IP addresses.
- **Port Scanner:** Scan TCP ports on a target host within a configurable range and timeout.
- **Subnet Calculator:** Calculate network address, broadcast address, netmask, wildcard mask, and usable host IP ranges for IPv4 subnets.
- **Wake-on-LAN:** Send magic packets to remotely wake up devices on the local network.
- **IP Geolocation:** Find your public IP address or lookup geolocation details (country, city, region, coordinates, ISP, ASN, timezone) for any IP or hostname.
- **WHOIS Lookup:** Query WHOIS domain and IP registration information via port 43 with referral chasing.
- **HTTP Headers:** Inspect HTTP/HTTPS endpoint reachability, response latency, HTTP status code, and response headers.
- **Bonjour:** Browse common mDNS/Bonjour service types on the local network and resolve their host and port.
- **UPnP:** Discover UPnP/DLNA devices with an SSDP M-SEARCH.
- **Speed Test:** Measure multi-stream HTTP download throughput and time to first byte against a URL of your choice.
- **iPerf3:** Run a native TCP or UDP iPerf3 client against your own server, with configurable port, duration, streams, upload/download direction and UDP reporting (throughput, jitter, loss).
- **GeoPing:** Ping a host from several locations through the check-host.net service.
- **Wi-Fi:** Show the current connection and scan nearby access points (requires the location permission and location services, as Android requires for Wi-Fi scan results).
- **Share / Save:** Send the console output of any tool to another app, or save it as a text file with the system file picker.

All console output can be selected and copied.

**Permissions:**

- Android 17 (API 37) requires local network access for LAN scans, Bonjour/UPnP, Wake-on-LAN and pinging local addresses. The app requests it at startup.
- Wi-Fi scanning requires fine location and location services; the app asks only when the Wi-Fi screen is used.
- The background watcher asks for notification permission so its status is visible.

**Notes and limitations:**

- LAN Scan and the neighbor tools report reachability; Android does not expose MAC addresses or the kernel ARP table to apps.
- The Speed Test is a multi-stream HTTP download, not an iPerf client.
- UDP traceroute is implemented natively for IPv4; use ICMP for IPv6 destinations.
- The iPerf3 client is built from the bundled ESnet iPerf3 library and needs an iPerf3 server. UDP uses a 100 Mbps target rate; the server and path may limit it.
- Native code is licensed separately: iPerf3 is BSD-3-Clause (`app/src/main/cpp/iperf/LICENSE`).
- The Watcher uses a foreground service, so Android keeps it alive while the notification is present; stopping the notification stops the watcher.
- GeoPing uses the public check-host.net API and needs an internet connection.
- The app is designed for portrait phones; landscape is intentionally not supported because the console-heavy screens do not fit a short landscape window.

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
