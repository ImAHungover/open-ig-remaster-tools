uniform float u_limit;
void main() {
    vec3 c = min(texture2D(u_texture, v_uv).rgb, 4.);
    float m = max(c.r, max(c.g, c.b));
    gl_FragColor = vec4(c * max(0., m - u_limit) / max(m, .001), 1.);
}
