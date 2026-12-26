// The sky of the star map: fog of the old picture, stars in three depths, grid, radar range and what lies outside of it.
uniform sampler2D u_space;
uniform vec4 u_sheet;    // where the old picture is in it
uniform vec4 u_rect;    // the part of the map that is seen: left, top, width, height
uniform vec4 u_inner;   // no ship may go in here
uniform vec4 u_outer;   // no ship may go out of here
uniform vec2 u_screen;
uniform float u_unit;   // pixels for one unit of the map

vec3 stars(vec2 p, float depth, float size) {
    vec2 q = p / size;
    vec2 cell = floor(q);
    float h = hash(cell + depth * 71.);
    vec2 at = .2 + .6 * vec2(hash(cell + depth * 13. + 5.), hash(cell.yx + depth * 29. + 9.));
    float d = length(q - cell - at) * size;
    float power = step(.62, h) * pow((h - .62) / .38, 5.);
    vec3 tone = mix(vec3(1., .78, .6), vec3(.68, .82, 1.), hash(cell + 3.));
    return tone * (exp(-d * d / 1.6) * (.16 + 1.5 * power) * step(.45, h) + exp(-d / 5.) * power * .30);
}

// distance in units to the edge of a rectangle, above 0 inside
float within(vec4 r, vec2 m) {
    vec2 d = min(m - r.xy, r.xy + r.zw - m);
    return min(d.x, d.y);
}

void main() {
    vec2 m = u_rect.xy + vec2(v_uv.x, 1. - v_uv.y) * u_rect.zw;
    vec2 middle = u_rect.xy + u_rect.zw * .5;
    vec2 px = vec2(gl_FragCoord.x, u_screen.y - gl_FragCoord.y);
    vec2 far = middle + (m - middle) * .92 - (middle - vec2(504., 331.)) * .08;
    vec3 fog = texture2D(u_space, u_sheet.xy + clamp(far / vec2(1008., 662.), .002, .998) * u_sheet.zw).rgb;
    float grain = fbm(far * .09) * .5 + fbm(far * .31 + 40.) * .5;
    vec3 c = max(fog - vec3(.055, .055, .105), 0.) * (1.35 + grain * 1.5) + vec3(.008, .012, .026) * (.6 + grain);
    // every depth moves with its own speed
    for (int i = 0; i < 3; i++) {
        float k = float(i);
        c += stars(px + (middle * u_unit) * (.10 + .16 * k) + 900. * k, k, 58. + 34. * k) * (.5 + .25 * k);
    }

    float v = (texture2D(u_texture, v_uv).r - .5) * 40.;  // units inside the radar range
    float edge = v * u_unit;
    float seen = smoothstep(-3., 3., v);
    vec2 g = abs(fract(m / 50. + .5) - .5) * 50. * u_unit;
    float grid = 1. - smoothstep(.6, 1.6, min(g.x, g.y));
    c += vec3(.10, .22, .34) * grid * (.10 + .14 * seen);
    c = mix(c * vec3(.74, .72, .80), c * 1.12 + vec3(.004, .016, .024), seen);
    c += vec3(.20, .85, .95) * (exp(-edge * edge / 2.5) * .55 + exp(-abs(edge) / 14.) * .10 * step(0., edge));

    if (u_outer.z > 0.) {
        float in_ = within(u_outer, m);
        c = mix(c * .42 + vec3(.010, .004, .008), c, smoothstep(-1.5, 1.5, in_));
        c += vec3(1., .30, .22) * exp(-in_ * in_ * u_unit * u_unit / 3.) * .4;
    }
    if (u_inner.z > 0.) {
        float in_ = within(u_inner, m);
        c = mix(c, c * .42 + vec3(.012, .004, .008), smoothstep(-1.5, 1.5, in_));
        c += vec3(1., .30, .22) * exp(-in_ * in_ * u_unit * u_unit / 3.) * .4;
    }
    float map = within(vec4(0., 0., 1008., 662.), m);
    c *= smoothstep(-60., 0., map) * .85 + .15;
    gl_FragColor = vec4(c, 1.);
}
