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
// Nightsky: coordinates stay highp; colours are mediump (FP16 on mobile GPUs, twice the ALU rate), ample for an
// 8-bit picture.
uniform mediump samplerExternalOES source;
uniform mat4 textureTransform;
uniform vec2 sourceTexel;
uniform mediump float strength;
in vec2 uv;
out vec4 color;
#ifdef LUT3D
uniform highp sampler3D colorLut;
uniform int lutEnabled;
uniform vec3 lutDomainMin;
uniform vec3 lutDomainInvSpan;
uniform float lutSize;

vec3 applyLut3D(vec3 c) {
    vec3 norm = clamp((c - lutDomainMin) * lutDomainInvSpan, 0.0, 1.0);
    vec3 uvw = norm * ((lutSize - 1.0) / lutSize) + (0.5 / lutSize);
    return clamp(texture(colorLut, uvw).rgb, 0.0, 1.0);
}
#endif
// AMD FidelityFX CAS sharpen-only adaptation. See NOTICE-CAS.txt.
// The CAS weights match the PyroWave shader. The transfer is gamma 2.0 (c * c and sqrt), a common CAS shortcut, in
// place of the sRGB curve: it saves the 18 pow() calls a pixel the exact curve costs, for a near-identical result.
mediump vec3 casLinear(mediump vec3 c) {
    return c * c;
}
mediump vec3 casEncoded(mediump vec3 c) {
    return sqrt(c);
}
mediump vec3 casSharpen(mediump vec3 center, mediump vec3 north, mediump vec3 west, mediump vec3 east,
                        mediump vec3 south, mediump float amount) {
    mediump float t = clamp(amount, 0.0, 1.0);
    if (t == 0.0) return center;
    mediump vec3 e = casLinear(center), b = casLinear(north), d = casLinear(west);
    mediump vec3 f = casLinear(east), h = casLinear(south);
    mediump vec3 mn = min(min(min(d, e), f), min(b, h));
    mediump vec3 mx = max(max(max(d, e), f), max(b, h));
    // 1.0e-3 rather than a smaller floor: FP16 flushes values under about 6.1e-5 to zero.
    mediump vec3 amp = sqrt(clamp(min(mn, vec3(1.0) - mx) / max(mx, vec3(1.0e-3)), 0.0, 1.0));
    mediump float peak = -1.0 / mix(8.0, 5.0, t); // AMD CasSetup sharpness mapping.
    mediump vec3 weight = amp * peak;
    mediump vec3 filtered = clamp((b * weight + d * weight + f * weight + h * weight + e) /
                                  (vec3(1.0) + 4.0 * weight), 0.0, 1.0);
    return clamp(mix(center, casEncoded(filtered), 1.5 * t), 0.0, 1.0); // 50% stronger contribution.
}

mediump vec3 loadColor(vec2 p) {
    return clamp(texture(source, p).rgb, 0.0, 1.0);
}

void main() {
    vec2 lo = 0.5 * sourceTexel;
    vec2 hi = vec2(1.0) - lo;
    vec2 center = clamp(uv, lo, hi);
    vec2 tc = (textureTransform * vec4(center, 0.0, 1.0)).xy;
    mediump vec3 rgb = loadColor(tc);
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
#ifdef LUT3D
    if (lutEnabled != 0) rgb = applyLut3D(rgb);
#endif
    color = vec4(rgb, 1.0);
}
