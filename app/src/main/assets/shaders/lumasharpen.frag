#version 300 es
#extension GL_OES_EGL_image_external_essl3 : require
precision highp float;

uniform highp samplerExternalOES source;
uniform mat4 textureTransform;
uniform vec2 sourceTexel;
uniform float strength;
in vec2 uv;
out vec4 color;

vec3 loadColor(vec2 position) {
    position = clamp(position, 0.5 * sourceTexel, vec2(1.0) - 0.5 * sourceTexel);
    return texture(source, (textureTransform * vec4(position, 0.0, 1.0)).xy).rgb;
}

void main() {
    vec3 center = loadColor(uv);
    if (strength <= 0.0) {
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
    color = vec4(clamp(center + detail, 0.0, 1.0), 1.0);
}
