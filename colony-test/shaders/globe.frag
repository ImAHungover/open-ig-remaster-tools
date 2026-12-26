// A turning planet out of a flat map of it, with sun, air and the lights of its cities. The square is 1.4 times as wide as the planet.
uniform vec4 u_globes[7];  // where each map is in the texture
uniform vec3 u_air[7];
uniform float u_mapWidth;  // of one map, in dots
void main() {
    // color: where the turn starts, which map, how many lights at night, brightness
    int k = int(v_color.g * 255. + .5);
    float start = v_color.r;
    vec2 p = (v_uv - .5) * 2.8;
    float px = fwidth(p.x);
    float d = length(p);
    vec3 n = vec3(p.x, -p.y, sqrt(max(0., 1. - d * d)));
    vec3 sun = normalize(vec3(.72, .42, .50));
    float sunny = dot(n, sun);

    float lean = (start - .5) * .9;
    vec3 q = vec3(n.x * cos(lean) + n.y * sin(lean), n.y * cos(lean) - n.x * sin(lean), n.z);
    float lat = asin(clamp(q.y, -1., 1.));
    float lon = atan(q.x, q.z);
    vec2 on = vec2(fract(lon / 6.2832 + start - u_time * .006), .5 - lat / 3.1416);
    vec4 r = u_globes[k];
    float lod = max(0., log2(u_mapWidth / 6.2832 * px));
    vec3 c = texture2DLod(u_texture, r.xy + clamp(on, .002, .998) * r.zw, min(lod, 4.)).rgb;
    c = pow(c, vec3(1.3));
    float close = smoothstep(.03, .008, px);
    c *= 1. + close * (fbm(on * vec2(300., 150.)) - .5) * .7;

    float day = smoothstep(-.08, .85, sunny);
    float sea = clamp((c.b - max(c.r, c.g)) * 3., 0., 1.);
    vec3 look = c * (day * 1.3 + .018);
    look += vec3(1., .93, .8) * sea * pow(max(0., dot(reflect(-sun, n), vec3(0., 0., 1.))), 24.) * .55 * day;
    // cities: small groups of lamps, more where more people live
    vec2 town = on * vec2(150., 75.);
    float lamps = smoothstep(.52, .62, noise(on * vec2(22., 11.) + start * 50.)) * smoothstep(.55, .80, noise(town) * (.55 + .45 * noise(town * 3.1)) + .25 * v_color.b);
    look += vec3(1., .62, .26) * lamps * v_color.b * (1. - smoothstep(-.18, .10, sunny)) * (1. - .7 * sea) * 1.1;
    // air: a bright seam on the sunny side
    vec3 air = u_air[k];
    float seam = pow(1. - n.z, 2.6);
    look = mix(look, air * (day * 1.25 + .02), seam * .62);

    float body = 1. - smoothstep(1. - px, 1. + px, d);
    float side = smoothstep(-.45, .8, dot(normalize(p * vec2(1., -1.) + .0001), sun.xy / length(sun.xy)));
    float halo = exp(-max(0., d - 1.) * 15.) * (1. - body) * side * smoothstep(1.4, 1.2, d);
    gl_FragColor = vec4(look * body + air * halo * .75, body) * v_color.a;
}
