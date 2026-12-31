#pragma once

#include <android/native_window.h>
#include <cstddef>
#include <memory>

namespace isla {

// Minimal mobile-safe Vulkan 1.1 diorama renderer.
// Owns a dedicated render thread that draws onto the supplied ANativeWindow.
class VulkanEngine {
public:
    VulkanEngine();
    ~VulkanEngine();

    VulkanEngine(const VulkanEngine&) = delete;
    VulkanEngine& operator=(const VulkanEngine&) = delete;

    // Takes ownership of `window` (acquired with ANativeWindow_fromSurface).
    // Releases it inside stop(). Safe to call repeatedly.
    void start(ANativeWindow* window, int width, int height);
    void stop();
    void resize(int width, int height);

    // Thread-safe scene uploads. Both copy the payload; `count` is the number of floats.
    void updateWorld(const float* data, size_t count);
    void updateScene(const float* data, size_t count);

    // Thread-safe lightweight input forwarding from Kotlin touch controls.
    void setJoystick(float x, float y);
    void onTouch(int action, float x, float y);
    void setCameraInput(float yawRadians, float orbitDelta);

    // out: [fps, frameMs, width, height, drawCalls]
    void getMetrics(float* out) const;

private:
    struct Impl;
    std::unique_ptr<Impl> mImpl;
};

} // namespace isla
