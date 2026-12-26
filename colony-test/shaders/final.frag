// Glow, falling rain, film colours.
uniform sampler2D u_bloom, u_bloomWide;
uniform vec2 u_screen;
uniform float u_fx, u_night, u_rain, u_flash;
uniform vec3 u_skyColor;
void main() {
    vec3 plain = texture2D(u_texture, v_uv).rgb;
    vec3 c = plain + texture2D(u_bloom, v_uv).rgb * .55 + texture2D(u_bloomWide, v_uv).rgb * .6;

    float rain = 0.;
    for (int k = 0; k < 3; k++) {
        float size = 1. + float(k) * .6;
        vec2 p = gl_FragCoord.xy / u_screen.y * vec2(330., 7.) / size;
        p.x += gl_FragCoord.y / u_screen.y * 34. / size;
        float row = floor(p.x);
        float h = hash(vec2(row, float(k) * 17.));
        float y = p.y + u_time * (9. + 5. * h) / size + h * 40.;
        float drop = step(.8, hash(vec2(row, floor(y))));
        float f = fract(y);
        rain += drop * smoothstep(0., .1, f) * smoothstep(.55, .1, f) * (1. - abs(fract(p.x) * 2. - 1.)) * (.25 + .15 * float(k));
    }
    c += rain * u_rain * (u_skyColor * .9 + .06 + u_flash);

    // soft shoulder, so bright spots keep their colour
    vec3 over = max(c - .7, 0.);
    c = min(c, .7) + .3 * (1. - exp(-over / .3));
    float l = dot(c, vec3(.3, .59, .11));
    c = mix(vec3(l), c, 1.16 - .3 * u_rain);
    c = mix(c, c * c * (3. - 2. * c), .18);
    c = mix(c * vec3(.93, 1., 1.08) + vec3(0., .006, .014), c * vec3(1.04, 1., .95), smoothstep(.1, .7, l));
    vec2 v = v_uv - .5;
    c *= 1. - .5 * dot(v, v);
    c += (hash(gl_FragCoord.xy + fract(u_time)) - .5) / 200.;
    gl_FragColor = vec4(mix(plain, c, u_fx), 1.);
}
