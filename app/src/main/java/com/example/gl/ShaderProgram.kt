package com.example.gl

import android.opengl.GLES20

/**
 * Custom GLSL shaders tuned for soft Nintendo painted-clay diorama lighting:
 * - Soft wrap-diffuse shading + 3-way Global Illumination (sky zenith, warm sunlit ground bounce, cool shadow fill)
 * - Smart baked + illusion shadow system: baked ground/crevice AO + drifting twin-lobe cloud shadows + time-of-day tinting
 * - Subtle clay subsurface wrap warmth & pastel horizon fog (100% GLES 2.0 fast single-pass)
 */
class LitShaderProgram {
    val programId: Int
    val uMvpLoc: Int
    val uModelLoc: Int
    val uLightVpLoc: Int
    val uShadowMapLoc: Int
    val uShadowEnabledLoc: Int
    val uShadowTexelLoc: Int
    val uSunDirLoc: Int
    val uFogColorLoc: Int
    val uSkyHemiLoc: Int
    val uGroundHemiLoc: Int
    val uBounceGiLoc: Int
    val uSunColorLoc: Int
    val uDayTintLoc: Int
    val uFogDensityLoc: Int
    val uTimeLoc: Int
    val uCloudShadowLoc: Int
    val uCloudScaleLoc: Int
    val uCloudSpeedLoc: Int
    val uGiEnabledLoc: Int
    val uDetailEnabledLoc: Int
    val uToySheenLoc: Int
    val uVehicleSheenLoc: Int
    val uViewDirLoc: Int
    val uTintLoc: Int
    val aPosLoc: Int
    val aNormLoc: Int
    val aColorLoc: Int

    init {
        val vs = """
            uniform mat4 uMVP;
            uniform mat4 uModel;
            uniform mat4 uLightVP;
            uniform vec4 uTint;
            attribute vec3 aPos;
            attribute vec3 aNormal;
            attribute vec4 aColor;
            varying vec3 vNormal;
            varying vec4 vColor;
            varying float vDist;
            varying float vWorldY;
            varying vec2 vWorldXZ;
            varying vec4 vLightPos;
            void main() {
                vec4 worldPos = uModel * vec4(aPos, 1.0);
                gl_Position = uMVP * vec4(aPos, 1.0);
                vNormal = normalize((uModel * vec4(aNormal, 0.0)).xyz);
                vColor = aColor * uTint;
                vDist = gl_Position.w;
                vWorldY = worldPos.y;
                vWorldXZ = worldPos.xz;
                vLightPos = uLightVP * worldPos;
            }
        """.trimIndent()

        val fs = """
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            uniform sampler2D uShadowMap;
            uniform float uShadowEnabled;
            uniform float uShadowTexel;
            uniform vec3 uSunDir;
            uniform vec3 uFogColor;
            uniform vec3 uSkyHemi;
            uniform vec3 uGroundHemi;
            uniform vec3 uBounceGI;
            uniform vec3 uSunColor;
            uniform vec3 uDayTint;
            uniform float uFogDensity;
            uniform float uTime;
            uniform float uCloudShadow;
            uniform float uCloudScale;
            uniform float uCloudSpeed;
            uniform float uGiEnabled;
            uniform float uDetailEnabled;
            uniform float uToySheen;
            uniform float uVehicleSheen;
            uniform vec3 uViewDir;
            varying vec3 vNormal;
            varying vec4 vColor;
            varying float vDist;
            varying float vWorldY;
            varying vec2 vWorldXZ;
            varying vec4 vLightPos;

            float unpackDepth(vec4 c) {
                return c.x + c.y * (1.0 / 255.0);
            }

            float sampleRealtimeShadow(float nDotL) {
                if (uShadowEnabled < 0.5) return 1.0;
                vec3 proj = vLightPos.xyz / max(vLightPos.w, 0.0001);
                vec3 sc = proj * 0.5 + 0.5;
                if (sc.x <= 0.004 || sc.x >= 0.996 || sc.y <= 0.004 || sc.y >= 0.996 || sc.z >= 1.0 || sc.z <= 0.0) {
                    return 1.0;
                }
                float bias = max(0.0062 * (1.0 - max(nDotL, 0.0)), 0.0028);
                float d = sc.z - bias;
                vec2 t = vec2(uShadowTexel, uShadowTexel);
                float lit = 0.0;
                lit += step(d, unpackDepth(texture2D(uShadowMap, sc.xy + vec2(-0.65, -0.65) * t)));
                lit += step(d, unpackDepth(texture2D(uShadowMap, sc.xy + vec2( 0.65, -0.65) * t)));
                lit += step(d, unpackDepth(texture2D(uShadowMap, sc.xy + vec2(-0.65,  0.65) * t)));
                lit += step(d, unpackDepth(texture2D(uShadowMap, sc.xy + vec2( 0.65,  0.65) * t)));
                float sFactor = lit * 0.25;
                float edgeX = min(sc.x, 1.0 - sc.x);
                float edgeY = min(sc.y, 1.0 - sc.y);
                float edgeFade = smoothstep(0.0, 0.09, min(edgeX, edgeY));
                return mix(1.0, mix(0.40, 1.0, sFactor), edgeFade);
            }

            float billowyCloudLobes(vec2 p, vec2 cell) {
                vec2 h = vec2(
                    sin(cell.x * 12.9898 + cell.y * 78.233),
                    cos(cell.x * 39.346 + cell.y * 11.135)
                );
                // Sparse broad sunny spacing so bright areas clearly separate large drifting clouds
                float present = step(-0.08, sin(cell.x * 5.71 + cell.y * 11.37 + 0.6));
                if (present < 0.5) return 0.0;
                // Gentle organic silhouette wobble so clouds look puffy & cumulus, never circular stamps
                vec2 warp = vec2(
                    sin(p.y * 9.5 + cell.x * 4.1) * 0.028,
                    cos(p.x * 8.2 + cell.y * 3.7) * 0.026
                );
                vec2 q = (p - h * 0.14 + warp) * vec2(0.84, 1.12);
                float dMain = length(q);
                float dPuff1 = length((q - vec2(-0.15, 0.07)) * vec2(1.08, 1.18));
                float dPuff2 = length((q - vec2(0.16, -0.04)) * vec2(1.12, 1.24));
                float dPuff3 = length((q - vec2(-0.02, -0.14)) * vec2(1.22, 1.08));
                float dMin = min(min(dMain, dPuff1), min(dPuff2, dPuff3));
                // Soft feathered billowy edge
                return 1.0 - smoothstep(0.11, 0.34, dMin);
            }

            float sampleCloudShadow(vec2 worldXZ) {
                float invCell = 1.0 / (28.0 * max(uCloudScale, 0.35));
                vec2 driftA = vec2(-uTime * 0.92 * uCloudSpeed, uTime * 0.28 * uCloudSpeed);
                vec2 pA = (worldXZ + driftA) * invCell;
                vec2 cA = floor(pA);
                vec2 fA = fract(pA) - 0.5;
                float layerA = billowyCloudLobes(fA, cA);

                // Second staggered drift plane for varied cumulus clusters with generous sunny gaps
                vec2 driftB = vec2(-uTime * 0.68 * uCloudSpeed + 14.5, uTime * 0.22 * uCloudSpeed + 9.2);
                vec2 pB = (worldXZ + driftB) * (invCell * 0.78);
                vec2 cB = floor(pB);
                vec2 fB = fract(pB) - 0.5;
                float hasB = step(0.18, cos(cB.x * 8.43 + cB.y * 6.17 + 1.2));
                float layerB = billowyCloudLobes(fB, cB + vec2(17.0, 29.0)) * hasB * 0.85;

                return clamp(max(layerA, layerB), 0.0, 1.0);
            }

            void main() {
                vec3 n = normalize(vNormal);
                vec3 l = normalize(uSunDir);
                vec3 v = normalize(uViewDir);

                // Soft painted-clay wrap diffuse (even softer, enveloping wrap on vinyl-clay chibi characters)
                float nDotL = dot(n, l);
                float baseWrap = clamp(nDotL * 0.38 + 0.62, 0.0, 1.0);
                float toyWrap = clamp(nDotL * 0.30 + 0.70, 0.0, 1.0);
                float wrap = mix(baseWrap, toyWrap, 0.55 * uToySheen);
                float diff = wrap * (0.86 + 0.14 * wrap);

                // Large puffy billowy world-space drifting cloud shadows
                float cloudMask = 0.0;
                if (uCloudShadow > 0.01) {
                    cloudMask = sampleCloudShadow(vWorldXZ) * uCloudShadow;
                }
                float rtShadow = sampleRealtimeShadow(nDotL);
                float sunVis = (1.0 - cloudMask * 0.68) * rtShadow;

                // 3-way Global Illumination:
                // 1) Cool-to-warm sky hemisphere
                float hemiFactor = clamp(n.y * 0.5 + 0.5, 0.0, 1.0);
                vec3 skyBounce = mix(uGroundHemi * 0.96, uSkyHemi, hemiFactor);

                // 2) Warm indirect terrain/foliage radiosity bounce under eaves, puff sleeves, skirts & undersides
                float downFacing = clamp(-n.y * 0.58 + 0.34, 0.0, 1.0);
                float heightFade = 1.0 - smoothstep(0.15, 5.2, max(vWorldY, 0.0));
                float giStrength = mix(0.21, 0.29, uToySheen);
                vec3 groundBounce = uBounceGI * (downFacing * heightFade * (giStrength + 0.14 * (1.0 - cloudMask)) * uGiEnabled);

                // 3) Clay subsurface warmth along the lit terminator + soft velvet rim + glossy vinyl-toy highlight
                float sssBand = smoothstep(-0.28, 0.24, nDotL) * (1.0 - smoothstep(0.14, 0.72, nDotL));
                float nDotV = max(dot(n, v), 0.0);
                float rimT = clamp(1.0 - nDotV, 0.0, 1.0);
                float rim = rimT * rimT * (0.058 + 0.048 * uToySheen) * (0.35 + 0.65 * hemiFactor) * (1.0 - cloudMask * 0.75) * rtShadow * uDetailEnabled;

                vec3 h = normalize(l + v);
                float nDotH = max(dot(n, h), 0.0);
                float toySpec = (pow(nDotH, 16.0) * 0.17 + pow(nDotH, 48.0) * 0.13) * uToySheen * sunVis * (0.60 + 0.40 * uDetailEnabled);

                // Crisp glossy automotive clearcoat sheen + Fresnel sky reflection for vehicles (jeepneys & tricycles)
                float fresnel = pow(rimT, 3.0);
                float carSpecBroad = pow(nDotH, 26.0) * 0.22;
                float carSpecSharp = pow(nDotH, 92.0) * 0.48;
                vec3 carEnvCol = mix(uGroundHemi * 0.85, vec3(0.92, 0.96, 1.0) * uSkyHemi, clamp(n.y * 0.55 + 0.55, 0.0, 1.0));
                vec3 carCoatReflect = carEnvCol * (fresnel * 0.40 * uVehicleSheen * (0.45 + 0.55 * sunVis));
                float carSpec = (carSpecBroad + carSpecSharp) * uVehicleSheen * (0.30 + 0.70 * sunVis);

                // Directional lighting shifts smoothly toward soft pastel sky-blue/lavender in shaded side
                vec3 shadowFill = mix(uGroundHemi * 0.93, uSkyHemi * 0.89, 0.28 + 0.12 * uToySheen);
                vec3 sunOrShadow = mix(shadowFill, uSunColor, clamp(nDotL * 0.42 + 0.58, 0.0, 1.0) * sunVis);

                // Baked contact & crevice ambient occlusion near ground/curb seams (gentler on rounded toy feet)
                float groundAo = mix(mix(0.84, 0.91, uToySheen), 1.0, smoothstep(-0.04, 0.72, vWorldY));

                vec3 giLight = skyBounce * (0.47 + 0.05 * uToySheen) + groundBounce + sunOrShadow * diff * 0.57;
                vec3 lit = vColor.rgb * giLight * groundAo * uDayTint;
                lit += vColor.rgb * uSunColor * (sssBand * (1.0 - cloudMask * 0.8) * rtShadow * (0.075 + 0.045 * uToySheen) * uDetailEnabled);
                lit += mix(uGroundHemi, uSunColor, 0.68) * rim;
                lit += mix(vec3(1.0), uSunColor, 0.42) * (toySpec * uDayTint);
                // Glossy vehicle clearcoat highlights & pastel sky bounce
                lit += carCoatReflect * uDayTint;
                lit += mix(vec3(1.0), uSunColor, 0.26) * (carSpec * uDayTint);

                // Subtle cool pastel blue-purple tint in cloud-shaded areas for clear sunny-vs-shaded contrast
                vec3 cloudShadeTint = vec3(0.68, 0.74, 0.95);
                lit = mix(lit, lit * cloudShadeTint, cloudMask * 0.68);
                // Gentle cool-lavender darkening on cast real-time shadows
                lit *= mix(vec3(0.79, 0.83, 0.95), vec3(1.0), mix(1.0, rtShadow, 0.72));

                // Soft pastel filmic tone & lifted blacks
                lit = clamp(lit * 0.94 + vec3(0.042, 0.047, 0.062) * uDayTint, 0.0, 1.0);

                // Gentle pastel horizon fog softening distant map edges (fast rational curve)
                float fogDist = max(vDist - 16.5, 0.0);
                float f2 = uFogDensity * fogDist * fogDist * 0.00138;
                float fog = clamp(f2 / (1.0 + 0.55 * f2), 0.0, 0.78);
                vec3 finalCol = mix(lit, uFogColor, fog);
                gl_FragColor = vec4(finalCol, vColor.a);
            }
        """.trimIndent()

        programId = compileProgram(vs, fs)
        uMvpLoc = GLES20.glGetUniformLocation(programId, "uMVP")
        uModelLoc = GLES20.glGetUniformLocation(programId, "uModel")
        uLightVpLoc = GLES20.glGetUniformLocation(programId, "uLightVP")
        uShadowMapLoc = GLES20.glGetUniformLocation(programId, "uShadowMap")
        uShadowEnabledLoc = GLES20.glGetUniformLocation(programId, "uShadowEnabled")
        uShadowTexelLoc = GLES20.glGetUniformLocation(programId, "uShadowTexel")
        uSunDirLoc = GLES20.glGetUniformLocation(programId, "uSunDir")
        uFogColorLoc = GLES20.glGetUniformLocation(programId, "uFogColor")
        uSkyHemiLoc = GLES20.glGetUniformLocation(programId, "uSkyHemi")
        uGroundHemiLoc = GLES20.glGetUniformLocation(programId, "uGroundHemi")
        uBounceGiLoc = GLES20.glGetUniformLocation(programId, "uBounceGI")
        uSunColorLoc = GLES20.glGetUniformLocation(programId, "uSunColor")
        uDayTintLoc = GLES20.glGetUniformLocation(programId, "uDayTint")
        uFogDensityLoc = GLES20.glGetUniformLocation(programId, "uFogDensity")
        uTimeLoc = GLES20.glGetUniformLocation(programId, "uTime")
        uCloudShadowLoc = GLES20.glGetUniformLocation(programId, "uCloudShadow")
        uCloudScaleLoc = GLES20.glGetUniformLocation(programId, "uCloudScale")
        uCloudSpeedLoc = GLES20.glGetUniformLocation(programId, "uCloudSpeed")
        uGiEnabledLoc = GLES20.glGetUniformLocation(programId, "uGiEnabled")
        uDetailEnabledLoc = GLES20.glGetUniformLocation(programId, "uDetailEnabled")
        uToySheenLoc = GLES20.glGetUniformLocation(programId, "uToySheen")
        uVehicleSheenLoc = GLES20.glGetUniformLocation(programId, "uVehicleSheen")
        uViewDirLoc = GLES20.glGetUniformLocation(programId, "uViewDir")
        uTintLoc = GLES20.glGetUniformLocation(programId, "uTint")
        aPosLoc = GLES20.glGetAttribLocation(programId, "aPos")
        aNormLoc = GLES20.glGetAttribLocation(programId, "aNormal")
        aColorLoc = GLES20.glGetAttribLocation(programId, "aColor")
    }
}

/**
 * Lightweight 16-bit RG packed depth shader for real-time OpenGL ES 2.0 shadow mapping
 * (works on 100% of Android GPUs without requiring OES_depth_texture).
 */
class ShadowMapShaderProgram {
    val programId: Int
    val uLightMvpLoc: Int
    val aPosLoc: Int

    init {
        val vs = """
            uniform mat4 uLightMVP;
            attribute vec3 aPos;
            varying float vDepth;
            void main() {
                vec4 clip = uLightMVP * vec4(aPos, 1.0);
                gl_Position = clip;
                vDepth = (clip.z / max(clip.w, 0.0001)) * 0.5 + 0.5;
            }
        """.trimIndent()

        val fs = """
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            varying float vDepth;
            void main() {
                float z = clamp(vDepth, 0.0, 1.0);
                vec2 enc = vec2(z, fract(z * 255.0));
                enc.x -= enc.y * (1.0 / 255.0);
                gl_FragColor = vec4(enc.x, enc.y, 0.0, 1.0);
            }
        """.trimIndent()

        programId = compileProgram(vs, fs)
        uLightMvpLoc = GLES20.glGetUniformLocation(programId, "uLightMVP")
        aPosLoc = GLES20.glGetAttribLocation(programId, "aPos")
    }
}

/**
 * Lightweight cozy animated water shader with translucent shoreline foam,
 * drifting ripples, cloud-shadow puffs, and time-of-day color tinting. GLSL ES 1.00 safe.
 */
class WaterShaderProgram {
    val programId: Int
    val uMvpLoc: Int
    val uTimeLoc: Int
    val uShallowColorLoc: Int
    val uDeepColorLoc: Int
    val uFogColorLoc: Int
    val uDayTintLoc: Int
    val uFogDensityLoc: Int
    val uCloudShadowLoc: Int
    val uCloudScaleLoc: Int
    val uCloudSpeedLoc: Int
    val aPosLoc: Int
    val aUvLoc: Int

    init {
        val vs = """
            uniform mat4 uMVP;
            attribute vec3 aPos;
            attribute vec2 aUV;
            varying vec2 vUV;
            varying vec2 vWorldXZ;
            varying float vDist;
            void main() {
                gl_Position = uMVP * vec4(aPos, 1.0);
                vUV = aUV;
                vWorldXZ = aPos.xz;
                vDist = gl_Position.w;
            }
        """.trimIndent()

        val fs = """
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            uniform float uTime;
            uniform vec3 uShallowColor;
            uniform vec3 uDeepColor;
            uniform vec3 uFogColor;
            uniform vec3 uDayTint;
            uniform float uFogDensity;
            uniform float uCloudShadow;
            uniform float uCloudScale;
            uniform float uCloudSpeed;
            varying vec2 vUV;
            varying vec2 vWorldXZ;
            varying float vDist;

            float billowyCloudLobes(vec2 p, vec2 cell) {
                vec2 h = vec2(
                    sin(cell.x * 12.9898 + cell.y * 78.233),
                    cos(cell.x * 39.346 + cell.y * 11.135)
                );
                float present = step(-0.08, sin(cell.x * 5.71 + cell.y * 11.37 + 0.6));
                if (present < 0.5) return 0.0;
                vec2 warp = vec2(
                    sin(p.y * 9.5 + cell.x * 4.1) * 0.028,
                    cos(p.x * 8.2 + cell.y * 3.7) * 0.026
                );
                vec2 q = (p - h * 0.14 + warp) * vec2(0.84, 1.12);
                float dMain = length(q);
                float dPuff1 = length((q - vec2(-0.15, 0.07)) * vec2(1.08, 1.18));
                float dPuff2 = length((q - vec2(0.16, -0.04)) * vec2(1.12, 1.24));
                float dPuff3 = length((q - vec2(-0.02, -0.14)) * vec2(1.22, 1.08));
                float dMin = min(min(dMain, dPuff1), min(dPuff2, dPuff3));
                return 1.0 - smoothstep(0.11, 0.34, dMin);
            }

            void main() {
                // Distance from nearest water-zone edge in normalized UV space
                float edgeX = min(vUV.x, 1.0 - vUV.x);
                float edgeY = min(vUV.y, 1.0 - vUV.y);
                float edgeDist = min(edgeX * 2.4, edgeY * 1.45);

                // Shallow-to-deep pastel turquoise gradient
                float depthT = smoothstep(0.0, 0.52, edgeDist);
                vec3 baseCol = mix(uShallowColor, uDeepColor, depthT);

                // Soft drifting animated water ripples
                float w1 = sin(vWorldXZ.x * 1.35 + uTime * 1.65 + cos(vWorldXZ.y * 0.9 - uTime * 1.1));
                float w2 = cos(vWorldXZ.y * 1.9 - uTime * 1.35 + sin(vWorldXZ.x * 0.8 + uTime * 0.95));
                float ripple = smoothstep(0.55, 0.96, (w1 + w2) * 0.5 + 0.2);

                // Animated gentle shoreline foam band
                float waveEdge = 0.08 + sin(vWorldXZ.x * 0.95 + uTime * 2.1) * 0.028 + cos(vWorldXZ.y * 1.1 - uTime * 1.6) * 0.018;
                float foamBand = 1.0 - smoothstep(waveEdge * 0.35, waveEdge + 0.075, edgeDist);
                float secondaryFoam = (1.0 - smoothstep(0.0, 0.038, abs(edgeDist - (waveEdge + 0.14)))) * 0.40;

                vec3 foamCol = vec3(0.95, 0.98, 1.0);
                float foamMix = clamp(foamBand * 0.72 + secondaryFoam + ripple * 0.22, 0.0, 0.82);
                vec3 col = (mix(baseCol, foamCol, foamMix) * 0.94 + vec3(0.04, 0.05, 0.06)) * uDayTint;

                // Matching large billowy cloud shadows drifting smoothly across Malaking Sapa
                if (uCloudShadow > 0.01) {
                    float invCell = 1.0 / (28.0 * max(uCloudScale, 0.35));
                    vec2 driftA = vec2(-uTime * 0.92 * uCloudSpeed, uTime * 0.28 * uCloudSpeed);
                    vec2 pA = (vWorldXZ + driftA) * invCell;
                    vec2 cA = floor(pA);
                    float layerA = billowyCloudLobes(fract(pA) - 0.5, cA);

                    vec2 driftB = vec2(-uTime * 0.68 * uCloudSpeed + 14.5, uTime * 0.22 * uCloudSpeed + 9.2);
                    vec2 pB = (vWorldXZ + driftB) * (invCell * 0.78);
                    vec2 cB = floor(pB);
                    float hasB = step(0.18, cos(cB.x * 8.43 + cB.y * 6.17 + 1.2));
                    float layerB = billowyCloudLobes(fract(pB) - 0.5, cB + vec2(17.0, 29.0)) * hasB * 0.85;

                    float cloudMask = clamp(max(layerA, layerB), 0.0, 1.0) * uCloudShadow * 0.78;
                    col = mix(col, col * vec3(0.68, 0.75, 0.96), cloudMask);
                }

                // Soft transparency so fish shadows peek cleanly beneath the surface
                float alpha = mix(0.84, 0.68, depthT);
                alpha = max(alpha, foamBand * 0.84);

                float fogDist = max(vDist - 16.5, 0.0);
                float f2 = uFogDensity * fogDist * fogDist * 0.00110;
                float fog = clamp(f2 / (1.0 + 0.55 * f2), 0.0, 0.74);
                gl_FragColor = vec4(mix(col, uFogColor, fog), alpha);
            }
        """.trimIndent()

        programId = compileProgram(vs, fs)
        uMvpLoc = GLES20.glGetUniformLocation(programId, "uMVP")
        uTimeLoc = GLES20.glGetUniformLocation(programId, "uTime")
        uShallowColorLoc = GLES20.glGetUniformLocation(programId, "uShallowColor")
        uDeepColorLoc = GLES20.glGetUniformLocation(programId, "uDeepColor")
        uFogColorLoc = GLES20.glGetUniformLocation(programId, "uFogColor")
        uDayTintLoc = GLES20.glGetUniformLocation(programId, "uDayTint")
        uFogDensityLoc = GLES20.glGetUniformLocation(programId, "uFogDensity")
        uCloudShadowLoc = GLES20.glGetUniformLocation(programId, "uCloudShadow")
        uCloudScaleLoc = GLES20.glGetUniformLocation(programId, "uCloudScale")
        uCloudSpeedLoc = GLES20.glGetUniformLocation(programId, "uCloudSpeed")
        aPosLoc = GLES20.glGetAttribLocation(programId, "aPos")
        aUvLoc = GLES20.glGetAttribLocation(programId, "aUV")
    }
}

/**
 * Lightweight single-pass transparent glass shader (GLSL ES 1.00).
 * Renders semi-transparent tinted windows, windshields, display jars, and glass lamp covers
 * with Schlick Fresnel translucency, sharp sun specular glint, and diagonal sheen streak.
 */
class GlassShaderProgram {
    val programId: Int
    val uMvpLoc: Int
    val uModelLoc: Int
    val uSunDirLoc: Int
    val uSunColorLoc: Int
    val uSkyHemiLoc: Int
    val uFogColorLoc: Int
    val uDayTintLoc: Int
    val uFogDensityLoc: Int
    val uViewDirLoc: Int
    val uOpacityScaleLoc: Int
    val aPosLoc: Int
    val aNormLoc: Int
    val aColorLoc: Int

    init {
        val vs = """
            uniform mat4 uMVP;
            uniform mat4 uModel;
            attribute vec3 aPos;
            attribute vec3 aNormal;
            attribute vec4 aColor;
            varying vec3 vNormal;
            varying vec4 vColor;
            varying vec3 vWorldPos;
            varying float vDist;
            void main() {
                vec4 wp = uModel * vec4(aPos, 1.0);
                gl_Position = uMVP * vec4(aPos, 1.0);
                vNormal = normalize((uModel * vec4(aNormal, 0.0)).xyz);
                vColor = aColor;
                vWorldPos = wp.xyz;
                vDist = gl_Position.w;
            }
        """.trimIndent()

        val fs = """
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            uniform vec3 uSunDir;
            uniform vec3 uSunColor;
            uniform vec3 uSkyHemi;
            uniform vec3 uFogColor;
            uniform vec3 uDayTint;
            uniform float uFogDensity;
            uniform vec3 uViewDir;
            uniform float uOpacityScale;
            varying vec3 vNormal;
            varying vec4 vColor;
            varying vec3 vWorldPos;
            varying float vDist;

            void main() {
                vec3 n = normalize(vNormal);
                vec3 l = normalize(uSunDir);
                vec3 v = normalize(uViewDir);
                // Handle double-sided thin glass panes gracefully
                float nDotV = abs(dot(n, v));
                vec3 effN = (dot(n, v) < 0.0) ? -n : n;
                vec3 h = normalize(l + v);
                float nDotH = max(dot(effN, h), 0.0);

                // Schlick Fresnel reflection so glass reads clearer head-on and shinier at glancing angles
                float fresnel = pow(clamp(1.0 - nDotV, 0.0, 1.0), 2.5);
                // Crisp sunlit reflection glint + subtle diagonal architectural window sheen band
                float spec = pow(nDotH, 56.0) * 0.85 + pow(nDotH, 16.0) * 0.16;
                float streakDiag = sin((vWorldPos.x + vWorldPos.y * 1.45 - vWorldPos.z * 0.65) * 4.2);
                float sheenStreak = smoothstep(0.62, 0.96, streakDiag) * 0.22;

                vec3 skyRefl = mix(vec3(0.84, 0.94, 1.0), uSkyHemi, 0.45);
                vec3 glassCol = mix(vColor.rgb * uDayTint, skyRefl, clamp(fresnel * 0.62 + sheenStreak, 0.0, 0.85));
                glassCol += mix(vec3(1.0), uSunColor, 0.22) * (spec * uDayTint);

                float baseAlpha = vColor.a * uOpacityScale;
                float alpha = clamp(mix(baseAlpha * 0.62, min(baseAlpha * 1.45, 0.88), fresnel) + spec * 0.48 + sheenStreak * 0.24, 0.14, 0.92);

                float fogDist = max(vDist - 16.5, 0.0);
                float f2 = uFogDensity * fogDist * fogDist * 0.00138;
                float fog = clamp(f2 / (1.0 + 0.55 * f2), 0.0, 0.78);
                vec3 finalCol = mix(clamp(glassCol, 0.0, 1.0), uFogColor, fog);
                gl_FragColor = vec4(finalCol, alpha * (1.0 - fog * 0.35));
            }
        """.trimIndent()

        programId = compileProgram(vs, fs)
        uMvpLoc = GLES20.glGetUniformLocation(programId, "uMVP")
        uModelLoc = GLES20.glGetUniformLocation(programId, "uModel")
        uSunDirLoc = GLES20.glGetUniformLocation(programId, "uSunDir")
        uSunColorLoc = GLES20.glGetUniformLocation(programId, "uSunColor")
        uSkyHemiLoc = GLES20.glGetUniformLocation(programId, "uSkyHemi")
        uFogColorLoc = GLES20.glGetUniformLocation(programId, "uFogColor")
        uDayTintLoc = GLES20.glGetUniformLocation(programId, "uDayTint")
        uFogDensityLoc = GLES20.glGetUniformLocation(programId, "uFogDensity")
        uViewDirLoc = GLES20.glGetUniformLocation(programId, "uViewDir")
        uOpacityScaleLoc = GLES20.glGetUniformLocation(programId, "uOpacityScale")
        aPosLoc = GLES20.glGetAttribLocation(programId, "aPos")
        aNormLoc = GLES20.glGetAttribLocation(programId, "aNormal")
        aColorLoc = GLES20.glGetAttribLocation(programId, "aColor")
    }
}

class TexturedShaderProgram {
    val programId: Int
    val uMvpLoc: Int
    val uTexLoc: Int
    val uAlphaLoc: Int
    val aPosLoc: Int
    val aUvLoc: Int

    init {
        val vs = """
            uniform mat4 uMVP;
            attribute vec3 aPos;
            attribute vec2 aUV;
            varying vec2 vUV;
            void main() {
                gl_Position = uMVP * vec4(aPos, 1.0);
                vUV = aUV;
            }
        """.trimIndent()

        val fs = """
            precision mediump float;
            uniform sampler2D uTex;
            uniform float uAlpha;
            varying vec2 vUV;
            void main() {
                vec4 c = texture2D(uTex, vUV);
                if (c.a < 0.04) discard;
                gl_FragColor = vec4(c.rgb, c.a * uAlpha);
            }
        """.trimIndent()

        programId = compileProgram(vs, fs)
        uMvpLoc = GLES20.glGetUniformLocation(programId, "uMVP")
        uTexLoc = GLES20.glGetUniformLocation(programId, "uTex")
        uAlphaLoc = GLES20.glGetUniformLocation(programId, "uAlpha")
        aPosLoc = GLES20.glGetAttribLocation(programId, "aPos")
        aUvLoc = GLES20.glGetAttribLocation(programId, "aUV")
    }
}

/**
 * Lightweight single-pass planar silhouette shadow shader (GLSL ES 1.00).
 * Projects a non-overlapping silhouette contour mesh onto uGroundY along uShadowSlant:
 * - modeWeight = 0.0: direct upright projection (chibi characters, mangoes)
 * - modeWeight = 1.0: Minkowski sun-side extrusion (jeepneys, tricycles)
 */
class PlanarShadowShaderProgram {
    val programId: Int
    val uVpLoc: Int
    val uModelLoc: Int
    val uGroundYLoc: Int
    val uShadowSlantLoc: Int
    val uShadowDirNormLoc: Int
    val uHoverOffsetLoc: Int
    val uHeightScaleLoc: Int
    val uShadowColorLoc: Int
    val uShadowAlphaLoc: Int
    val aPosLoc: Int
    val aNormLoc: Int
    val aColorLoc: Int

    init {
        val vs = """
            uniform mat4 uVP;
            uniform mat4 uModel;
            uniform float uGroundY;
            uniform vec2 uShadowSlant;
            uniform vec2 uShadowDirNorm;
            uniform float uHoverOffset;
            uniform float uHeightScale;
            attribute vec3 aPos;
            attribute vec3 aNormal;
            attribute vec4 aColor;
            varying float vAlpha;

            void main() {
                vec4 wp = uModel * vec4(aPos.x, 0.0, aPos.z, 1.0);
                vec2 wn = normalize((uModel * vec4(aNormal.x, 0.0, aNormal.z, 0.0)).xz + vec2(0.0001, 0.0));

                float h = aPos.y * uHeightScale + uHoverOffset;
                float mode = aColor.g;
                float sunSide = smoothstep(-0.10, 0.38, dot(wn, uShadowDirNorm));
                float projWeight = mix(1.0, sunSide, mode);

                vec2 slantOffset = uShadowSlant * (h * projWeight);
                float offsetLen = length(slantOffset);
                if (offsetLen > 2.85) {
                    slantOffset *= (2.85 / offsetLen);
                }

                vec3 shadowPos = vec3(
                    wp.x + slantOffset.x,
                    uGroundY,
                    wp.z + slantOffset.y
                );

                vAlpha = aColor.r * clamp(1.0 - uHoverOffset * 0.25, 0.50, 1.0);
                gl_Position = uVP * vec4(shadowPos, 1.0);
            }
        """.trimIndent()

        val fs = """
            precision mediump float;
            uniform vec3 uShadowColor;
            uniform float uShadowAlpha;
            varying float vAlpha;
            void main() {
                float a = vAlpha * uShadowAlpha;
                if (a < 0.01) discard;
                gl_FragColor = vec4(uShadowColor, a);
            }
        """.trimIndent()

        programId = compileProgram(vs, fs)
        uVpLoc = GLES20.glGetUniformLocation(programId, "uVP")
        uModelLoc = GLES20.glGetUniformLocation(programId, "uModel")
        uGroundYLoc = GLES20.glGetUniformLocation(programId, "uGroundY")
        uShadowSlantLoc = GLES20.glGetUniformLocation(programId, "uShadowSlant")
        uShadowDirNormLoc = GLES20.glGetUniformLocation(programId, "uShadowDirNorm")
        uHoverOffsetLoc = GLES20.glGetUniformLocation(programId, "uHoverOffset")
        uHeightScaleLoc = GLES20.glGetUniformLocation(programId, "uHeightScale")
        uShadowColorLoc = GLES20.glGetUniformLocation(programId, "uShadowColor")
        uShadowAlphaLoc = GLES20.glGetUniformLocation(programId, "uShadowAlpha")
        aPosLoc = GLES20.glGetAttribLocation(programId, "aPos")
        aNormLoc = GLES20.glGetAttribLocation(programId, "aNormal")
        aColorLoc = GLES20.glGetAttribLocation(programId, "aColor")
    }
}

/**
 * Lightweight single-pass fullscreen blit for Dynamic Resolution Scaling,
 * optional GLSL ES 2.0 FXAA, and optional Switch-style Tilt-Shift (Miniature Faking) bokeh blur.
 */
class PostProcessShaderProgram {
    val programId: Int
    val uTexLoc: Int
    val uTexelSizeLoc: Int
    val uFxaaEnabledLoc: Int
    val uTiltShiftEnabledLoc: Int
    val uFocusYLoc: Int
    val uAspectLoc: Int
    val aPosLoc: Int
    val aUvLoc: Int

    init {
        val vs = """
            attribute vec2 aPos;
            attribute vec2 aUV;
            varying vec2 vUV;
            void main() {
                gl_Position = vec4(aPos, 0.0, 1.0);
                vUV = aUV;
            }
        """.trimIndent()

        val fs = """
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            uniform sampler2D uTex;
            uniform vec2 uTexelSize;
            uniform float uFxaaEnabled;
            uniform float uTiltShiftEnabled;
            uniform float uFocusY;
            uniform float uAspect;
            varying vec2 vUV;

            float fxaaLuma(vec3 rgb) {
                return dot(rgb, vec3(0.299, 0.587, 0.114));
            }

            vec3 sampleFxaa(vec3 rgbM) {
                if (uFxaaEnabled < 0.5) return rgbM;

                vec3 rgbNW = texture2D(uTex, vUV + vec2(-uTexelSize.x, -uTexelSize.y)).rgb;
                vec3 rgbNE = texture2D(uTex, vUV + vec2( uTexelSize.x, -uTexelSize.y)).rgb;
                vec3 rgbSW = texture2D(uTex, vUV + vec2(-uTexelSize.x,  uTexelSize.y)).rgb;
                vec3 rgbSE = texture2D(uTex, vUV + vec2( uTexelSize.x,  uTexelSize.y)).rgb;

                float lumaM  = fxaaLuma(rgbM);
                float lumaNW = fxaaLuma(rgbNW);
                float lumaNE = fxaaLuma(rgbNE);
                float lumaSW = fxaaLuma(rgbSW);
                float lumaSE = fxaaLuma(rgbSE);

                float lumaMin = min(lumaM, min(min(lumaNW, lumaNE), min(lumaSW, lumaSE)));
                float lumaMax = max(lumaM, max(max(lumaNW, lumaNE), max(lumaSW, lumaSE)));
                float lumaRange = lumaMax - lumaMin;

                if (lumaRange < max(0.055, lumaMax * 0.14)) return rgbM;

                vec2 dir;
                dir.x = -((lumaNW + lumaNE) - (lumaSW + lumaSE));
                dir.y =  ((lumaNW + lumaSW) - (lumaNE + lumaSE));

                float dirReduce = max((lumaNW + lumaNE + lumaSW + lumaSE) * 0.03125, 0.0078125);
                float rcpDirMin = 1.0 / (min(abs(dir.x), abs(dir.y)) + dirReduce);
                dir = clamp(dir * rcpDirMin, vec2(-4.0, -4.0), vec2(4.0, 4.0)) * uTexelSize;

                vec3 rgbA = 0.5 * (
                    texture2D(uTex, vUV + dir * -0.22).rgb +
                    texture2D(uTex, vUV + dir *  0.22).rgb
                );
                vec3 rgbB = rgbA * 0.5 + 0.25 * (
                    texture2D(uTex, vUV + dir * -0.5).rgb +
                    texture2D(uTex, vUV + dir *  0.5).rgb
                );

                float lumaB = fxaaLuma(rgbB);
                if (lumaB < lumaMin || lumaB > lumaMax) return rgbA;
                return rgbB;
            }

            void main() {
                vec3 rgbM = texture2D(uTex, vUV).rgb;
                if (uTiltShiftEnabled < 0.5) {
                    gl_FragColor = vec4(sampleFxaa(rgbM), 1.0);
                    return;
                }

                // Asymmetric Switch Link's Awakening focal band:
                // Strong creamy blur on far upper horizon, gentle foreground blur at bottom, crisp toy center!
                float dy = vUV.y - uFocusY;
                float topBlur = smoothstep(0.14, 0.44, dy);
                float botBlur = smoothstep(0.16, 0.46, -dy) * 0.86;
                float blurAmt = clamp(max(topBlur, botBlur), 0.0, 1.0);
                // Smooth quadratic ramp for natural macro lens falloff
                float coc = blurAmt * blurAmt;

                vec3 col;
                if (coc < 0.015) {
                    // Inside crisp miniature focus plane: zero blur taps, keep FXAA razor sharp
                    col = sampleFxaa(rgbM);
                } else {
                    // Resolution-independent aspect-corrected 8-tap golden-angle bokeh disc
                    float r = coc * 0.0115;
                    vec2 stepUV = vec2(r / max(uAspect, 0.5), r);
                    vec2 p0 = vec2( 0.9239,  0.3827) * stepUV;
                    vec2 p1 = vec2(-0.3827,  0.9239) * stepUV;
                    vec2 p2 = vec2(-0.9239, -0.3827) * stepUV;
                    vec2 p3 = vec2( 0.3827, -0.9239) * stepUV;
                    vec2 q0 = vec2( 0.3827,  0.5400) * stepUV;
                    vec2 q1 = vec2(-0.5400,  0.3827) * stepUV;
                    vec2 q2 = vec2(-0.3827, -0.5400) * stepUV;
                    vec2 q3 = vec2( 0.5400, -0.3827) * stepUV;

                    vec3 acc = rgbM * 1.6;
                    float wSum = 1.6;

                    // Outer bokeh ring
                    vec3 s0 = texture2D(uTex, clamp(vUV + p0, 0.0, 1.0)).rgb;
                    vec3 s1 = texture2D(uTex, clamp(vUV + p1, 0.0, 1.0)).rgb;
                    vec3 s2 = texture2D(uTex, clamp(vUV + p2, 0.0, 1.0)).rgb;
                    vec3 s3 = texture2D(uTex, clamp(vUV + p3, 0.0, 1.0)).rgb;
                    // Inner softening ring
                    vec3 s4 = texture2D(uTex, clamp(vUV + q0, 0.0, 1.0)).rgb;
                    vec3 s5 = texture2D(uTex, clamp(vUV + q1, 0.0, 1.0)).rgb;
                    vec3 s6 = texture2D(uTex, clamp(vUV + q2, 0.0, 1.0)).rgb;
                    vec3 s7 = texture2D(uTex, clamp(vUV + q3, 0.0, 1.0)).rgb;

                    // Gentle highlight bokeh weighting so sunlit roofs & lamps bloom softly
                    float w0 = 0.85 + fxaaLuma(s0) * 0.45;
                    float w1 = 0.85 + fxaaLuma(s1) * 0.45;
                    float w2 = 0.85 + fxaaLuma(s2) * 0.45;
                    float w3 = 0.85 + fxaaLuma(s3) * 0.45;

                    acc += s0 * w0 + s1 * w1 + s2 * w2 + s3 * w3;
                    acc += (s4 + s5 + s6 + s7) * 1.05;
                    wSum += w0 + w1 + w2 + w3 + 4.20;

                    vec3 blurred = acc / wSum;
                    vec3 baseSharp = (coc < 0.22) ? sampleFxaa(rgbM) : rgbM;
                    col = mix(baseSharp, blurred, smoothstep(0.015, 0.28, coc));
                }

                // Miniature-faking toy diorama color pop: gentle saturation boost & soft corner vignette
                float luma = fxaaLuma(col);
                float satBoost = mix(1.13, 1.06, blurAmt);
                col = mix(vec3(luma), col, satBoost);
                // Very subtle warm dreamy top-horizon lift + soft contrast curve
                col += vec3(0.024, 0.020, 0.012) * topBlur;
                vec2 vig = (vUV - vec2(0.5, 0.5)) * vec2(1.18, 1.24);
                float vigMul = 1.0 - dot(vig, vig) * 0.14;
                col = clamp(col * vigMul, 0.0, 1.0);

                gl_FragColor = vec4(col, 1.0);
            }
        """.trimIndent()

        programId = compileProgram(vs, fs)
        uTexLoc = GLES20.glGetUniformLocation(programId, "uTex")
        uTexelSizeLoc = GLES20.glGetUniformLocation(programId, "uTexelSize")
        uFxaaEnabledLoc = GLES20.glGetUniformLocation(programId, "uFxaaEnabled")
        uTiltShiftEnabledLoc = GLES20.glGetUniformLocation(programId, "uTiltShiftEnabled")
        uFocusYLoc = GLES20.glGetUniformLocation(programId, "uFocusY")
        uAspectLoc = GLES20.glGetUniformLocation(programId, "uAspect")
        aPosLoc = GLES20.glGetAttribLocation(programId, "aPos")
        aUvLoc = GLES20.glGetAttribLocation(programId, "aUV")
    }
}

private fun compileShader(type: Int, src: String): Int {
    val id = GLES20.glCreateShader(type)
    GLES20.glShaderSource(id, src)
    GLES20.glCompileShader(id)
    val status = IntArray(1)
    GLES20.glGetShaderiv(id, GLES20.GL_COMPILE_STATUS, status, 0)
    if (status[0] == 0) {
        val log = GLES20.glGetShaderInfoLog(id)
        GLES20.glDeleteShader(id)
        error("Shader compile error: $log")
    }
    return id
}

private fun compileProgram(vsSrc: String, fsSrc: String): Int {
    val vs = compileShader(GLES20.GL_VERTEX_SHADER, vsSrc)
    val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fsSrc)
    val prog = GLES20.glCreateProgram()
    GLES20.glAttachShader(prog, vs)
    GLES20.glAttachShader(prog, fs)
    GLES20.glLinkProgram(prog)
    val status = IntArray(1)
    GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, status, 0)
    if (status[0] == 0) {
        val log = GLES20.glGetProgramInfoLog(prog)
        GLES20.glDeleteProgram(prog)
        error("Program link error: $log")
    }
    GLES20.glDeleteShader(vs)
    GLES20.glDeleteShader(fs)
    return prog
}
