#version 330
uniform sampler2D Mask;
layout(std140) uniform Effect {
    vec4 first, second, third, ffirst, fsecond, fthird;
    vec4 animation, pattern, edge;
};
in vec2 texCoord;
out vec4 fragColor;
#define resolution edge.zw
#define time animation.x
#define oct int(pattern.z)
#define factor pattern.x
#define moreGradient pattern.y
#define alpha2 animation.w

float random (in vec2 _st) {
    return fract(sin(dot(_st.xy, vec2(12.9898,78.233)))*43758.5453123);
}

float noise (in vec2 _st) {
    vec2 i = floor(_st);
    vec2 f = fract(_st);
    float a = random(i);
    float b = random(i + vec2(1.0, 0.0));
    float c = random(i + vec2(0.0, 1.0));
    float d = random(i + vec2(1.0, 1.0));
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(a, b, u.x) + (c - a)* u.y * (1.0 - u.x) + (d - b) * u.x * u.y;
}

float fbm( in vec2 _st) {
    float v = 0.0;
    float a = 0.5;
    vec2 shift = vec2(100.0);
    mat2 rot = mat2(cos(0.5), sin(0.5),
    -sin(0.5), cos(0.50));
    for (int i = 0; i < oct; ++i) {
        v += a * noise(_st);
        _st = rot * _st * 2.0 + shift;
        a *= 0.5;
    }
    return v;
}

vec3 smokeColor(vec4 a, vec4 b, vec4 c) {
    vec2 st = gl_FragCoord.xy / resolution * 3.;
    vec2 q = vec2(fbm(st), fbm(st + 1.));
    vec2 r = vec2(fbm(st + q + vec2(1.7,9.2) + 0.15*time),
                  fbm(st + q + vec2(8.3,2.8) + 0.126*time));
    float f = fbm(st + r);
    vec3 base = mix(a.rgb, b.rgb, clamp(length(q),0.,1.));
    return (f*f*f + .6*f*f + .5*f) * mix(base, c.rgb, clamp(abs(r.x),0.,1.));
}
vec3 getColor(vec4 centerCol) {
    float minrz = min(resolution.x, resolution.y);
    vec2 p = (((vec2(2.0, 2.0) * gl_FragCoord.xy) - resolution.xy) * vec2((moreGradient / min(resolution.x, resolution.y)), (moreGradient / min(resolution.x, resolution.y))));

    float t = 0.0;

    float time2 = 3.0 * time / 2.0;

    vec2 q = vec2(0.0);
    q.x = noise(p) * (2. - exp2(1. - pattern.z));
    q.y = noise(p + 1.) * (2. - exp2(1. - pattern.z));

    vec4 temp = vec4(vec3(noise(p + vec2(1.0)), noise(p + factor * q + vec2(1.7, 9.2) + 0.15 * time2), noise(p + factor * q + vec2(8.3, 2.8) + 0.126 * time2)), alpha2);
    return vec3(temp[0], temp[1], temp[2]);
}
float snow(vec2 uv, float scale)
{
    float w=1. - smoothstep(0., 1., -uv.y*(scale/10.));
    if (w<.1) return 0.;
    uv+=time/scale;uv.y+=time*2./scale;uv.x+=sin(uv.y+time*.5)/scale;
    uv*=scale;vec2 s=floor(uv), f=fract(uv), p;float k=3., d;
    p=.5+.35*sin(11.*fract(sin((s+scale)*mat2(7, 3, 6, 5))*5.))-f;d=length(p);k=min(d, k);
    k=smoothstep(0., k, sin(f.x+f.y)*0.01);
    return k*w;
}

bool selected(vec4 sampleColor) {
    if (animation.z > .5) return sampleColor.r > 0.;
    return sampleColor.a > 0. && sampleColor.r > .95 && sampleColor.b > .95 && sampleColor.g < .02;
}

void main() {
    vec4 center = texture(Mask, texCoord);
    bool inside = selected(center);
    vec4 base = inside ? ffirst : first;
    float alpha = inside ? animation.w * base.a : base.a;
    if (!inside) {
        if (animation.z > .5 && edge.x == 0.) discard;
        float coverage = 0.;
        vec4 vanilla = vec4(0.);
        int steps = clamp(int(edge.y), 1, max(1, int(edge.x)));
        for (int i = 1; i <= steps; ++i) {
            float radius = max(1., edge.x * float(i) / float(steps));
            for (int j = 0; j < 8; ++j) {
                float angle = float(j) * .78539816;
                vec2 offset = round(vec2(cos(angle), sin(angle)) * radius);
                vec4 neighbor = texture(Mask, texCoord + offset / resolution);
                if (selected(neighbor) && edge.x > 0.) coverage = max(coverage,
                    pattern.w > .5 ? 1. - float(i-1)/float(steps) : 1.);
                else if (animation.z < .5 && radius <= 1. && neighbor.a > 0. && !selected(neighbor))
                    vanilla = neighbor;
            }
            if (coverage > 0.) break;
        }
        if (coverage == 0.) {
            if (center.a > 0. || vanilla.a == 0.) discard;
            fragColor = vanilla;
            return;
        }
        alpha *= coverage;
    }
    if (alpha <= 0.) discard;
    vec3 rgb = base.rgb;
    int mode = int(animation.y);
    if (mode == 1) rgb = inside ? smokeColor(ffirst,fsecond,fthird) : smokeColor(first,second,third);
    if (mode == 2) rgb = getColor(center);
    if (mode == 3) {
        vec2 uv = (2.*gl_FragCoord.xy-resolution)/min(resolution.x,resolution.y);
        rgb *= snow(uv,10.) + snow(uv,8.) + snow(uv,6.) + snow(uv,5.);
    }
    if (mode == 4 && inside) rgb = mix(ffirst.rgb, fsecond.rgb,
        sin(length(gl_FragCoord.xy)/60. - time)*.5 + .5);
    fragColor = vec4(rgb,alpha);
}
