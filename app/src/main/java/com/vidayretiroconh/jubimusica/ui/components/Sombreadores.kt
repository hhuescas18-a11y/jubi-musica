package com.vidayretiroconh.jubimusica.ui.components

/**
 * Programas de luz (AGSL) que corre la tarjeta gráfica del celular, pixel por pixel.
 * Cada uno devuelve luz que se SUMA a lo que hay detrás (alfa = cuánto oscurece el fondo),
 * así el efecto brilla encima del video borroso o de la portada sin taparlos.
 *
 * Todos reciben: res (tamaño), t (segundos), inten (intensidad 0..1), c1 y c2 (colores),
 * graves, medios, agudos, energia (0..1) y golpe (el latido: 1 en cada golpe o pulso de la canción).
 * El tiempo t es el reloj MUSICAL: avanza lento en canciones tranquilas y rápido en las movidas.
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
uniform float treal;
uniform float fase;
uniform float realce;
uniform float vaiven;
uniform float viaje;
uniform float chasquido;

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

    /** CONCIERTO: 7 reflectores con haces de luz que atraviesan humo; cambian de figura en cada golpe (los ángulos llegan en angA/angB). */
    val CONCIERTO = COMUNES + """
uniform float4 angA;
uniform float4 angB;

float angulo(int i) {
    if (i == 0) return angA.x;
    if (i == 1) return angA.y;
    if (i == 2) return angA.z;
    if (i == 3) return angA.w;
    if (i == 4) return angB.x;
    if (i == 5) return angB.y;
    return angB.z;
}

half4 main(float2 fc) {
    float2 uv = fc / res;
    float asp = res.x / res.y;
    float2 p = float2(uv.x * asp, uv.y);
    float3 cA = mix(c1, c2, vaiven);
    float3 cB = mix(c2, c1, vaiven);
    // humo del escenario que se mueve lento: los haces se ven porque atraviesan humo
    float humo = 0.25 + 0.75 * fbm(float2(p.x * 2.2 + t * 0.12, p.y * 2.8 - t * 0.09));
    float fuerza = 0.30 + 0.60 * golpe + 0.22 * max(realce, 0.0) + 0.18 * energia;
    float3 luz = float3(0.0);
    for (int i = 0; i < 7; i++) {
        float u = float(i) / 6.0;
        float2 o = float2((0.07 + 0.86 * u) * asp, -0.015);
        float a = angulo(i);
        float2 dir = float2(sin(a), cos(a));
        float2 d = p - o;
        float largo = dot(d, dir);
        float lado = abs(d.x * dir.y - d.y * dir.x);
        float ancho = 0.012 + max(largo, 0.0) * (0.075 + 0.05 * golpe);
        float frente = step(0.0, largo);
        float3 col = (i - (i / 2) * 2 == 0) ? cA : cB;
        float cono = ex(-(lado * lado) / (ancho * ancho)) * frente * ex(-largo * 0.75);
        float nucleo = ex(-(lado * lado) / (ancho * ancho * 0.06)) * frente * ex(-largo * 1.8);
        luz += col * cono * humo * fuerza * 0.55;
        luz += mix(col, float3(1.0), 0.65) * nucleo * fuerza * 0.35;
        float df = length(p - o);
        luz += mix(col, float3(1.0), 0.75) * (0.0016 / (df * df + 0.0009)) * (0.35 + 0.65 * golpe) * 0.18;
    }
    // humo iluminado abajo y el piso del escenario
    luz += mix(cA, cB, 0.5) * smoothstep(0.5, 1.0, p.y) * humo * (0.10 + 0.22 * graves + 0.10 * golpe);
    // estrobos: el bombo pinta todo de color, la tarola destella en blanco
    luz += cA * max(golpe - 0.62, 0.0) * 0.55;
    luz += float3(1.0) * max(chasquido - 0.55, 0.0) * 0.40;
    float sombra = 0.30 + 0.15 * (1.0 - golpe);
    return salida(luz, sombra);
}
"""

    /** SEDA: 7 cintas de satín que ondulan; en cada golpe una ola las abre desde el centro y cada compás cambian de color. */
    val SEDA = COMUNES + """
half4 main(float2 fc) {
    float2 uv = fc / res;
    float asp = res.x / res.y;
    float x = uv.x * asp;
    float y = uv.y;
    float3 cA = mix(c1, c2, vaiven);
    float3 cB = mix(c2, c1, vaiven);
    float dc = sqrt((uv.x - 0.5) * (uv.x - 0.5) * 4.0 + 0.004);
    float campana = 0.35 + 0.65 * ex(-(uv.x - 0.5) * (uv.x - 0.5) * 6.0);
    // la ola del golpe sale del centro hacia los lados
    float frente = dc - fase * 1.4;
    float ola = ex(-frente * frente * 20.0) * golpe;
    float3 luz = float3(0.0);
    for (int i = 0; i < 7; i++) {
        float fi = float(i);
        float lado = (fi - 3.0) / 3.0;
        float amp = (0.045 + 0.11 * graves + 0.05 * energia + 0.03 * max(realce, 0.0)) * campana;
        float fase1 = x * 2.6 + t * 1.05 + fi * 0.85;
        float yc = 0.5 + lado * (0.085 + 0.03 * golpe) + sin(fase1) * amp
                 + sin(x * 6.3 - t * 1.6 + fi * 1.7) * amp * 0.3 * (0.4 + medios)
                 + lado * ola * 0.07;
        float pend = cos(fase1) * amp * 2.6;
        float grosor = (0.007 + 0.016 * (0.5 + 0.5 * sin(x * 1.7 + fi * 2.1 + t * 0.4))) * (1.0 + 0.5 * golpe);
        float dy = (y - yc) / grosor;
        // satín: el brillo cambia con la inclinación de la tela y cruza la cinta en diagonal
        float satin = 0.5 + 0.5 * sin(pend * 9.0 + dy * 0.9 + fi * 1.3 + t * 0.6);
        float cuerpo = ex(-dy * dy);
        float filo = ex(-dy * dy * 9.0);
        float halo = ex(-dy * dy * 0.06);
        float3 col = mix(cA, cB, fi / 6.0);
        float vida = 0.55 + 0.45 * energia + 0.55 * golpe;
        luz += col * cuerpo * (0.25 + 0.75 * satin) * vida * 0.75;
        luz += mix(col, float3(1.0), 0.7) * filo * satin * satin * vida * 0.45 * (0.5 + agudos + chasquido * 0.6);
        luz += col * halo * 0.035 * (0.4 + golpe);
    }
    return salida(luz, 0.22);
}
"""

    /** POLVO DE ESTRELLAS: viaje entre estrellas por capas sobre una nebulosa; cada golpe te empuja y el centro se enciende. */
    val ESTRELLAS = COMUNES + """
half4 main(float2 fc) {
    float2 p = (fc - 0.5 * res) / res.y;
    float r = length(p);
    float2 rad = p / max(r, 0.0001);
    float3 cA = mix(c1, c2, vaiven);
    float3 cB = mix(c2, c1, vaiven);
    float vel = 0.12 + 0.55 * golpe + 0.30 * energia + 0.2 * max(realce, 0.0);
    float3 luz = float3(0.0);
    // nebulosa lejana que gira despacio
    float ang = t * 0.03;
    float2 pn = float2(p.x * cos(ang) - p.y * sin(ang), p.x * sin(ang) + p.y * cos(ang));
    float neb = fbm(pn * 2.2 + float2(3.0, 1.0));
    float neb2 = fbm(pn * 4.5 - float2(1.0, t * 0.02));
    luz += mix(cA, cB, neb2) * pw(neb, 2.2) * (0.22 + 0.25 * energia) * smoothstep(0.05, 0.6, r + 0.2);
    // 4 capas de estrellas que vienen hacia ti (cada una nace lejos y se acerca)
    for (int c = 0; c < 5; c++) {
        float fcap = float(c);
        float prof = fract(viaje * 0.32 + fcap * 0.2);
        float esc = mix(22.0, 1.2, prof);
        float2 q = p * esc + float2(fcap * 13.1, fcap * 7.7);
        float2 celda = floor(q);
        float2 f = q - celda - 0.5;
        float h = hash(celda + fcap * 3.7);
        float2 pos = (float2(hash(celda + 3.1), hash(celda + 7.7)) - 0.5) * 0.36;
        float2 d = f - pos;
        float largo = dot(d, rad);
        float lado = d.x * rad.y - d.y * rad.x;
        float estela = min(0.03 + vel * 0.3 * prof, 0.19);
        float punto = ex(-(lado * lado) / 0.0016 - (largo * largo) / (estela * estela)) * smoothstep(0.5, 0.36, max(abs(f.x), abs(f.y)));
        float titila = 0.65 + 0.35 * sin(treal * 7.0 + h * 50.0) * (0.3 + agudos * 1.4);
        float aparece = smoothstep(0.0, 0.2, prof) * smoothstep(1.0, 0.8, prof);
        float brillo = step(0.38, h) * prof * prof * titila * aparece * smoothstep(0.02, 0.12, r);
        float3 col = h > 0.85 ? float3(1.0) : mix(mix(cA, float3(1.0), 0.45), mix(cB, float3(1.0), 0.35), step(0.68, h));
        luz += col * punto * brillo * (1.5 + chasquido * 1.2);
    }
    // el centro se enciende con cada golpe (el salto)
    luz += mix(cA, float3(1.0), 0.3) * ex(-r * r * 9.0) * (0.06 + 0.35 * golpe);
    return salida(luz, 0.25);
}
"""

    /** AGUA: un lago de noche en perspectiva con la luna reflejada; cada golpe deja caer una gota (g0..g5) que abre anillos de luz. */
    val AGUA = COMUNES + """
uniform float4 g0; uniform float4 g1; uniform float4 g2; uniform float4 g3; uniform float4 g4; uniform float4 g5;

// anillo de una gota: g = (x, z, momento en que cayó, fuerza), en coordenadas del lago
float anillo(float2 w, float4 g) {
    float edad = treal - g.z;
    if (edad < 0.0 || edad > 3.5) return 0.0;
    float d = length((w - g.xy) * float2(1.0, 1.0));
    float fr = d - edad * 0.55;
    return ex(-fr * fr * 60.0) * ex(-edad * 1.1) * g.w * cos(fr * 55.0);
}
float olas(float2 w) {
    float h = 0.010 * sin(w.x * 3.0 + treal * 0.7 + sin(w.y * 1.3)) + 0.008 * sin(w.y * 5.0 - treal * 1.1 + w.x)
            + 0.006 * (fbm(w * 2.5 + float2(treal * 0.08, -treal * 0.15)) - 0.5) * (1.0 + energia);
    h += 0.05 * (anillo(w, g0) + anillo(w, g1) + anillo(w, g2) + anillo(w, g3) + anillo(w, g4) + anillo(w, g5));
    return h;
}
half4 main(float2 fc) {
    float2 uv = fc / res;
    float asp = res.x / res.y;
    float hz = 0.36;
    float lunaX = 0.5 + 0.12 * sin(t * 0.04);
    float3 claro = mix(c1, float3(1.0), 0.75);
    float3 luz = float3(0.0);
    if (uv.y < hz) {
        // cielo: luna con halo y estrellitas
        float2 pm = float2((uv.x - lunaX) * asp, uv.y - hz * 0.45);
        float dm = length(pm);
        luz += claro * (smoothstep(0.052, 0.046, dm) * 0.95 + ex(-dm * 7.0) * (0.22 + 0.1 * golpe));
        float2 qe = fc / (res.y * 0.012);
        float2 cel = floor(qe);
        float2 fe = qe - cel - 0.5;
        float est = step(0.965, hash(cel)) * ex(-dot(fe, fe) * 40.0) * (0.55 + 0.45 * sin(treal * 2.0 + hash(cel + 3.0) * 40.0));
        luz += float3(est) * 0.8 * (1.0 - uv.y / hz) * smoothstep(0.05, 0.08, dm);
        luz += mix(c2, c1, 0.5) * ex(-(hz - uv.y) * 14.0) * 0.12;
        return salida(luz, 0.35);
    }
    // el lago en perspectiva: arriba lejos, abajo cerca
    float prof = uv.y - hz;
    float z = 0.10 / (prof + 0.006);
    float2 w = float2((uv.x - 0.5) * asp * z, z);
    float e = 0.004 * z;
    float h0 = olas(w);
    float hx = (olas(w + float2(e, 0.0)) - h0) / e;
    float hy = (olas(w + float2(0.0, e)) - h0) / e;
    // reflejo de la luna: una columna de luz que tiembla con las olas
    float dx = (uv.x - lunaX) * asp + hx * 0.35;
    float ancho = 0.02 + prof * 0.12;
    float columna = ex(-dx * dx / (ancho * ancho)) * (0.35 + 0.65 * smoothstep(0.02, 0.0, abs(hy) * 0.06 - 0.01));
    float destello = pw(clamp(0.5 + hy * 3.0 + hx * 0.6, 0.0, 1.0), 6.0);
    luz += claro * columna * (0.35 + 0.9 * destello) * (0.6 + 0.4 * medios + 0.3 * golpe);
    // destellos sueltos por todo el lago (bailan con la voz)
    luz += mix(c2, float3(1.0), 0.5) * destello * 0.18 * medios * smoothstep(0.0, 0.3, prof);
    // los anillos brillan con su propio color
    float an = abs(anillo(w, g0)) + abs(anillo(w, g1)) + abs(anillo(w, g2)) + abs(anillo(w, g3)) + abs(anillo(w, g4)) + abs(anillo(w, g5));
    luz += mix(c1, c2, clamp(prof * 2.0, 0.0, 1.0)) * an * (0.7 + 0.5 * golpe);
    // brillo del agua cerca del horizonte
    luz += mix(c2, c1, 0.5) * ex(-prof * 18.0) * 0.10;
    float sombra = 0.45 + 0.3 * smoothstep(0.0, 0.6, prof);
    return salida(luz, sombra);
}
"""

    /** FUEGO: llamas con lenguas de verdad; crecen con el bajo, saltan en cada golpe y suben más en el coro. */
    val FUEGO = COMUNES + """
half4 main(float2 fc) {
    float2 uv = fc / res;
    float asp = res.x / res.y;
    float y = 1.0 - uv.y;
    float x = (uv.x - 0.5) * asp;
    // lenguas de fuego: crecen con el bajo, saltan en cada golpe y suben más en el coro
    float lengua = 0.6 + 0.8 * fbm(float2(x * 2.6, t * 0.5));
    float alto = (0.15 + 0.22 * graves + 0.18 * golpe + 0.07 * max(realce, 0.0)) * lengua;
    float2 q = float2(x * 5.5, y * 2.6 - t * 2.6);
    float n = fbm(q + fbm(q * 0.7 + float2(3.0, -t * 0.8)) * 1.2);
    float h = y / max(alto, 0.03);
    float base = 0.75 + 0.25 * ruido(float2(x * 9.0 - t * 1.5, 0.5));
    float llama = clamp((1.0 - h) * base + (n - 0.52) * (0.9 + 1.6 * h), 0.0, 1.0);
    float calor = pw(llama, 1.35);
    float3 brasa = mix(float3(0.5, 0.04, 0.02), c1 * 0.5, 0.2);
    float3 col = mix(brasa, float3(0.95, 0.28, 0.03), smoothstep(0.05, 0.35, calor));
    col = mix(col, float3(1.0, 0.6, 0.12), smoothstep(0.35, 0.7, calor));
    col = mix(col, float3(1.0, 0.85, 0.45), smoothstep(0.75, 1.0, calor));
    float3 luz = col * calor * (1.15 + 0.25 * golpe);
    luz += float3(1.0, 0.32, 0.06) * ex(-y * 4.0) * (0.05 + 0.16 * graves + 0.14 * golpe);
    float humo = fbm(float2(x * 1.6, y * 1.4 - t * 0.5)) * smoothstep(alto * 0.7, alto * 2.0, y) * (1.0 - smoothstep(0.45, 0.9, y));
    luz += mix(c2, float3(0.6), 0.5) * humo * 0.05;
    float sombra = 0.4 * clamp(1.0 - y / (alto * 1.8 + 0.05), 0.0, 1.0);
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
