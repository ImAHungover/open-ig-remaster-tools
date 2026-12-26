// One radar: how far inside or outside of its circle this place is. Several are joined with "the greatest wins".
void main() {
    float half_ = floor(v_color.r * 255. + .5);
    float inside = half_ - 20. - length(v_uv - .5) * 2. * half_;
    gl_FragColor = vec4(vec3(.5 + inside / 40.), 1.);
}
