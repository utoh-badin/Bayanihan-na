#include <jni.h>
#include <android/log.h>
#include <android/native_window.h>
#include <android/native_window_jni.h>

#include <cstddef>

#include "vulkan_engine.h"

#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, "IslaVulkan", __VA_ARGS__)

namespace {

isla::VulkanEngine& engine() {
    static isla::VulkanEngine instance;
    return instance;
}

void uploadFloats(JNIEnv* env, jfloatArray data, bool world) {
    if (!data) return;
    const jsize len = env->GetArrayLength(data);
    if (len <= 0) return;
    jfloat* ptr = env->GetFloatArrayElements(data, nullptr);
    if (!ptr) return;
    if (world) {
        engine().updateWorld(ptr, (size_t)len);
    } else {
        engine().updateScene(ptr, (size_t)len);
    }
    env->ReleaseFloatArrayElements(data, ptr, JNI_ABORT);
}

} // namespace

extern "C" {

JNIEXPORT void JNICALL
Java_com_example_vulkan_NativeVulkan_nativeSurfaceCreated(JNIEnv* env, jobject, jobject surface, jint width, jint height) {
    if (!surface) return;
    ANativeWindow* window = ANativeWindow_fromSurface(env, surface);
    if (!window) {
        LOGE("ANativeWindow_fromSurface returned null");
        return;
    }
    // VulkanEngine::start takes ownership of the ANativeWindow reference.
    engine().start(window, (int)width, (int)height);
}

JNIEXPORT void JNICALL
Java_com_example_vulkan_NativeVulkan_nativeSurfaceChanged(JNIEnv*, jobject, jint width, jint height) {
    engine().resize((int)width, (int)height);
}

JNIEXPORT void JNICALL
Java_com_example_vulkan_NativeVulkan_nativeSurfaceDestroyed(JNIEnv*, jobject) {
    engine().stop();
}

JNIEXPORT void JNICALL
Java_com_example_vulkan_NativeVulkan_nativeSetWorld(JNIEnv* env, jobject, jfloatArray data) {
    uploadFloats(env, data, true);
}

JNIEXPORT void JNICALL
Java_com_example_vulkan_NativeVulkan_nativeSetFrame(JNIEnv* env, jobject, jfloatArray data) {
    uploadFloats(env, data, false);
}

JNIEXPORT void JNICALL
Java_com_example_vulkan_NativeVulkan_nativeSetJoystick(JNIEnv*, jobject, jfloat x, jfloat y) {
    engine().setJoystick((float)x, (float)y);
}

JNIEXPORT void JNICALL
Java_com_example_vulkan_NativeVulkan_nativeOnTouch(JNIEnv*, jobject, jint action, jfloat x, jfloat y) {
    engine().onTouch((int)action, (float)x, (float)y);
}

JNIEXPORT void JNICALL
Java_com_example_vulkan_NativeVulkan_nativeSetCamera(JNIEnv*, jobject, jfloat yawRadians, jfloat orbitDelta) {
    engine().setCameraInput((float)yawRadians, (float)orbitDelta);
}

JNIEXPORT void JNICALL
Java_com_example_vulkan_NativeVulkan_nativeGetMetrics(JNIEnv* env, jobject, jfloatArray out) {
    if (!out || env->GetArrayLength(out) < 5) return;
    float m[5] = {60.f, 16.6f, 0.f, 0.f, 0.f};
    engine().getMetrics(m);
    env->SetFloatArrayRegion(out, 0, 5, m);
}

} // extern "C"
