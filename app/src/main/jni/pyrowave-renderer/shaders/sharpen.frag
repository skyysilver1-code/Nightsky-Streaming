#version 450
#extension GL_GOOGLE_include_directive : require
#include "rotation.glsl"
/*
Copyright (c) 2020 Advanced Micro Devices, Inc. All rights reserved.

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in
all copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT.  IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
THE SOFTWARE.
*/
layout(location = 0) in vec2 v_uv;
layout(location = 0) out vec4 color;
layout(set = 0, binding = 0) uniform sampler2D u_y;
layout(set = 0, binding = 1) uniform sampler2D u_cb;
layout(set = 0, binding = 2) uniform sampler2D u_cr;
layout(push_constant) uniform Params {
    vec4 viewportInfo;
    float strength;
    int fullRange;
    int rotationQuarterTurns;
    float noise;
    float deband;
} params;
// AMD FidelityFX CAS sharpen-only FP32 adaptation. See NOTICE-CAS.txt.
// Identical in the GLES and PyroWave shaders; keep both copies in sync.
vec3 casLinear(vec3 c) {
    return mix(pow((c + 0.055) / 1.055, vec3(2.4)), c / 12.92,
               lessThanEqual(c, vec3(0.04045)));
}
vec3 casEncoded(vec3 c) {
    return mix(1.055 * pow(c, vec3(1.0 / 2.4)) - 0.055, c * 12.92,
               lessThanEqual(c, vec3(0.0031308)));
}
vec3 casSharpen(vec3 center, vec3 north, vec3 west, vec3 east, vec3 south, float amount) {
    float t = clamp(amount, 0.0, 1.0);
    if (t == 0.0) return center;
    vec3 e = casLinear(center), b = casLinear(north), d = casLinear(west);
    vec3 f = casLinear(east), h = casLinear(south);
    vec3 mn = min(min(min(d, e), f), min(b, h));
    vec3 mx = max(max(max(d, e), f), max(b, h));
    vec3 amp = sqrt(clamp(min(mn, vec3(1.0) - mx) / max(mx, vec3(1.0e-6)), 0.0, 1.0));
    float peak = -1.0 / mix(8.0, 5.0, t); // AMD CasSetup sharpness mapping.
    vec3 weight = amp * peak;
    vec3 filtered = clamp((b * weight + d * weight + f * weight + h * weight + e) /
                          (vec3(1.0) + 4.0 * weight), 0.0, 1.0);
    return clamp(mix(center, casEncoded(filtered), 1.5 * t), 0.0, 1.0); // 50% stronger contribution.
}

vec2 planeCoord(vec2 p) {
    return clamp(p, 0.5 * params.viewportInfo.xy, vec2(1.0) - 0.5 * params.viewportInfo.xy);
}
vec3 loadColor(vec2 p) {
    p = planeCoord(p);
    float y = texture(u_y, p).r;
    vec2 c = vec2(texture(u_cb, p).r, texture(u_cr, p).r) - 128.0 / 255.0;
    if (params.fullRange == 0) { y = (y - 16.0 / 255.0) * (255.0 / 219.0); c *= 255.0 / 224.0; }
    return clamp(vec3(y + 1.5748 * c.y, y - 0.187324 * c.x - 0.468124 * c.y, y + 1.8556 * c.x), 0.0, 1.0);
}
vec3 cleanColor(vec2 uv) {
    vec3 center = loadColor(uv);
    if (params.noise <= 0.0 && params.deband <= 0.0) return center;
    vec2 stepUv = params.viewportInfo.xy;
    vec2 offsets[4] = vec2[4](vec2(1,0),vec2(-1,0),vec2(0,1),vec2(0,-1));
    vec3 sum = center;
    float weights = 1.0;
    float sigma = mix(0.002,0.025,params.noise);
    if (params.noise > 0.0) {
        for (int i=0;i<4;i++) {
            vec3 sampleColor = loadColor(uv + offsets[i]*stepUv);
            vec3 delta = sampleColor-center;
            float weight = exp(-dot(delta,delta)/(sigma*sigma));
            sum += sampleColor*weight;
            weights += weight;
        }
        center = mix(center,sum/weights,params.noise*0.8);
    }
    if (params.deband > 0.0) {
        vec3 mean = vec3(0);
        float difference = 0.0;
        for (int i=0;i<4;i++) {
            vec3 sampleColor = loadColor(uv+offsets[i]*stepUv*4.0);
            difference = max(difference,max(max(abs(sampleColor.r-center.r),abs(sampleColor.g-center.g)),abs(sampleColor.b-center.b)));
            mean += sampleColor*0.25;
        }
        float flatRegion = 1.0-smoothstep(2.0/255.0,6.0/255.0,difference);
        center = mix(center,mean,flatRegion*params.deband*0.5);
    }
    return center;
}
void main() {
    vec2 uv = planeCoord(pyroSourceUv(v_uv, params.rotationQuarterTurns));
    vec3 rgb = cleanColor(uv);
    if (params.strength > 0.0) {
        vec2 texel = params.viewportInfo.xy;
        rgb = casSharpen(rgb, cleanColor(uv + vec2(0.0, -texel.y)), cleanColor(uv + vec2(-texel.x, 0.0)),
            cleanColor(uv + vec2(texel.x, 0.0)), cleanColor(uv + vec2(0.0, texel.y)), params.strength);
    }
    color = vec4(rgb, 1.0);
}
