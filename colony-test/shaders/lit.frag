// All light on ground, roads, buildings and tanks. The pictures are already multiplied with their alpha.
// Each building picture stands on the line between its left and right corner, like a sheet of card:
// that is enough to throw its own outline as a shadow and to be mirrored in wet roads.
uniform sampler2D u_shadow;   // red: landscape and tanks, green: ships, blue: dark corners at the walls
uniform sampler2D u_atlas;
uniform vec2 u_screen, u_view, u_texel;
uniform vec2 u_sun;           // where the shadow of one unit of height falls
uniform float u_shadows;       // 0 when it is too dark for the sun to throw any
uniform float u_fx, u_night, u_rain, u_mist, u_flash;
uniform vec3 u_day;           // the only light when the effects are off
uniform vec3 u_sunColor, u_skyColor, u_mistColor;
uniform vec4 u_lamp[LAMPS];
uniform vec3 u_lampColor[LAMPS];
uniform vec4 u_rect[HOUSES], u_uv[HOUSES], u_uvLight[HOUSES], u_base[HOUSES];
uniform vec2 u_right[HOUSES];
uniform float u_hurt[HOUSES]; // damage: 1 = lost, 1 to 2 = falling down, below 0 = how much is not built yet
// For each patch of the screen the numbers of the buildings that can shade it or be mirrored in it, then of its lamps; 255 ends a list.
uniform sampler2D u_lists;

int item(int k) {
    vec2 patch_ = floor(gl_FragCoord.xy / u_screen * vec2(PATCHES_X, PATCHES_Y));
    vec2 at = vec2(patch_.x * float(NEAR_HOUSES + NEAR_LAMPS) + float(k) + .5, patch_.y + .5);
    return int(texture2DLod(u_lists, at / vec2(PATCHES_X * (NEAR_HOUSES + NEAR_LAMPS), PATCHES_Y), 0.).a * 255. + .5);
}

float lum(vec2 uv) {
    return dot(texture2D(u_texture, uv).rgb, vec3(.3, .6, .1));
}

float slope(int i) {
    return (u_right[i].y - u_base[i].y) / (u_right[i].x - u_base[i].x);
}

/** The y of the front walls of a building at this x. */
float front(int i, float x) {
    vec4 b = u_base[i];
    return x < b.z ? mix(b.y, b.w, (x - b.x) / (b.z - b.x)) : mix(b.w, u_right[i].y, (x - b.z) / (u_right[i].x - b.z));
}

/** How high the walls of a lost or unfinished building stand at this x. */
float stump(int i, float x) {
    if (u_hurt[i] < 0.) {
        return u_rect[i].w * (1. + u_hurt[i]) + 3. * noise(vec2(x / 6., float(i)));
    }
    float torn = 1. + 46. * pow(noise(vec2(x / 17., float(i) * 3.)), 3.) + 6. * noise(vec2(x / 2.9, 7.));
    return mix(u_rect[i].w, torn, smoothstep(0., 1., u_hurt[i] - 1.));
}

/** Is the ground point inside the floor of this building? */
bool inside(int i, vec2 g) {
    vec2 a = u_base[i].zw - u_base[i].xy;
    vec2 b = u_right[i] - u_base[i].zw;
    vec2 d = g - u_base[i].xy;
    vec2 q = vec2(d.x * b.y - d.y * b.x, a.x * d.y - a.y * d.x) / (a.x * b.y - a.y * b.x);
    return q.x > 0. && q.x < 1. && q.y > 0. && q.y < 1.;
}

/** Broken stones in the light of the sun. */
float stones(vec2 p) {
    return noise(p / vec2(7., 4.4)) * .5 + noise(p / vec2(2.9, 1.9)) * .33 + noise(p / vec2(1.2, .8)) * .17;
}

/** How much sun reaches the point at height z above the ground point g. */
float sunlight(vec2 g, float z, float self) {
    float s = 1.;
    for (int k = 0; k < NEAR_HOUSES; k++) {
        int i = item(k);
        if (i > 254) {
            break;
        }
        if (abs(float(i) - self) < .5) {
            continue;
        }
        if (u_hurt[i] < 0. && inside(i, g)) {
            continue; // the picture is flat, so it can't cast a shadow on its own building site
        }
        float m = slope(i);
        float t = (g.y - u_base[i].y - m * (g.x - u_base[i].x)) / (u_sun.y - m * u_sun.x);
        if (t <= 0.) {
            continue;
        }
        vec2 p = g - u_sun * t;
        if ((u_hurt[i] > 1. || u_hurt[i] < 0.) && z + t > stump(i, p.x)) {
            continue;
        }
        vec2 q = (vec2(p.x, p.y - z - t) - u_rect[i].xy) / u_rect[i].zw;
        vec2 soft = (.6 + t * .05) / u_rect[i].zw;
        if (q.x < -soft.x || q.y < -soft.y || q.x > 1. + soft.x || q.y > 1. + soft.y) {
            continue;
        }
        float a = 0.;
        for (int j = 0; j < 8; j++) {
            float w = float(j) * .785 + .4;
            vec2 o = q + vec2(cos(w), sin(w)) * soft * (mod(float(j), 2.) * .55 + .45);
            if (o.x > 0. && o.y > 0. && o.x < 1. && o.y < 1.) {
                a += texture2DLod(u_atlas, u_uv[i].xy + o * u_uv[i].zw, 2.).a;
            }
        }
        s = min(s, 1. - a / 8.);
    }
    return s;
}

/** What a mirror on the ground shows at p; the last number tells how clear it is. */
vec4 mirror(vec2 p, vec3 day) {
    float best = 1e6;
    vec4 r = vec4(0.);
    for (int n = 0; n < NEAR_HOUSES; n++) {
        int i = item(n);
        if (i > 254) {
            break;
        }
        if (p.x <= u_base[i].x || p.x >= u_right[i].x) {
            continue;
        }
        float y = front(i, p.x);
        float d = p.y - y;
        vec2 q = (vec2(p.x, y - d) - u_rect[i].xy) / u_rect[i].zw;
        if (d > 0. && d < best && q.y > 0. && !((u_hurt[i] > 1. || u_hurt[i] < 0.) && d > stump(i, p.x))) {
            best = d;
            vec4 c = texture2DLod(u_atlas, u_uv[i].xy + q * u_uv[i].zw, 2.);
            vec3 light = vec3(0.);
            for (int k = 0; k < 4; k++) { // wet roads draw lamps out into long streaks
                float y2 = q.y + (float(k) - 1.5) * .022;
                if (y2 > 0. && y2 < 1.) {
                    light += texture2DLod(u_atlas, u_uvLight[i].xy + vec2(q.x, y2) * u_uvLight[i].zw, 2.).rgb;
                }
            }
            r = vec4(c.rgb * day + light * u_night * 1.7 * max(0., 1. - 1.5 * abs(u_hurt[i])), c.a) * exp(-d / 130.);
        }
    }
    return r;
}

/** Height of the rough ground: blades on grass, small waves on sand. */
float rough(vec2 p, float grass) {
    return mix(noise(p * vec2(.55, 1.5)) * .6 + noise(p * vec2(1.7, 3.1)) * .4, noise(p * vec2(2.3, .9)) * .6 + noise(p * vec2(4.1, 1.9)) * .4, grass);
}

/** Rings of rain drops. */
float rings(vec2 p) {
    float r = 0.;
    for (int k = 0; k < 2; k++) {
        vec2 g = (p + float(k) * vec2(5., 3.)) / vec2(11., 7.);
        vec2 id = floor(g);
        float h = hash(id + float(k) * 41.);
        float t = fract(u_time * 1.4 + h);
        vec2 c = vec2(.3 + .4 * hash(id + 3.), .3 + .4 * hash(id + 9.));
        float d = length((fract(g) - c) * vec2(11., 11.));
        r += max(0., 1. - abs(d - t * 4.) * 1.5) * (1. - t);
    }
    return r;
}

void main() {
    float self = floor(v_color.r * 255. + .5);
    float kind = floor(v_color.g * 4. + .5); // 0 ground, 1 road, 2 building, 3 landscape, 4 vehicle
    vec2 screen = gl_FragCoord.xy / u_screen;
    vec4 c;
    if (kind < .5) {
        // break the straight edges between grass and sand
        vec2 w = vec2(noise(v_pos / 13.) - .5, noise(v_pos / 13. + 50.) - .5) * 15. + vec2(noise(v_pos * .9) - .5, noise(v_pos * .9 + 80.) - .5) * 7.;
        c = texture2D(u_texture, screen + w * vec2(1., -1.) / u_view * u_fx);
        // blades, sand waves, pebbles and flowers; they fade out when the camera is far away
        float near = clamp(u_screen.x / u_view.x / 3. - .35, 0., 1.);
        float grass = smoothstep(-.02, .06, c.g - c.r);
        vec2 sunward = -normalize(u_sun) * .55;
        float bump = rough(v_pos, grass) - rough(v_pos + sunward, grass);
        c.rgb *= 1. - bump * near * mix(.55, 1.1, grass);
        c.rgb *= .92 + .16 * noise(v_pos * 1.3);
        vec2 cell = floor(v_pos / vec2(9., 6.));
        float h = hash(cell);
        if (h > .84) {
            vec2 at = (cell + .25 + .5 * vec2(hash(cell + 5.), hash(cell + 11.))) * vec2(9., 6.);
            vec2 size = vec2(1., .7) * (.45 + 1.0 * hash(cell + 17.));
            float stone = 1. - smoothstep(.75, 1.1, length((v_pos - at) / size));
            float dark = 1. - smoothstep(.6, 1.2, length((v_pos - at - u_sun * .7) / size));
            vec3 tone = grass > .5 ? (h > .95 ? vec3(.95, .85, .3) : h > .92 ? vec3(.9, .9, .95) : c.rgb * .6) : c.rgb * (.75 + .6 * hash(cell + 23.));
            c.rgb = mix(c.rgb * (1. - .45 * dark * near), tone * (1. - .3 * dot((v_pos - at) / size, -sunward)), stone * near);
        }
    } else {
        c = texture2D(u_texture, v_uv);
        if (kind == 2. && v_color.b < .5 && c.b > c.r + .16 && c.b > c.g * .98) {
            // the painted waterfall runs down and glitters
            vec2 p = v_pos * vec2(.5, .3) - vec2(0., u_time * 3.2);
            vec2 push = vec2(noise(p) - .5, noise(p + 40.) - .5);
            vec4 moved = texture2D(u_texture, v_uv + push * u_texel * vec2(9., 14.));
            if (moved.b > moved.r + .1) {
                c = moved;
            }
            float foam = pow(noise(v_pos * vec2(.45, .22) - vec2(0., u_time * 2.6)) * .65 + noise(v_pos * vec2(1.1, .6) - vec2(0., u_time * 5.)) * .35, 4.);
            c.rgb += foam * vec3(.55, .75, .85);
        }
    }
    bool rubble = false;
    vec3 ember = vec3(0.);
    if (kind > 1.5 && kind < 2.5 && u_hurt[int(self)] > 0.) {
        int i = int(self);
        float hurt = min(u_hurt[i], 1.);
        float soot = smoothstep(.66 - .42 * hurt, .86 - .42 * hurt, fbm(v_pos / 26. + self * 9.));
        c.rgb *= 1. - .72 * soot * min(1., hurt * 2.) * (u_hurt[i] > 1. ? .7 : 1.);
        float over = front(i, v_pos.x) - v_pos.y - stump(i, v_pos.x);
        if (u_hurt[i] > 1. && over > 0.) {
            // above the torn walls: the heap of stones on the floor of the building, or nothing
            vec2 a = u_base[i].zw - u_base[i].xy;
            vec2 b = u_right[i] - u_base[i].zw;
            float pile = stones(v_pos * .6 + self);
            float area = a.x * b.y - a.y * b.x;
            vec2 d = v_pos - u_base[i].xy;
            vec2 floor_ = vec2(d.x * b.y - d.y * b.x, a.x * d.y - a.y * d.x) / area;
            d.y += 13. * pile;
            vec2 top = vec2(d.x * b.y - d.y * b.x, a.x * d.y - a.y * d.x) / area;
            // the floor itself or a stone that stands on it
            if (max(abs(floor_.x - .5), abs(floor_.y - .5)) > .485 && max(abs(top.x - .5), abs(top.y - .5)) > .485) {
                discard;
            }
            rubble = true;
            float h = stones(v_pos + self);
            float shade = 1. + 3.2 * (h - stones(v_pos + self - normalize(u_sun) * 1.1));
            c = vec4(mix(vec3(.20, .185, .175), vec3(.62, .58, .54), smoothstep(.35, .7, h)) * clamp(shade, .3, 1.9) * (.55 + .7 * pile), 1.);
        }
        if (u_hurt[i] > 1.) {
            float glow = smoothstep(.62, .80, fbm(v_pos / vec2(19., 12.) + self)) * smoothstep(.45, .8, noise(v_pos / vec2(2.1, 1.4))) * (.6 + .4 * noise(vec2(u_time * .8, v_pos.x / 20.)));
            float edge = rubble ? 0. : smoothstep(-2.5, 0., over);
            ember = vec3(1.5, .38, .06) * (rubble ? glow * 1.3 : edge * .28) * (.35 + .65 * u_night);
        }
    }
    if (kind > 1.5 && kind < 2.5 && u_hurt[int(self)] < 0. && front(int(self), v_pos.x) - v_pos.y > stump(int(self), v_pos.x)) {
        discard; // not built yet
    }
    if (kind > 3.5) {
        c.rgb *= v_color.b; // burnt out
        c *= v_color.a;
    }
    if (c.a < .004) {
        discard;
    }
    if (u_fx < .5) {
        gl_FragColor = vec4(c.rgb * u_day, c.a);
        return;
    }
    // snow, pale sand and silver walls would burn out in the sun
    c.rgb *= 1. - (kind < .5 ? .34 : .18) * smoothstep(.5, .85, dot(c.rgb, vec3(.3, .6, .1)));
    if (kind < .5 || kind == 3.) {
        // big soft patches, so the ground does not look like one repeated tile
        float big = fbm(v_pos / vec2(260., 150.));
        c.rgb *= (.8 + .5 * big) * mix(vec3(1.04, .98, .9), vec3(.96, 1.03, 1.02), big);
    }

    if (kind == 1.) {
        // asphalt: grain and stains
        float stain = fbm(v_pos / vec2(46., 27.));
        c.rgb *= (.94 + .12 * noise(v_pos * 3.3)) * (.80 + .42 * stain);
    }

    vec2 g = v_pos;  // the ground point below this pixel, and its height above it
    float z = 0.;
    vec2 wall = v_pos; // the same for the front walls
    float up = 0.;
    if (kind > 1.5 && kind < 2.5 && !rubble) {
        int i = int(self);
        float y = u_base[i].y + slope(i) * (v_pos.x - u_base[i].x);
        g.y = max(y, v_pos.y);
        z = g.y - v_pos.y;
        wall.y = max(front(i, v_pos.x), v_pos.y);
        up = wall.y - v_pos.y;
    }

    vec3 flat_ = texture2D(u_shadow, screen).rgb;
    float sun = (u_shadows > .5 ? sunlight(g, z, self) : 1.) * (1. - .85 * flat_.g * step(z, 1.));
    float corner = 0.;
    if (kind < 1.5) {
        sun *= 1. - .85 * flat_.r;
        corner = flat_.b;
    }
    float cloud = smoothstep(.42, .68, fbm((g + vec2(u_time * 14., u_time * 5.)) / vec2(420., 260.)));
    sun *= 1. - (.4 + .45 * u_rain) * cloud;
    sun *= 1. - .75 * u_rain;

    if (kind > 1.5 && kind < 3.5 && !rubble) {
        // painted light and dark tell the shape: sides that look to the sun get more of it
        vec2 e = u_texel * 2.4;
        vec2 slopeOf = vec2(lum(v_uv + vec2(e.x, 0.)) - lum(v_uv - vec2(e.x, 0.)), lum(v_uv + vec2(0., e.y)) - lum(v_uv - vec2(0., e.y)));
        sun *= clamp(1. + dot(slopeOf, normalize(u_sun)) * 1.35, .55, 1.6);
        sun += sun * pow(lum(v_uv), 3.) * .5;
        corner = .45 * exp(-up / 16.);
    }

    vec3 light = u_sunColor * sun + (u_skyColor * (1. - .25 * u_rain) + u_flash) * (1. - .6 * corner);
    vec3 lamps = vec3(0.);
    vec3 shine = vec3(0.);
    for (int k = 0; k < NEAR_LAMPS; k++) {
        int i = item(NEAR_HOUSES + k);
        if (i > 254) {
            break;
        }
        vec2 d = (wall - u_lamp[i].xy) * vec2(1., 2.);
        float f = max(0., 1. - (dot(d, d) + up * up * .55) / (u_lamp[i].z * u_lamp[i].z));
        lamps += u_lampColor[i] * (u_lamp[i].w * f * f);
        vec2 s = (v_pos - u_lamp[i].xy) / vec2(u_lamp[i].z * .22, u_lamp[i].z * .75);
        shine += u_lampColor[i] * u_lamp[i].w * pow(max(0., 1. - dot(s, s)), 2.);
    }

    light += lamps / (1. + .85 * max(lamps.r, lamps.b)); // several lamps together do not burn out to white
    vec3 col = c.rgb * light;
    if (kind < 1.5) {
        float pool = smoothstep(.47, .6, fbm(v_pos / vec2(34., 19.)));
        float wet = u_rain * (kind > .5 ? .62 + .38 * pool : .6 * pool) + (kind > .5 ? .13 : 0.);
        float ring = u_rain * rings(v_pos);
        vec2 q = v_pos + vec2(noise(v_pos * vec2(.10, .32) + u_time * .5) - .5, 0.) * 2.2 + ring * .7;
        vec4 m = mirror(q, u_sunColor * .5 * (1. - .7 * u_rain) + u_skyColor);
        vec3 sky = (u_skyColor * .75 + u_flash) * (.75 + .5 * fbm(v_pos / 90. - u_time * .05));
        vec3 wetColor = col * .5 + mix(sky * .55, m.rgb * 1.2, m.a) + shine * .42 + ring * u_skyColor * .5;
        col = mix(col, wetColor, wet * c.a);
    }

    float mist = u_mist * exp(-max(up, z * .6) / 42.) * smoothstep(.22, .75, fbm(vec2(g.x + u_time * 9., g.y * 2.) / 190.));
    col = mix(col, (u_mistColor + (light - u_skyColor) * .25) * c.a, mist);
    gl_FragColor = vec4(col + ember, c.a);
}
