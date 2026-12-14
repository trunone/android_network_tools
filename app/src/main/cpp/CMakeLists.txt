cmake_minimum_required(VERSION 3.22.1)
project(networktools LANGUAGES C CXX)

set(IPERF_DIR ${CMAKE_CURRENT_SOURCE_DIR}/iperf)

add_library(iperf STATIC
        ${IPERF_DIR}/cjson.c
        ${IPERF_DIR}/iperf_api.c
        ${IPERF_DIR}/iperf_client_api.c
        ${IPERF_DIR}/iperf_error.c
        ${IPERF_DIR}/iperf_locale.c
        ${IPERF_DIR}/iperf_pthread.c
        ${IPERF_DIR}/iperf_sctp.c
        ${IPERF_DIR}/iperf_tcp.c
        ${IPERF_DIR}/iperf_udp.c
        ${IPERF_DIR}/iperf_auth.c
        ${IPERF_DIR}/iperf_server_api.c
        ${IPERF_DIR}/iperf_util.c
        ${IPERF_DIR}/iperf_time.c
        ${IPERF_DIR}/net.c
        ${IPERF_DIR}/tcp_info.c
        ${IPERF_DIR}/timer.c
        ${IPERF_DIR}/units.c
        ${IPERF_DIR}/dscp.c)
target_include_directories(iperf PUBLIC ${IPERF_DIR})
target_compile_features(iperf PRIVATE c_std_11)
target_compile_definitions(iperf PRIVATE _GNU_SOURCE)
target_compile_options(iperf PRIVATE -w)
target_link_libraries(iperf PUBLIC m)

add_library(networktools SHARED native-lib.cpp iperf-jni.cpp)

target_compile_features(networktools PRIVATE cxx_std_17)
target_compile_options(networktools PRIVATE -Wall -Wextra)
target_compile_definitions(networktools PRIVATE _GNU_SOURCE)

# Android 15+ requires 16 KB page-size compatible native libraries.
target_link_options(networktools PRIVATE "-Wl,-z,max-page-size=16384")

target_link_libraries(networktools PRIVATE iperf android log)
