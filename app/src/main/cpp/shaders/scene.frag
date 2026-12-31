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

layout(location = 0) in vec4 vColor;
layout(location = 1) in vec3 vNormal;
layout(location = 2) in vec3 vWorldPos;

layout(location = 0) out vec4 outColor;

void main() {
    vec3 n = normalize(vNormal);
    float ndl = max(dot(n, ubo.sunDir.xyz), 0.0);
    float hemi = n.y * 0.5 + 0.5;
    vec3 ambient = mix(ubo.groundAmbient.rgb, ubo.skyAmbient.rgb, hemi);
    vec3 light = ambient + ubo.sunColor.rgb * ndl * 0.85;
    vec3 col = vColor.rgb * min(light, vec3(1.35));
    float dist = length(ubo.cameraPos.xyz - vWorldPos);
    float fog = clamp(1.0 - exp(-dist * ubo.fogColor.a), 0.0, 0.82);
    col = mix(col, ubo.fogColor.rgb, fog);
    outColor = vec4(col, vColor.a);
}
