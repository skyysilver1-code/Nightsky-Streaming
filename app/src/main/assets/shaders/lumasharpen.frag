#version 300 es
#extension GL_OES_EGL_image_external_essl3 : require
precision highp float;

uniform highp samplerExternalOES source;
uniform mat4 textureTransform;
uniform vec2 sourceTexel;
uniform float strength;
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

vec3 loadColor(vec2 position) {
    position = clamp(position, 0.5 * sourceTexel, vec2(1.0) - 0.5 * sourceTexel);
    return texture(source, (textureTransform * vec4(position, 0.0, 1.0)).xy).rgb;
}

void main() {
    vec3 center = loadColor(uv);
    if (strength <= 0.0) {
#ifdef LUT3D
        if (lutEnabled != 0) center = applyLut3D(center);
#endif
        color = vec4(center, 1.0);
        return;
    }

    // Unsharp mask on Rec.709 luma. The clamp keeps overshoot modest around text and edges.
    const vec3 luma = vec3(0.2126, 0.7152, 0.0722);
    vec3 blur = 0.25 * (loadColor(uv + sourceTexel * vec2(-1.0, -1.0))
                     + loadColor(uv + sourceTexel * vec2( 1.0, -1.0))
                     + loadColor(uv + sourceTexel * vec2(-1.0,  1.0))
                     + loadColor(uv + sourceTexel * vec2( 1.0,  1.0)));
    float detail = strength * clamp(dot(center - blur, luma), -0.055, 0.055);
    vec3 rgb = clamp(center + detail, 0.0, 1.0);
#ifdef LUT3D
    if (lutEnabled != 0) rgb = applyLut3D(rgb);
#endif
    color = vec4(rgb, 1.0);
}
