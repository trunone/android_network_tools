#include <jni.h>

#include <csignal>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <string>

#include "iperf.h"
#include "iperf_api.h"

namespace {

std::string errorText(int rc, const std::string& captured) {
    std::string message = "iPerf3 failed";
    if (rc < 0) {
        message += ": ";
        message += iperf_strerror(i_errno);
    }
    if (!captured.empty()) {
        message += "\n";
        message += captured;
    }
    return message;
}

}  // namespace

extern "C" JNIEXPORT jstring JNICALL
Java_io_github_trunone_network_1tools_NetworkUtils_nativeIperfClient(
        JNIEnv* env, jclass, jstring host, jint port, jint duration, jint streams,
        jboolean reverse, jboolean udp) {
    const char* hostChars = env->GetStringUTFChars(host, nullptr);
    std::string server = hostChars != nullptr ? hostChars : "";
    if (hostChars != nullptr) {
        env->ReleaseStringUTFChars(host, hostChars);
    }
    if (server.empty()) {
        return env->NewStringUTF("ERROR:Please enter a server.");
    }

    struct iperf_test* test = iperf_new_test();
    if (test == nullptr) {
        return env->NewStringUTF("ERROR:Could not create the iPerf3 test.");
    }
    iperf_defaults(test);

    iperf_set_test_role(test, 'c');
    iperf_set_test_server_hostname(test, server.c_str());
    iperf_set_test_server_port(test, port > 0 && port <= 65535 ? port : 5201);
    iperf_set_test_duration(test, duration > 0 ? (duration > 60 ? 60 : duration) : 10);
    iperf_set_test_num_streams(test, streams > 0 ? (streams > 16 ? 16 : streams) : 1);
    iperf_set_test_reverse(test, reverse ? 1 : 0);
    iperf_set_test_json_output(test, 1);
    iperf_set_test_connect_timeout(test, 5000);
    set_protocol(test, udp ? Pudp : Ptcp);
    if (udp) {
        // The C API does not apply the CLI's UDP defaults, so set a target
        // rate and a datagram-sized block explicitly.
        iperf_set_test_rate(test, 100000000ULL);
        iperf_set_test_blksize(test, 1460);
    }

    char* capturedBuffer = nullptr;
    size_t capturedSize = 0;
    FILE* captured = open_memstream(&capturedBuffer, &capturedSize);
    if (captured != nullptr) {
        test->outfile = captured;
    }

    void (*previousSigpipe)(int) = signal(SIGPIPE, SIG_IGN);
    int rc = iperf_run_client(test);
    signal(SIGPIPE, previousSigpipe);

    std::string json;
    if (test->json_output_string != nullptr) {
        json = test->json_output_string;
    }

    std::string capturedText;
    if (captured != nullptr) {
        fflush(captured);
        if (capturedBuffer != nullptr) {
            capturedText.assign(capturedBuffer, capturedSize);
        }
        fclose(captured);
        test->outfile = stdout;
    }
    free(capturedBuffer);

    iperf_free_test(test);

    if (!json.empty()) {
        return env->NewStringUTF(json.c_str());
    }
    std::string error = "ERROR:" + errorText(rc, capturedText);
    return env->NewStringUTF(error.c_str());
}
