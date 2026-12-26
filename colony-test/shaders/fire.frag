// Fireballs, flames and shock waves, made of noise only: no pictures, sharp at every zoom.
// v_color: kind (0 ball, .5 flame, 1 wave), age from 0 to 1, a number that makes each one different, strength.
uniform vec3 u_ambient;
vec3 hot(float h) {
    h = max(h, 0.);
    return vec3(2.9 * h, 1.75 * h * h, .95 * h * h * h * h);
}
void main() {
    vec2 p = v_uv * 2. - 1.; // y up
    float age = v_color.g;
    float seed = v_color.b * 97.;
    float power = v_color.a;
    if (v_color.r < .25) {
        float n = fbm(p * 2.1 + seed + vec2(0., -age * 1.4));
        float fine = fbm(p * 5.2 + n * 3. + seed * 1.7 + vec2(0., -age * 2.2));
        float r = length(p) + (n - .5) * .75 + (fine - .5) * .42;
        float body = smoothstep(.86, .48, r) * smoothstep(1., .9, length(p));
        // thin places burn out first, what is left is dark smoke
        float heat = 1.28 - age * 1.5 - r * .62 + (fine - .5) * 1.5;
        float a = body * (1. - smoothstep(.5, 1., age + (fine - .5) * .4));
        vec3 soot = u_ambient * (.10 + .22 * fine);
        gl_FragColor = vec4((hot(heat) * (.72 - age * .3) + soot) * a, a * (.92 - .35 * clamp(heat, 0., 1.))) * power;
    } else if (v_color.r < .75) {
        float h = v_uv.y;
        float t = u_time * 1.15 + seed;
        float n = fbm(vec2(p.x * 1.5 + seed, h * 1.7 - t));
        float fine = fbm(vec2(p.x * 3.4 - seed, h * 3.6 - t * 2.1));
        float x = p.x + (n - .5) * 1.7 * h + (fine - .5) * .9 * h;
        // several tongues from one bed of fire
        float tongue = noise(vec2(p.x * 2.6 + seed * 3., t * .55));
        float high = (.42 + .75 * tongue) * (1. - x * x * .9);
        float body = smoothstep(high, high * .25, h + (fine - .5) * .55) * smoothstep(.95, .6, abs(x)) * smoothstep(0., .22, h - p.x * p.x * .34 + (fine - .5) * .22) * smoothstep(1., .85, h);
        float heat = body * (1.12 - h * .75) - (1. - fine) * .22;
        float a = clamp(body * 1.3, 0., 1.);
        gl_FragColor = vec4(hot(heat) * .75, a * .5) * power * smoothstep(0., .1, age) * smoothstep(1., .8, age);
    } else {
        float r = length(p) + (fbm(p * 3. + seed) - .5) * .14;
        float ring = smoothstep(.55, .86, r) * smoothstep(.96, .88, r) * (1. - age);
        gl_FragColor = vec4(ring * (u_ambient * .8 + vec3(.6, .32, .12) * (1. - age)), ring * .6) * .7 * power;
    }
}
