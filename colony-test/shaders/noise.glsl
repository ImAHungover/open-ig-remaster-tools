#version 120
#extension GL_ARB_shader_texture_lod : enable
varying vec4 v_color;
varying vec2 v_uv;
varying vec2 v_pos;
uniform sampler2D u_texture;
uniform sampler2D u_noise;
uniform float u_time;
float hash(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * .1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}
/** Smooth random values from a small random picture: much cheaper than hashing four corners. */
float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = p - i;
    return texture2D(u_noise, (i + f * f * (3. - 2. * f) + .5) / 256.).r;
}
float fbm(vec2 p) {
    return .5 * noise(p) + .27 * noise(p * 2.1 + 7.) + .15 * noise(p * 4.3 + 19.) + .08 * noise(p * 8.7 + 31.);
}
