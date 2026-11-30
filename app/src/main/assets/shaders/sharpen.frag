#version 300 es
#extension GL_OES_EGL_image_external_essl3 : require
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
precision highp float;
uniform highp samplerExternalOES source;
uniform mat4 textureTransform;
uniform vec2 sourceTexel;
uniform float strength;
in vec2 uv;
out vec4 color;
// AMD FidelityFX CAS sharpen-only FP32 adaptation. See NOTICE-CAS.txt.
// The CAS weights and transfer functions match the PyroWave shader.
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

vec3 loadColor(vec2 p) {
    return clamp(texture(source, p).rgb, 0.0, 1.0);
}

void main() {
    vec2 lo = 0.5 * sourceTexel;
    vec2 hi = vec2(1.0) - lo;
    vec2 center = clamp(uv, lo, hi);
    vec2 tc = (textureTransform * vec4(center, 0.0, 1.0)).xy;
    vec3 rgb = loadColor(tc);
    if (strength > 0.0) {
        // Clamp each tap in picture space, then offset along the transformed texture axes.
        // This preserves edge sampling, crop, rotation and flip without four more transforms.
        vec2 back = clamp(uv - sourceTexel, lo, hi) - center;
        vec2 ahead = clamp(uv + sourceTexel, lo, hi) - center;
        vec2 xAxis = textureTransform[0].xy;
        vec2 yAxis = textureTransform[1].xy;
        rgb = casSharpen(rgb, loadColor(tc + back.y * yAxis), loadColor(tc + back.x * xAxis),
                loadColor(tc + ahead.x * xAxis), loadColor(tc + ahead.y * yAxis), strength);
    }
    color = vec4(rgb, 1.0);
}
