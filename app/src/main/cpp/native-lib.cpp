#include <jni.h>
#include <android/log.h>
#include <android/multinetwork.h>

#include <arpa/inet.h>
#include <netdb.h>
#include <netinet/in.h>
#include <poll.h>
#include <sys/socket.h>
#include <linux/errqueue.h>
#include <unistd.h>

#include <cerrno>
#include <chrono>
#include <cstring>
#include <sstream>
#include <string>

#ifndef IP_RECVERR
#define IP_RECVERR 11
#endif

namespace {

constexpr int kIcmpTimeExceeded = 11;
constexpr int kIcmpDestinationUnreachable = 3;
constexpr int kIcmpPortUnreachable = 3;
constexpr int kProbePort = 33434;

std::string ipToString(const sockaddr* address) {
    char buffer[INET6_ADDRSTRLEN] = {0};
    if (address == nullptr) {
        return "";
    }
    if (address->sa_family == AF_INET) {
        const auto* v4 = reinterpret_cast<const sockaddr_in*>(address);
        inet_ntop(AF_INET, &v4->sin_addr, buffer, sizeof(buffer));
    } else if (address->sa_family == AF_INET6) {
        const auto* v6 = reinterpret_cast<const sockaddr_in6*>(address);
        inet_ntop(AF_INET6, &v6->sin6_addr, buffer, sizeof(buffer));
    }
    return std::string(buffer);
}

long elapsedMs(std::chrono::steady_clock::time_point start) {
    return static_cast<long>(std::chrono::duration_cast<std::chrono::milliseconds>(
            std::chrono::steady_clock::now() - start).count());
}

}  // namespace

extern "C" JNIEXPORT jstring JNICALL
Java_io_github_trunone_network_1tools_NetworkUtils_nativeUdpTraceroute(
        JNIEnv* env, jclass, jstring host, jint maxHops, jint timeoutMs,
        jlong networkHandle) {
    const char* hostChars = env->GetStringUTFChars(host, nullptr);
    std::string target = hostChars != nullptr ? hostChars : "";
    if (hostChars != nullptr) {
        env->ReleaseStringUTFChars(host, hostChars);
    }
    if (target.empty()) {
        return env->NewStringUTF("Please enter a host.");
    }
    if (maxHops < 1 || maxHops > 64) {
        maxHops = 30;
    }
    if (timeoutMs < 100) {
        timeoutMs = 1000;
    }

    addrinfo hints{};
    hints.ai_family = AF_INET;
    hints.ai_socktype = SOCK_DGRAM;
    addrinfo* resolved = nullptr;
    int lookup = getaddrinfo(target.c_str(), nullptr, &hints, &resolved);
    if (lookup != 0 || resolved == nullptr) {
        hints.ai_family = AF_INET6;
        addrinfo* v6 = nullptr;
        int v6Lookup = getaddrinfo(target.c_str(), nullptr, &hints, &v6);
        if (v6Lookup == 0 && v6 != nullptr) {
            freeaddrinfo(v6);
            return env->NewStringUTF(
                    "UDP traceroute currently supports IPv4 destinations. Use ICMP for IPv6.");
        }
        return env->NewStringUTF(("Unable to resolve host: " + target).c_str());
    }

    sockaddr_in destination{};
    std::memcpy(&destination, resolved->ai_addr, sizeof(sockaddr_in));
    freeaddrinfo(resolved);
    destination.sin_port = htons(kProbePort);

    std::ostringstream output;
    bool destinationReached = false;

    for (int ttl = 1; ttl <= maxHops && !destinationReached; ++ttl) {
        int fd = socket(AF_INET, SOCK_DGRAM, 0);
        if (fd < 0) {
            output << "UDP traceroute failed: " << std::strerror(errno) << "\n";
            break;
        }

        if (networkHandle != 0) {
            if (android_setsocknetwork(static_cast<net_handle_t>(networkHandle), fd) != 0) {
                __android_log_print(ANDROID_LOG_WARN, "UdpTraceroute",
                                    "android_setsocknetwork failed: %s", std::strerror(errno));
            }
        }

        int ttlValue = ttl;
        if (setsockopt(fd, IPPROTO_IP, IP_TTL, &ttlValue, sizeof(ttlValue)) != 0) {
            output << "UDP traceroute failed: " << std::strerror(errno) << "\n";
            close(fd);
            break;
        }
        int enabled = 1;
        setsockopt(fd, IPPROTO_IP, IP_RECVERR, &enabled, sizeof(enabled));

        timeval timeout{timeoutMs / 1000, (timeoutMs % 1000) * 1000};
        setsockopt(fd, SOL_SOCKET, SO_RCVTIMEO, &timeout, sizeof(timeout));

        if (connect(fd, reinterpret_cast<sockaddr*>(&destination), sizeof(destination)) != 0) {
            output << "UDP traceroute failed: " << std::strerror(errno) << "\n";
            close(fd);
            break;
        }

        const char payload[] = "networktools";
        auto start = std::chrono::steady_clock::now();
        ssize_t sent = send(fd, payload, sizeof(payload) - 1, 0);
        if (sent < 0) {
            if (errno == EACCES || errno == EPERM) {
                output << "UDP traceroute failed: " << std::strerror(errno)
                       << ". Check the local network permission.\n";
                close(fd);
                break;
            }
            output << ttl << "\t*\n";
            close(fd);
            continue;
        }

        bool hopFinished = false;
        while (!hopFinished) {
            pollfd descriptor{fd, POLLIN | POLLERR, 0};
            int ready = poll(&descriptor, 1, timeoutMs);
            if (ready <= 0) {
                break;
            }

            char control[1024];
            char data[2048];
            iovec iov{data, sizeof(data)};
            msghdr message{};
            message.msg_iov = &iov;
            message.msg_iovlen = 1;
            message.msg_control = control;
            message.msg_controllen = sizeof(control);

            ssize_t received = recvmsg(fd, &message, MSG_ERRQUEUE);
            if (received >= 0) {
                for (cmsghdr* cmsg = CMSG_FIRSTHDR(&message);
                     cmsg != nullptr;
                     cmsg = CMSG_NXTHDR(&message, cmsg)) {
                    if (cmsg->cmsg_level != IPPROTO_IP || cmsg->cmsg_type != IP_RECVERR) {
                        continue;
                    }
                    auto* error = reinterpret_cast<sock_extended_err*>(CMSG_DATA(cmsg));
                    sockaddr* offender = SO_EE_OFFENDER(error);
                    std::string offenderIp = ipToString(offender);
                    long rtt = elapsedMs(start);

                    if (error->ee_origin == SO_EE_ORIGIN_ICMP) {
                        if (error->ee_type == kIcmpTimeExceeded) {
                            output << ttl << "\t" << offenderIp << "\t" << rtt << " ms\n";
                            hopFinished = true;
                        } else if (error->ee_type == kIcmpDestinationUnreachable) {
                            output << ttl << "\t" << offenderIp << "\t" << rtt << " ms\n";
                            if (error->ee_code == kIcmpPortUnreachable) {
                                output << "Destination reached.\n";
                                destinationReached = true;
                            } else {
                                output << "Destination unreachable (code "
                                       << static_cast<int>(error->ee_code) << ").\n";
                            }
                            hopFinished = true;
                        }
                    } else if (error->ee_origin == SO_EE_ORIGIN_LOCAL) {
                        output << "UDP traceroute failed: " << std::strerror(error->ee_errno)
                               << "\n";
                        hopFinished = true;
                        destinationReached = true;
                    }
                    break;
                }
                if (hopFinished) {
                    break;
                }
            }

            ssize_t dataReceived = recv(fd, data, sizeof(data), MSG_DONTWAIT);
            if (dataReceived >= 0) {
                output << ttl << "\t" << ipToString(
                        reinterpret_cast<sockaddr*>(&destination)) << "\t"
                       << elapsedMs(start) << " ms\n";
                output << "Destination reached.\n";
                destinationReached = true;
                hopFinished = true;
            } else {
                // No ICMP error and no UDP response: wait for the next event
                // or the timeout.
                break;
            }
        }

        if (!hopFinished) {
            output << ttl << "\t*\n";
        }
        close(fd);
    }

    return env->NewStringUTF(output.str().c_str());
}
