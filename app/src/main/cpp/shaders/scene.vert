#version 450

layout(set = 0, binding = 0) uniform SceneUbo {
    mat4 viewProj;
    vec4 sunDir;
    vec4 fogColor;
    vec4 skyAmbient;
    vec4 groundAmbient;
    vec4 sunColor;
    vec4 cameraPos;
    vec4 params;
} ubo;

layout(push_constant) uniform PushConstants {
    mat4 model;
    vec4 tint;
} pc;

layout(location = 0) in vec3 inPos;
layout(location = 1) in vec3 inNormal;
layout(location = 2) in vec4 inColor;

layout(location = 0) out vec4 vColor;
layout(location = 1) out vec3 vNormal;
layout(location = 2) out vec3 vWorldPos;

void main() {
    vec4 worldPos = pc.model * vec4(inPos, 1.0);
    gl_Position = ubo.viewProj * worldPos;
    vNormal = mat3(pc.model) * inNormal;
    vWorldPos = worldPos.xyz;
    vColor = inColor * pc.tint;
}
