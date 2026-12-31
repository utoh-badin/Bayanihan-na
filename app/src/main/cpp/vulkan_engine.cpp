#define VK_USE_PLATFORM_ANDROID_KHR 1
#include "vulkan_engine.h"

#include <android/log.h>
#include <vulkan/vulkan.h>

#include <algorithm>
#include <atomic>
#include <chrono>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <mutex>
#include <thread>
#include <vector>

#include "shaders_gen.h"

#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, "IslaVulkan", __VA_ARGS__)
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, "IslaVulkan", __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, "IslaVulkan", __VA_ARGS__)

namespace isla {
namespace {

constexpr float kPi = 3.14159265358979323846f;
constexpr float kDeg2Rad = kPi / 180.0f;
constexpr float kRad2Deg = 180.0f / kPi;

// Phase ordinals mirror Kotlin GamePhase.
constexpr int kPhaseIntro = 0;
constexpr int kPhaseCreator = 1;
constexpr int kPhaseTransition = 2;
constexpr int kPhasePlay = 3;
constexpr int kPhaseHouseInterior = 4;
constexpr int kPhaseTownPlaza = 5;
constexpr int kPhaseTownSpoke = 6;

// ---------------------------------------------------------------------------
// Small math helpers (column-major 4x4 matrices, Vulkan clip space)
// ---------------------------------------------------------------------------

struct Vec3 {
    float x, y, z;
};

struct Vec4 {
    float x, y, z, w;
};

struct Mat4 {
    float m[16];
};

inline Vec3 v3(float x, float y, float z) { return Vec3{x, y, z}; }
inline Vec4 v4(float r, float g, float b, float a = 1.f) { return Vec4{r, g, b, a}; }
inline Vec4 rgb(const float* p) { return Vec4{p[0], p[1], p[2], 1.f}; }

inline Vec3 operator+(const Vec3& a, const Vec3& b) { return Vec3{a.x + b.x, a.y + b.y, a.z + b.z}; }
inline Vec3 operator-(const Vec3& a, const Vec3& b) { return Vec3{a.x - b.x, a.y - b.y, a.z - b.z}; }
inline Vec3 operator*(const Vec3& a, float s) { return Vec3{a.x * s, a.y * s, a.z * s}; }
inline float dot3(const Vec3& a, const Vec3& b) { return a.x * b.x + a.y * b.y + a.z * b.z; }
inline Vec3 cross3(const Vec3& a, const Vec3& b) {
    return Vec3{a.y * b.z - a.z * b.y, a.z * b.x - a.x * b.z, a.x * b.y - a.y * b.x};
}
inline Vec3 normalize3(const Vec3& a) {
    float len = sqrtf(dot3(a, a));
    return len > 1e-6f ? Vec3{a.x / len, a.y / len, a.z / len} : Vec3{0.f, 1.f, 0.f};
}
inline Vec4 mix4(const Vec4& a, const Vec4& b, float t) {
    return Vec4{a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t, a.z + (b.z - a.z) * t, a.w + (b.w - a.w) * t};
}
inline Vec4 scale4(const Vec4& a, float s) { return Vec4{a.x * s, a.y * s, a.z * s, a.w}; }

// Column-major: r.m[col * 4 + row].
inline Mat4 matIdentity() {
    Mat4 r{};
    r.m[0] = r.m[5] = r.m[10] = r.m[15] = 1.f;
    return r;
}

inline Mat4 matMul(const Mat4& a, const Mat4& b) {
    Mat4 r{};
    for (int col = 0; col < 4; ++col) {
        for (int row = 0; row < 4; ++row) {
            float s = 0.f;
            for (int k = 0; k < 4; ++k) {
                s += a.m[k * 4 + row] * b.m[col * 4 + k];
            }
            r.m[col * 4 + row] = s;
        }
    }
    return r;
}

inline Mat4 matTranslate(float x, float y, float z) {
    Mat4 r = matIdentity();
    r.m[12] = x;
    r.m[13] = y;
    r.m[14] = z;
    return r;
}

inline Mat4 matScale(float x, float y, float z) {
    Mat4 r = matIdentity();
    r.m[0] = x;
    r.m[5] = y;
    r.m[10] = z;
    return r;
}

inline Mat4 matRotY(float deg) {
    Mat4 r = matIdentity();
    float a = deg * kDeg2Rad;
    float c = cosf(a), s = sinf(a);
    r.m[0] = c;
    r.m[2] = -s;
    r.m[8] = s;
    r.m[10] = c;
    return r;
}

// Right-handed perspective mapped to Vulkan clip space (y down, depth 0..1).
inline Mat4 matPerspective(float fovYDeg, float aspect, float nearZ, float farZ) {
    Mat4 r{};
    float f = 1.0f / tanf(fovYDeg * 0.5f * kDeg2Rad);
    r.m[0] = f / aspect;
    r.m[5] = -f;
    r.m[10] = farZ / (nearZ - farZ);
    r.m[11] = -1.0f;
    r.m[14] = -(farZ * nearZ) / (farZ - nearZ);
    return r;
}

inline Mat4 matLookAt(const Vec3& eye, const Vec3& target, const Vec3& up) {
    Vec3 f = normalize3(target - eye);
    Vec3 s = normalize3(cross3(f, up));
    Vec3 u = cross3(s, f);
    Mat4 r{};
    r.m[0] = s.x;
    r.m[1] = u.x;
    r.m[2] = -f.x;
    r.m[3] = 0.f;
    r.m[4] = s.y;
    r.m[5] = u.y;
    r.m[6] = -f.y;
    r.m[7] = 0.f;
    r.m[8] = s.z;
    r.m[9] = u.z;
    r.m[10] = -f.z;
    r.m[11] = 0.f;
    r.m[12] = -dot3(s, eye);
    r.m[13] = -dot3(u, eye);
    r.m[14] = dot3(f, eye);
    r.m[15] = 1.f;
    return r;
}

// ---------------------------------------------------------------------------
// Vertex + mesh builders
// ---------------------------------------------------------------------------

struct Vertex {
    float px, py, pz;
    float nx, ny, nz;
    float r, g, b, a;
};
static_assert(sizeof(Vertex) == 40, "Vertex must stay tightly packed (10 floats)");

void pushV(std::vector<Vertex>& out, const Vec3& p, const Vec3& n, const Vec4& c) {
    out.push_back(Vertex{p.x, p.y, p.z, n.x, n.y, n.z, c.x, c.y, c.z, c.w});
}

void addTriFlat(std::vector<Vertex>& out, const Vec3& a, const Vec3& b, const Vec3& c, const Vec4& col, const Vec3& center) {
    Vec3 n = normalize3(cross3(b - a, c - a));
    Vec3 centroid{(a.x + b.x + c.x) / 3.f, (a.y + b.y + c.y) / 3.f, (a.z + b.z + c.z) / 3.f};
    if (dot3(n, centroid - center) < 0.f) {
        n = n * -1.f;
    }
    pushV(out, a, n, col);
    pushV(out, b, n, col);
    pushV(out, c, n, col);
}

void addQuadFlat(std::vector<Vertex>& out, const Vec3& a, const Vec3& b, const Vec3& c, const Vec3& d, const Vec4& col, const Vec3& center) {
    addTriFlat(out, a, b, c, col, center);
    addTriFlat(out, a, c, d, col, center);
}

std::vector<Vertex> buildCube() {
    std::vector<Vertex> out;
    out.reserve(36);
    const Vec4 w = v4(1.f, 1.f, 1.f);
    const Vec3 cen = v3(0.f, 0.5f, 0.f);
    auto P = [](float x, float y, float z) { return v3(x, y, z); };
    const float h = 0.5f;
    addQuadFlat(out, P(-h, 0, h), P(h, 0, h), P(h, 1, h), P(-h, 1, h), w, cen);       // front (+z)
    addQuadFlat(out, P(h, 0, -h), P(-h, 0, -h), P(-h, 1, -h), P(h, 1, -h), w, cen);  // back (-z)
    addQuadFlat(out, P(h, 0, h), P(h, 0, -h), P(h, 1, -h), P(h, 1, h), w, cen);      // right (+x)
    addQuadFlat(out, P(-h, 0, -h), P(-h, 0, h), P(-h, 1, h), P(-h, 1, -h), w, cen);  // left (-x)
    addQuadFlat(out, P(-h, 1, h), P(h, 1, h), P(h, 1, -h), P(-h, 1, -h), w, cen);    // top (+y)
    addQuadFlat(out, P(-h, 0, -h), P(h, 0, -h), P(h, 0, h), P(-h, 0, h), w, cen);    // bottom (-y)
    return out;
}

std::vector<Vertex> buildPyramid() {
    std::vector<Vertex> out;
    out.reserve(30);
    const Vec4 w = v4(1.f, 1.f, 1.f);
    const Vec3 cen = v3(0.f, 0.3f, 0.f);
    const Vec3 a = v3(-0.5f, 0.f, -0.5f), b = v3(0.5f, 0.f, -0.5f);
    const Vec3 c = v3(0.5f, 0.f, 0.5f), d = v3(-0.5f, 0.f, 0.5f);
    const Vec3 apex = v3(0.f, 1.f, 0.f);
    addTriFlat(out, a, b, apex, w, cen);
    addTriFlat(out, b, c, apex, w, cen);
    addTriFlat(out, c, d, apex, w, cen);
    addTriFlat(out, d, a, apex, w, cen);
    addQuadFlat(out, a, d, c, b, w, cen);
    return out;
}

std::vector<Vertex> buildCylinder() {
    const int N = 12;
    std::vector<Vertex> out;
    out.reserve(N * 12);
    const Vec4 w = v4(1.f, 1.f, 1.f);
    const float r = 0.5f;
    const Vec3 up = v3(0.f, 1.f, 0.f);
    const Vec3 down = v3(0.f, -1.f, 0.f);
    for (int i = 0; i < N; ++i) {
        float a0 = 2.f * kPi * (float)i / (float)N;
        float a1 = 2.f * kPi * (float)(i + 1) / (float)N;
        float c0 = cosf(a0), s0 = sinf(a0), c1 = cosf(a1), s1 = sinf(a1);
        Vec3 n0 = v3(c0, 0.f, s0), n1 = v3(c1, 0.f, s1);
        Vec3 b0 = v3(r * c0, 0.f, r * s0), b1 = v3(r * c1, 0.f, r * s1);
        Vec3 t0 = v3(r * c0, 1.f, r * s0), t1 = v3(r * c1, 1.f, r * s1);
        pushV(out, b0, n0, w);
        pushV(out, b1, n1, w);
        pushV(out, t1, n1, w);
        pushV(out, b0, n0, w);
        pushV(out, t1, n1, w);
        pushV(out, t0, n0, w);
        pushV(out, v3(0.f, 1.f, 0.f), up, w);
        pushV(out, t0, up, w);
        pushV(out, t1, up, w);
        pushV(out, v3(0.f, 0.f, 0.f), down, w);
        pushV(out, b1, down, w);
        pushV(out, b0, down, w);
    }
    return out;
}

std::vector<Vertex> buildSphere() {
    const int LAT = 8;
    const int LON = 12;
    std::vector<Vertex> out;
    out.reserve(LAT * LON * 6);
    const Vec4 w = v4(1.f, 1.f, 1.f);
    auto sp = [](int lat, int lon) {
        float theta = kPi * (float)lat / (float)8;
        float phi = 2.f * kPi * (float)lon / (float)12;
        return v3(sinf(theta) * cosf(phi), cosf(theta), sinf(theta) * sinf(phi));
    };
    auto spPos = [](const Vec3& n) { return v3(n.x * 0.5f, n.y * 0.5f, n.z * 0.5f); };
    for (int i = 0; i < LAT; ++i) {
        for (int j = 0; j < LON; ++j) {
            Vec3 n00 = sp(i, j), n01 = sp(i, j + 1), n10 = sp(i + 1, j), n11 = sp(i + 1, j + 1);
            Vec3 p00 = spPos(n00), p01 = spPos(n01), p10 = spPos(n10), p11 = spPos(n11);
            pushV(out, p00, n00, w);
            pushV(out, p10, n10, w);
            pushV(out, p11, n11, w);
            pushV(out, p00, n00, w);
            pushV(out, p11, n11, w);
            pushV(out, p01, n01, w);
        }
    }
    return out;
}

std::vector<Vertex> buildPlane() {
    std::vector<Vertex> out;
    const Vec4 w = v4(1.f, 1.f, 1.f);
    const Vec3 n = v3(0.f, 1.f, 0.f);
    auto P = [](float x, float z) { return v3(x, 0.f, z); };
    pushV(out, P(-0.5f, -0.5f), n, w);
    pushV(out, P(0.5f, -0.5f), n, w);
    pushV(out, P(0.5f, 0.5f), n, w);
    pushV(out, P(-0.5f, -0.5f), n, w);
    pushV(out, P(0.5f, 0.5f), n, w);
    pushV(out, P(-0.5f, 0.5f), n, w);
    return out;
}

// ---------------------------------------------------------------------------
// Scene state parsed from Kotlin snapshots
// ---------------------------------------------------------------------------

struct NpcDraw {
    int id = 0;
    float x = 0.f, z = 0.f;
    float facingDeg = 0.f;
    float moving = 0.f, walkCycle = 0.f, hidden = 0.f;
    float r = 0.8f, g = 0.6f, b = 0.4f;
};

struct JeepDraw {
    int isCurrent = 0;
    float x = 0.f, z = 0.f;
    float r = 0.06f, g = 0.65f, b = 0.65f;
    float ar = 0.98f, ag = 0.75f, ab = 0.14f;
};

struct VehicleDraw {
    int isTricycle = 0;
    float x = 0.f, z = 0.f, speed = 0.f;
    float pr = 0.8f, pg = 0.3f, pb = 0.3f;
    float ar = 0.95f, ag = 0.8f, ab = 0.3f;
    float rr = 0.9f, rg = 0.9f, rb = 0.85f;
};

struct ItemDraw {
    int kind = 0;
    float x = 0.f, z = 0.f;
    int active = 0;
};

struct BuildingDraw {
    int kind = 0;
    float x = 0.f, z = 0.f, scale = 1.f;
    float pr = 0.2f, pg = 0.6f, pb = 0.55f;
    float ar = 0.9f, ag = 0.3f, ab = 0.3f;
};

struct TreeDraw {
    int kind = 0;
    float x = 0.f, z = 0.f, scale = 1.f;
    float r = 0.3f, g = 0.68f, b = 0.3f;
    int hasMangoes = 0;
};

struct FrameState {
    int phase = kPhaseIntro;
    float playerX = 0.f, playerZ = -14.2f;
    float playerFacing = 0.f; // radians
    float playerMoving = 0.f, playerWalkCycle = 0.f, playerHopTimer = 0.f;
    float camX = 0.f, camZ = -14.2f, cameraYaw = 0.f;
    float bayanihan = 50.f, elapsedTime = 0.f;
    float houseX = -14.6f, houseZ = 4.2f, houseYawDeg = 0.f;
    float houseTier = 1.f, houseHalfW = 2.15f, houseHalfD = 1.95f;
    float housePosteStyle = 1.f, houseEditMode = 0.f;
    float grass[3] = {0.62f, 0.88f, 0.54f};
    float grassAlt[3] = {0.55f, 0.84f, 0.48f};
    float shore[3] = {0.96f, 0.87f, 0.67f};
    float water[3] = {0.24f, 0.74f, 0.89f};
    float waterDeep[3] = {0.05f, 0.48f, 0.63f};
    float sky[3] = {0.87f, 0.95f, 1.0f};
    float skin[3] = {0.78f, 0.53f, 0.35f};
    float top[3] = {0.91f, 0.36f, 0.33f};
    float bottom[3] = {0.08f, 0.57f, 0.61f};
    float hair[3] = {0.14f, 0.09f, 0.08f};
    float accent[3] = {0.96f, 0.79f, 0.36f};
    float creatorYaw = 0.25f; // radians
    std::vector<NpcDraw> npcs;
    std::vector<JeepDraw> jeeps;
    std::vector<VehicleDraw> vehicles;
    std::vector<ItemDraw> items;
};

struct WorldData {
    float roadZ = -18.5f;
    float plazaZ = 1.5f;
    float grass[3] = {0.62f, 0.88f, 0.54f};
    float grassAlt[3] = {0.55f, 0.84f, 0.48f};
    float shore[3] = {0.96f, 0.87f, 0.67f};
    float water[3] = {0.24f, 0.74f, 0.89f};
    float waterDeep[3] = {0.05f, 0.48f, 0.63f};
    std::vector<BuildingDraw> buildings;
    std::vector<TreeDraw> trees;
};

bool readBlock(const std::vector<float>& d, size_t& i, float* out, size_t n) {
    if (i + n > d.size()) return false;
    std::memcpy(out, d.data() + i, n * sizeof(float));
    i += n;
    return true;
}

void parseWorld(const std::vector<float>& d, WorldData& w) {
    w = WorldData();
    if (d.size() < 19) return;
    size_t i = 0;
    float h[19];
    std::memcpy(h, d.data(), sizeof(h));
    i = 19;
    w.roadZ = h[0];
    w.plazaZ = h[1];
    int bCount = std::clamp((int)lroundf(h[2]), 0, 512);
    int tCount = std::clamp((int)lroundf(h[3]), 0, 1024);
    for (int k = 0; k < 3; ++k) {
        w.grass[k] = h[4 + k];
        w.grassAlt[k] = h[7 + k];
        w.shore[k] = h[10 + k];
        w.water[k] = h[13 + k];
        w.waterDeep[k] = h[16 + k];
    }
    for (int n = 0; n < bCount; ++n) {
        float r[10];
        if (!readBlock(d, i, r, 10)) break;
        BuildingDraw b;
        b.kind = (int)lroundf(r[0]);
        b.x = r[1];
        b.z = r[2];
        b.scale = r[3];
        b.pr = r[4];
        b.pg = r[5];
        b.pb = r[6];
        b.ar = r[7];
        b.ag = r[8];
        b.ab = r[9];
        w.buildings.push_back(b);
    }
    for (int n = 0; n < tCount; ++n) {
        float r[8];
        if (!readBlock(d, i, r, 8)) break;
        TreeDraw t;
        t.kind = (int)lroundf(r[0]);
        t.x = r[1];
        t.z = r[2];
        t.scale = r[3];
        t.r = r[4];
        t.g = r[5];
        t.b = r[6];
        t.hasMangoes = r[7] > 0.5f ? 1 : 0;
        w.trees.push_back(t);
    }
}

void parseFrame(const std::vector<float>& d, FrameState& f) {
    f = FrameState();
    if (d.size() < 54) return;
    float h[54];
    std::memcpy(h, d.data(), sizeof(h));
    size_t i = 54;
    f.phase = std::clamp((int)lroundf(h[0]), 0, 6);
    f.playerX = h[1];
    f.playerZ = h[2];
    f.playerFacing = h[3];
    f.playerMoving = h[4];
    f.playerWalkCycle = h[5];
    f.playerHopTimer = h[6];
    f.camX = h[7];
    f.camZ = h[8];
    f.cameraYaw = h[9];
    f.bayanihan = h[10];
    f.elapsedTime = h[11];
    f.houseX = h[12];
    f.houseZ = h[13];
    f.houseYawDeg = h[14];
    f.houseTier = h[15];
    f.houseHalfW = h[16];
    f.houseHalfD = h[17];
    f.housePosteStyle = h[18];
    f.houseEditMode = h[19];
    for (int k = 0; k < 3; ++k) {
        f.grass[k] = h[20 + k];
        f.grassAlt[k] = h[23 + k];
        f.shore[k] = h[26 + k];
        f.water[k] = h[29 + k];
        f.waterDeep[k] = h[32 + k];
        f.sky[k] = h[35 + k];
        f.skin[k] = h[38 + k];
        f.top[k] = h[41 + k];
        f.bottom[k] = h[44 + k];
        f.hair[k] = h[47 + k];
        f.accent[k] = h[50 + k];
    }
    f.creatorYaw = h[53];

    auto readCount = [&](int lo, int hi) -> int {
        float v = 0.f;
        if (!readBlock(d, i, &v, 1)) return 0;
        return std::clamp((int)lroundf(v), lo, hi);
    };

    const int npcCount = readCount(0, 32);
    for (int n = 0; n < npcCount; ++n) {
        float r[10];
        if (!readBlock(d, i, r, 10)) break;
        NpcDraw c;
        c.id = (int)lroundf(r[0]);
        c.x = r[1];
        c.z = r[2];
        c.facingDeg = r[3];
        c.moving = r[4];
        c.walkCycle = r[5];
        c.hidden = r[6];
        c.r = r[7];
        c.g = r[8];
        c.b = r[9];
        f.npcs.push_back(c);
    }

    const int jeepCount = readCount(0, 32);
    for (int n = 0; n < jeepCount; ++n) {
        float r[9];
        if (!readBlock(d, i, r, 9)) break;
        JeepDraw j;
        j.isCurrent = (int)lroundf(r[0]);
        j.x = r[1];
        j.z = r[2];
        j.r = r[3];
        j.g = r[4];
        j.b = r[5];
        j.ar = r[6];
        j.ag = r[7];
        j.ab = r[8];
        f.jeeps.push_back(j);
    }

    const int vehicleCount = readCount(0, 32);
    for (int n = 0; n < vehicleCount; ++n) {
        float r[13];
        if (!readBlock(d, i, r, 13)) break;
        VehicleDraw v;
        v.isTricycle = (int)lroundf(r[0]);
        v.x = r[1];
        v.z = r[2];
        v.speed = r[3];
        v.pr = r[4];
        v.pg = r[5];
        v.pb = r[6];
        v.ar = r[7];
        v.ag = r[8];
        v.ab = r[9];
        v.rr = r[10];
        v.rg = r[11];
        v.rb = r[12];
        f.vehicles.push_back(v);
    }

    const int itemCount = readCount(0, 96);
    for (int n = 0; n < itemCount; ++n) {
        float r[4];
        if (!readBlock(d, i, r, 4)) break;
        ItemDraw it;
        it.kind = (int)lroundf(r[0]);
        it.x = r[1];
        it.z = r[2];
        it.active = r[3] > 0.5f ? 1 : 0;
        f.items.push_back(it);
    }
}

// ---------------------------------------------------------------------------
// GPU layouts
// ---------------------------------------------------------------------------

// Vertex colors are pre-baked in the theme palette (converted from sRGB to linear on upload).
constexpr VkFormat kSwapchainFormatPreferred = VK_FORMAT_B8G8R8A8_UNORM;

enum MeshId {
    kMeshCube = 0,
    kMeshPyramid,
    kMeshCylinder,
    kMeshSphere,
    kMeshPlane,
    kMeshTerrain,
    kMeshCount,
};

struct SceneUbo {
    float viewProj[16];
    float sunDir[4];
    float fogColor[4];
    float skyAmbient[4];
    float groundAmbient[4];
    float sunColor[4];
    float cameraPos[4];
    float params[4];
};
static_assert(sizeof(SceneUbo) == 176, "SceneUbo must match std140 uniform block");

struct PushConstants {
    float model[16];
    float tint[4];
};
static_assert(sizeof(PushConstants) == 80, "PushConstants layout must match shader");

struct CameraData {
    Mat4 vp;
    Vec3 eye;
};

CameraData computeCamera(const FrameState& fs, uint32_t w, uint32_t h) {
    const float fov = 34.f;
    const float nearZ = 1.0f;
    const float farZ = 140.f;
    Mat4 view;
    Vec3 eye;
    switch (fs.phase) {
    case kPhaseIntro:
        eye = v3(6.8f, 3.85f, 12.2f);
        view = matLookAt(eye, v3(-0.2f, 1.65f, -0.8f), v3(0.f, 1.f, 0.f));
        break;
    case kPhaseCreator: {
        const bool wide = w > h;
        const float offsetX = wide ? 1.35f : 0.0f;
        const float targetY = wide ? 1.02f : 0.25f;
        const float camZ = wide ? 6.15f : 6.6f;
        eye = v3(offsetX, targetY + 0.92f, camZ);
        view = matLookAt(eye, v3(offsetX, targetY + 0.28f, 0.f), v3(0.f, 1.f, 0.f));
        break;
    }
    case kPhaseHouseInterior: {
        const float lookX = fs.playerX * 0.22f;
        const float lookZ = fs.playerZ * 0.14f - 0.15f;
        eye = v3(lookX + 1.8f, 12.2f, lookZ + 14.4f);
        view = matLookAt(eye, v3(lookX, 0.9f, lookZ), v3(0.f, 1.f, 0.f));
        break;
    }
    case kPhaseTownPlaza: {
        const float lookX = fs.playerX * 0.30f;
        const float lookZ = fs.playerZ * 0.25f;
        eye = v3(lookX, 14.5f, lookZ + 17.6f);
        view = matLookAt(eye, v3(lookX, 0.7f, lookZ), v3(0.f, 1.f, 0.f));
        break;
    }
    default:
        // Fixed 3/4 isometric diorama camera (PLAY / TRANSITION / TOWN_SPOKE)
        eye = v3(fs.camX, 14.6f, fs.camZ + 20.6f);
        view = matLookAt(eye, v3(fs.camX, 0.55f, fs.camZ - 0.8f), v3(0.f, 1.f, 0.f));
        break;
    }
    const float aspect = (float)w / (float)std::max(1u, h);
    Mat4 proj = matPerspective(fov, aspect, nearZ, farZ);
    CameraData out;
    out.vp = matMul(proj, view);
    out.eye = eye;
    return out;
}

Vec4 terrainColor(const WorldData& w, float x, float z) {
    const Vec4 grass = rgb(w.grass);
    const Vec4 alt = rgb(w.grassAlt);
    const Vec4 shore = rgb(w.shore);
    float k = (sinf(x * 0.23f + 1.1f) * sinf(z * 0.19f + 0.6f) * 0.5f + 0.5f) * 0.75f;
    Vec4 c = mix4(grass, alt, k);
    float shoreBand = 0.f;
    if (z > 11.0f) shoreBand = std::min(1.f, (z - 11.0f) / 2.2f);
    c = mix4(c, shore, shoreBand);
    float edge = std::max(std::fabs(x), std::fabs(z - 2.f));
    if (edge > 30.f) {
        c = mix4(c, scale4(alt, 0.88f), std::min(1.f, (edge - 30.f) / 16.f));
    }
    return c;
}

std::vector<Vertex> buildTerrain(const WorldData& w) {
    const int NX = 32;
    const int NZ = 24;
    const float x0 = -46.f, x1 = 46.f;
    const float z0 = -32.f, z1 = 36.f;
    std::vector<Vertex> verts;
    verts.reserve((size_t)NX * NZ * 6);
    const Vec3 n = v3(0.f, 1.f, 0.f);
    auto at = [&](int ix, int iz) {
        return v3(
            x0 + (x1 - x0) * (float)ix / (float)NX,
            0.f,
            z0 + (z1 - z0) * (float)iz / (float)NZ);
    };
    for (int iz = 0; iz < NZ; ++iz) {
        for (int ix = 0; ix < NX; ++ix) {
            Vec3 p00 = at(ix, iz), p10 = at(ix + 1, iz), p01 = at(ix, iz + 1), p11 = at(ix + 1, iz + 1);
            Vec4 c00 = terrainColor(w, p00.x, p00.z);
            Vec4 c10 = terrainColor(w, p10.x, p10.z);
            Vec4 c01 = terrainColor(w, p01.x, p01.z);
            Vec4 c11 = terrainColor(w, p11.x, p11.z);
            pushV(verts, p00, n, c00);
            pushV(verts, p10, n, c10);
            pushV(verts, p11, n, c11);
            pushV(verts, p00, n, c00);
            pushV(verts, p11, n, c11);
            pushV(verts, p01, n, c01);
        }
    }
    return verts;
}

} // namespace

// ===========================================================================
// Engine implementation
// ===========================================================================

struct VulkanEngine::Impl {
    // --- lifecycle / window ---
    std::mutex lifecycleMutex;
    std::thread renderThread;
    ANativeWindow* window = nullptr;
    std::atomic<bool> stopRequested{false};
    std::atomic<bool> swapchainDirty{false};
    std::atomic<int> pendingWidth{1};
    std::atomic<int> pendingHeight{1};

    // --- staged scene (Kotlin feeder -> render thread) ---
    std::mutex stateMutex;
    std::vector<float> pendingWorld;
    std::vector<float> pendingFrame;
    std::atomic<bool> worldDirty{false};
    std::atomic<bool> frameDirty{false};

    // --- input ---
    std::atomic<float> joyX{0.f};
    std::atomic<float> joyY{0.f};
    std::atomic<float> touchX{0.f};
    std::atomic<float> touchY{0.f};
    std::atomic<int> touchAction{0};
    std::atomic<float> camYawInput{0.f};
    std::atomic<float> camOrbitInput{0.f};

    // --- metrics ---
    std::atomic<float> metricFps{60.f};
    std::atomic<float> metricFrameMs{16.6f};
    std::atomic<float> metricWidth{1.f};
    std::atomic<float> metricHeight{1.f};
    std::atomic<float> metricDrawCalls{0.f};

    // --- render-thread state ---
    FrameState frame;
    WorldData world;
    bool terrainDirty = true;

    // --- Vulkan handles ---
    VkInstance instance = VK_NULL_HANDLE;
    VkSurfaceKHR surface = VK_NULL_HANDLE;
    VkPhysicalDevice physicalDevice = VK_NULL_HANDLE;
    uint32_t queueFamily = 0;
    VkDevice device = VK_NULL_HANDLE;
    VkQueue queue = VK_NULL_HANDLE;
    VkCommandPool commandPool = VK_NULL_HANDLE;
    VkCommandBuffer commandBuffer = VK_NULL_HANDLE;

    VkDescriptorSetLayout descriptorSetLayout = VK_NULL_HANDLE;
    VkDescriptorPool descriptorPool = VK_NULL_HANDLE;
    VkDescriptorSet descriptorSet = VK_NULL_HANDLE;
    VkPipelineLayout pipelineLayout = VK_NULL_HANDLE;

    VkBuffer uboBuffer = VK_NULL_HANDLE;
    VkDeviceMemory uboMemory = VK_NULL_HANDLE;
    void* uboMapped = nullptr;

    struct Mesh {
        VkBuffer buffer = VK_NULL_HANDLE;
        VkDeviceMemory memory = VK_NULL_HANDLE;
        uint32_t count = 0;
    };
    Mesh meshes[kMeshCount];

    // Swapchain resources (recreated on resize)
    VkSwapchainKHR swapchain = VK_NULL_HANDLE;
    VkFormat swapchainFormat = kSwapchainFormatPreferred;
    VkExtent2D swapchainExtent{1, 1};
    std::vector<VkImage> swapchainImages;
    std::vector<VkImageView> swapchainImageViews;
    std::vector<VkFramebuffer> framebuffers;
    VkImage depthImage = VK_NULL_HANDLE;
    VkDeviceMemory depthMemory = VK_NULL_HANDLE;
    VkImageView depthImageView = VK_NULL_HANDLE;
    VkRenderPass renderPass = VK_NULL_HANDLE;
    VkPipeline pipeline = VK_NULL_HANDLE;
    VkSemaphore imageAvailable = VK_NULL_HANDLE;
    std::vector<VkSemaphore> renderFinished;
    VkFence inFlightFence = VK_NULL_HANDLE;

    // Per-frame draw state
    VkCommandBuffer currentCmd = VK_NULL_HANDLE;
    int boundMesh = -1;
    int drawCallsThisFrame = 0;
    bool frameInFlight = false;
    bool loggedFirstPresent = false;


    // Method implementations are textually included inside this class body.
    #include "engine_core_methods.inl"
    #include "engine_swapchain_methods.inl"
    #include "engine_render_methods.inl"
    #include "engine_scene_methods.inl"
};

// ===========================================================================
// Public API forwarding
// ===========================================================================

VulkanEngine::VulkanEngine() : mImpl(new Impl()) {}

VulkanEngine::~VulkanEngine() {
    if (mImpl) {
        mImpl->stop();
    }
}

void VulkanEngine::start(ANativeWindow* window, int width, int height) {
    mImpl->start(window, width, height);
}

void VulkanEngine::stop() {
    mImpl->stop();
}

void VulkanEngine::resize(int width, int height) {
    mImpl->resize(width, height);
}

void VulkanEngine::updateWorld(const float* data, size_t count) {
    mImpl->updateWorld(data, count);
}

void VulkanEngine::updateScene(const float* data, size_t count) {
    mImpl->updateScene(data, count);
}

void VulkanEngine::setJoystick(float x, float y) {
    mImpl->joyX.store(x);
    mImpl->joyY.store(y);
}

void VulkanEngine::onTouch(int action, float x, float y) {
    mImpl->touchAction.store(action);
    mImpl->touchX.store(x);
    mImpl->touchY.store(y);
}

void VulkanEngine::setCameraInput(float yawRadians, float orbitDelta) {
    mImpl->camYawInput.store(yawRadians);
    mImpl->camOrbitInput.store(orbitDelta);
}

void VulkanEngine::getMetrics(float* out) const {
    if (!out) return;
    out[0] = mImpl->metricFps.load();
    out[1] = mImpl->metricFrameMs.load();
    out[2] = mImpl->metricWidth.load();
    out[3] = mImpl->metricHeight.load();
    out[4] = mImpl->metricDrawCalls.load();
}

} // namespace isla
