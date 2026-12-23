package com.vidayretiroconh.jubimusica.ui.components

/**
 * Programas de luz (AGSL) que corre la tarjeta gráfica del celular, pixel por pixel.
 * Cada uno devuelve luz que se SUMA a lo que hay detrás (alfa = cuánto oscurece el fondo),
 * así el efecto brilla encima del video borroso o de la portada sin taparlos.
 *
 * Todos reciben: res (tamaño), t (segundos), inten (intensidad 0..1), c1 y c2 (colores),
 * graves, medios, agudos, energia (0..1) y golpe (1 justo en el golpe del bajo y se apaga).
 */
object Sombreadores {

    private const val COMUNES = """
uniform float2 res;
uniform float t;
uniform float inten;
uniform float3 c1;
uniform float3 c2;
uniform float graves;
uniform float medios;
uniform float agudos;
uniform float energia;
uniform float golpe;

float hash(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}
float ruido(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + float2(1.0, 0.0)), u.x),
               mix(hash(i + float2(0.0, 1.0)), hash(i + float2(1.0, 1.0)), u.x), u.y);
}
// exp y pow con el exponente acotado: nunca se desbordan (en ninguna tarjeta gráfica)
float ex(float x) { return exp(max(x, -40.0)); }
float pw(float b, float e) { return exp2(max(e * log2(max(b, 0.000001)), -40.0)); }
// La luz se suma encima: alfa = lo que oscurece el fondo, pero nunca menor que la luz (color premultiplicado válido)
half4 salida(float3 luz, float sombra) {
    float3 l = clamp(luz * inten, 0.0, 1.0);
    float a = clamp(max(sombra * inten, max(l.r, max(l.g, l.b))), 0.0, 1.0);
    return half4(half3(l), half(a));
}
float fbm(float2 p) {
    float v = 0.0;
    float a = 0.5;
    for (int i = 0; i < 5; i++) {
        v += a * ruido(p);
        p = p * 2.03 + float2(1.7, 9.2);
        a *= 0.5;
    }
    return v;
}
"""

    /** AGUA: superficie líquida oscura; cada golpe del bajo deja caer una gota que abre anillos. */
    val AGUA = COMUNES + """
uniform float4 g0; uniform float4 g1; uniform float4 g2; uniform float4 g3;
uniform float4 g4; uniform float4 g5; uniform float4 g6; uniform float4 g7;

float onda(float2 p, float4 g) {
    float edad = t - g.z;
    float vivo = step(0.0, edad) * step(edad, 4.5);
    float d = length(p - g.xy);
    float fr = d - edad * 0.42;
    float env = ex(-fr * fr * 22.0) * ex(-edad * 0.85) * g.w * vivo;
    return env * cos(fr * 48.0) * 0.03 / (1.0 + d * 1.5);
}
float altura(float2 p) {
    float h = 0.0025 * (sin(p.x * 8.0 + t * 1.1) + sin(p.y * 6.5 - t * 0.9) + sin((p.x - p.y) * 10.0 + t * 0.6)) * (0.5 + energia);
    h += onda(p, g0) + onda(p, g1) + onda(p, g2) + onda(p, g3);
    h += onda(p, g4) + onda(p, g5) + onda(p, g6) + onda(p, g7);
    return h;
}
half4 main(float2 fc) {
    float2 p = (fc - 0.5 * res) / res.y;
    float e = 2.0 / res.y;
    float h0 = altura(p);
    float hx = altura(p + float2(e, 0.0)) - h0;
    float hy = altura(p + float2(0.0, e)) - h0;
    float3 n = normalize(float3(-hx / e, -hy / e, 1.0));
    float3 L = normalize(float3(-0.35, -0.55, 0.75));
    float3 R = reflect(-L, n);
    float brillo = pw(max(R.z, 0.0), 70.0);
    float pend = clamp(length(float2(hx, hy)) / e, 0.0, 3.0);
    float r = length(p);
    float3 luz = c1 * (0.10 + 0.28 * graves + 0.10 * golpe) * ex(-r * r * 2.2);
    luz += mix(c1, c2, clamp(p.y + 0.5, 0.0, 1.0)) * pw(pend / 3.0, 1.4) * 1.1;
    luz += float3(1.0, 0.96, 0.88) * brillo * 0.85;
    luz *= 1.0 - smoothstep(0.55, 1.25, r) * 0.6;
    float sombra = 0.25 + 0.2 * smoothstep(0.3, 1.2, r);
    return salida(luz, sombra);
}
"""

    /** AURORA: tres cortinas de luz boreal; la de abajo sigue los graves, la de en medio la voz, la de arriba los agudos. */
    val AURORA = COMUNES + """
half4 main(float2 fc) {
    float2 uv = fc / res;
    float asp = res.x / res.y;
    float x = uv.x * asp;
    float3 luz = float3(0.0);
    for (int i = 0; i < 3; i++) {
        float fi = float(i);
        float forma0 = fbm(float2(x * 1.3 + fi * 3.1, t * 0.07 + fi));
        float y0 = 0.30 + fi * 0.16 + (forma0 - 0.5) * 0.45 + 0.05 * sin(x * 2.0 + t * 0.3 + fi);
        float sube = max(y0 - uv.y, 0.0);
        float bajo = max(uv.y - y0, 0.0);
        float forma = ex(-sube * 5.5) * ex(-bajo * bajo * 900.0);
        float rayos = 0.45 + 0.75 * pw(fbm(float2(x * 14.0 + fi * 5.0, t * 0.22 + fi)), 1.5);
        float e = i == 0 ? graves : (i == 1 ? medios : agudos);
        float fuerza = 0.35 + e * 1.3 + golpe * 0.25;
        float3 col = mix(c1, c2, fi * 0.5);
        col = mix(col, float3(1.0), ex(-bajo * bajo * 3000.0) * 0.35);
        luz += col * forma * rayos * fuerza * 0.62;
    }
    // estrellitas lejanas
    float2 cel = floor(fc / 7.0);
    float est = step(0.996, hash(cel)) * (0.5 + 0.5 * sin(t * 2.0 + hash(cel + 3.0) * 40.0));
    luz += float3(est) * 0.35 * (1.0 - uv.y);
    return salida(luz, 0.30);
}
"""

    /** LAVA: gotas líquidas que se mueven lento, se funden entre sí y se inflan con el bajo. */
    val LAVA = COMUNES + """
half4 main(float2 fc) {
    float2 p = (fc - 0.5 * res) / res.y;
    float asp = res.x / res.y;
    float f = 0.0;
    float2 grad = float2(0.0);
    for (int i = 0; i < 7; i++) {
        float fi = float(i);
        float2 c = float2(sin(t * (0.21 + fi * 0.037) + fi * 1.7) * 0.36 * asp,
                          cos(t * (0.17 + fi * 0.029) + fi * 2.3) * 0.36);
        float r = 0.075 + 0.03 * sin(fi * 1.3) + graves * 0.05 + golpe * 0.025;
        float2 d = p - c;
        float dd = dot(d, d) + 0.0001;
        f += r * r / dd;
        grad += -2.0 * r * r * d / (dd * dd);
    }
    float borde = smoothstep(0.9, 1.15, f);
    float inclina = clamp(1.25 / f, 0.0, 1.0) * 0.85;
    float3 n = normalize(float3(-normalize(grad + float2(0.00001, 0.0)) * inclina, 1.0));
    float3 L = normalize(float3(-0.4, -0.6, 0.7));
    float brillo = pw(max(reflect(-L, n).z, 0.0), 30.0);
    float3 col = mix(c1, c2, clamp(0.5 + p.y * 1.2 + 0.25 * sin(t * 0.2), 0.0, 1.0));
    float3 luz = col * borde * (0.55 + 0.45 * dot(n, L));
    luz += float3(1.0, 0.95, 0.9) * brillo * borde * 0.9;
    luz += col * smoothstep(0.35, 1.0, f) * (1.0 - borde) * 0.35;
    return salida(luz, 0.30);
}
"""

    /** ECLIPSE: un sol negro con corona de fuego; respira con el bajo y sus filamentos crecen con los agudos. */
    val ECLIPSE = COMUNES + """
half4 main(float2 fc) {
    float2 p = (fc - 0.5 * res) / res.y;
    float r = length(p);
    float a = atan(p.y, p.x);
    float R = 0.19 + graves * 0.035 + golpe * 0.02;
    float fil = fbm(float2(a * 3.0 + t * 0.08, r * 4.0 - t * 0.35));
    float fil2 = fbm(float2(a * 7.0 - t * 0.05, r * 9.0 - t * 0.6));
    float fuera = max(r - R, 0.0);
    float corona = ex(-fuera * (7.0 - agudos * 3.0)) * (0.35 + 1.8 * fil * fil2);
    float anillo = ex(-abs(r - R) * 120.0);
    float3 col = mix(c2, c1, ex(-fuera * 6.0));
    col = mix(col, float3(1.0, 0.97, 0.9), anillo * 0.8);
    float3 luz = col * (corona * (0.5 + energia) + anillo * 1.4);
    float ang = t * 0.15;
    float2 dp = p - float2(cos(ang), sin(ang)) * R;
    luz += float3(1.0, 0.95, 0.85) * (0.006 / (dot(dp, dp) + 0.0015)) * (0.25 + golpe * 0.6) * 0.12;
    float tapa = smoothstep(R - 0.004, R + 0.002, r);
    luz *= tapa;
    float sombra = 0.30 + 0.65 * (1.0 - tapa);
    return salida(luz, sombra);
}
"""

    /** NEBULOSA: humo cósmico que se dobla sobre sí mismo; la energía de la canción lo ilumina. */
    val BRUMA = COMUNES + """
half4 main(float2 fc) {
    float2 p = fc / res.y * 1.6;
    float tt = t * 0.06;
    float2 q = float2(fbm(p + float2(0.0, tt)), fbm(p + float2(5.2, 1.3) - tt));
    float2 r = float2(fbm(p + 3.5 * q + float2(1.7, 9.2) + tt * 1.5), fbm(p + 3.5 * q + float2(8.3, 2.8) - tt));
    float f = fbm(p + 3.0 * r + float2(0.0, -t * 0.04 * (1.0 + energia)));
    float3 col = mix(c1 * 0.6, c2, clamp(f * f * 2.0, 0.0, 1.0));
    col = mix(col, float3(1.0, 0.95, 0.9) * 0.9, clamp(length(q) * 0.4 - 0.1, 0.0, 1.0) * 0.4);
    float brillo = f * f * 2.4 * (0.55 + energia * 0.9 + golpe * 0.3);
    return salida(col * brillo, 0.30);
}
"""
}
