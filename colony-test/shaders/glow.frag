// Lamps, windows, engine fire. May be brighter than white; the bloom takes it from there.
uniform float u_power;
uniform float u_twinkle;
void main() {
    vec4 c = texture2D(u_texture, v_uv) * v_color;
    float off = .75 * smoothstep(.58, .8, noise(v_pos / 6. + vec2(u_time * .07, u_time * .04)));
    gl_FragColor = vec4(c.rgb * u_power, c.a) * (1. - off * u_twinkle);
}
