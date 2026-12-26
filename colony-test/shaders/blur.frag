uniform vec2 u_step;
void main() {
    vec3 s = vec3(0.);
    float w = 0.;
    for (int i = -6; i <= 6; i++) {
        float k = exp(-float(i * i) / 14.);
        s += k * texture2D(u_texture, v_uv + u_step * float(i)).rgb;
        w += k;
    }
    gl_FragColor = vec4(s / w, 1.);
}
