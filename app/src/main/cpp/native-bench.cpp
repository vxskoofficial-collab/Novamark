#include <jni.h>
#include <cstdint>
#include <vector>
#include <algorithm>
#include <chrono>
#include <cmath>

extern "C" JNIEXPORT jdouble JNICALL
Java_com_novamark_MainActivity_nativeCpuScore(JNIEnv*, jobject) {
    constexpr int n = 1800000;
    volatile double sum = 0.0;
    auto start = std::chrono::steady_clock::now();
    for (int i = 1; i < n; ++i) sum += std::sqrt((double)i) * std::sin(i * 0.001);
    auto ms = std::chrono::duration<double, std::milli>(std::chrono::steady_clock::now()-start).count();
    return ms > 0 ? (n / ms) * 100.0 : 0.0;
}
extern "C" JNIEXPORT jdouble JNICALL
Java_com_novamark_MainActivity_nativeRamScore(JNIEnv*, jobject) {
    constexpr size_t count = 8 * 1024 * 1024;
    std::vector<uint32_t> a(count, 0x12345678), b(count);
    auto start = std::chrono::steady_clock::now();
    for (int pass=0; pass<3; ++pass) std::copy(a.begin(), a.end(), b.begin());
    auto sec = std::chrono::duration<double>(std::chrono::steady_clock::now()-start).count();
    return sec > 0 ? (double(count * sizeof(uint32_t) * 3) / sec / 1e9) : 0.0;
}
