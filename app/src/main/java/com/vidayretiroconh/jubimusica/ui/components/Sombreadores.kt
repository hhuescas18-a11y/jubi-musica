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
uniform float voz;
uniform float caracter;
uniform float baile;
uniform float semilla;
uniform float avance;
uniform float climax;
uniform float pulso;
uniform float coro;
uniform float fuerza;
uniform float silencio;
uniform float clima;
uniform float linea;

float hash(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}
float ruido(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    // curva quíntica: sin «escalones» en las orillas de cada cuadrito (antes se notaban cuadros en el agua y el humo)
    float2 u = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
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
        // cada capa va girada: así la cuadrícula del ruido nunca se alinea y no se ven cuadros
        p = float2(0.8 * p.x - 0.6 * p.y, 0.6 * p.x + 0.8 * p.y) * 2.03 + float2(1.7, 9.2);
        a *= 0.5;
    }
    return v;
}
"""

    /** CONCIERTO: Reflectores que atraviesan humo; cambian de figura en cada golpe (ángulos en angA/angB). La voz enciende el reflector del cantante. */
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
float3 tono(float h) { return 0.5 + 0.5 * cos(6.2832 * (h + float3(0.0, 0.33, 0.67))); }

half4 main(float2 fc) {
    float2 uv = fc / res;
    float asp = res.x / res.y;
    float2 p = float2(uv.x * asp, uv.y);

    float fiesta = smoothstep(0.42, 0.58, baile);
    float fuerte = smoothstep(0.55, 0.68, caracter) * (1.0 - fiesta);
    float suave = (1.0 - smoothstep(0.38, 0.48, caracter)) * (1.0 - fiesta);
    float medio = clamp(1.0 - fiesta - fuerte - suave, 0.0, 1.0);
    float3 cA = mix(c1, c2, vaiven);
    float3 cB = mix(c2, c1, vaiven);
    float humo = (0.12 + 0.88 * fbm(float2(p.x * 2.2 + t * 0.12, p.y * 2.8 - t * 0.09))) * (0.75 + 0.45 * graves);
    float fuerza2 = (0.22 + 0.55 * golpe + 0.35 * energia + 0.15 * climax) * (1.0 - 0.9 * silencio);
    float3 luz = float3(0.0);
    for (int i = 0; i < 7; i++) {
        float fi = float(i);
        float u = fi / 6.0;

        float peso = mix(1.0, (i == 3) ? 1.0 : ((i == 2 || i == 4) ? 0.45 : 0.0), suave);

        float rango = abs(fi - 3.0);
        peso *= smoothstep(rango - 0.6, rango + 0.4, 1.0 + energia * 2.6 + climax * 3.0);
        if (peso < 0.01) continue;
        float2 o = float2((0.07 + 0.86 * u) * asp, -0.015);
        float a = angulo(i);
        float2 dir = float2(sin(a), cos(a));
        float2 d = p - o;
        float largo = dot(d, dir);
        float lado = abs(d.x * dir.y - d.y * dir.x);
        float ancho = (0.012 + max(largo, 0.0) * (0.075 + 0.05 * golpe)) * (1.15 - 0.5 * fuerte + 0.5 * suave) * (0.85 + 0.35 * graves);
        float frente = step(0.0, largo);
        float3 col = (i - (i / 2) * 2 == 0) ? cA : cB;

        col = mix(col, tono(semilla + fi * 0.14 + floor(pulso) * 0.11), fiesta * 0.85);

        col = mix(col, (i - (i / 2) * 2 == 0) ? float3(1.0, 0.95, 0.9) : float3(1.0, 0.15, 0.1), fuerte * 0.8);

        col = mix(col, float3(1.0, 0.72, 0.45), suave * 0.6);
        float cono = ex(-(lado * lado) / (ancho * ancho)) * frente * ex(-max(largo, 0.0) * 0.75);
        float nucleo = ex(-(lado * lado) / (ancho * ancho * 0.06)) * frente * ex(-max(largo, 0.0) * 1.8);
        luz += col * cono * humo * fuerza2 * 0.72 * peso;
        luz += mix(col, float3(1.0), 0.65) * nucleo * fuerza2 * 0.35 * peso;
        float df = length(p - o);
        luz += mix(col, float3(1.0), 0.75) * (0.0016 / (df * df + 0.0009)) * (0.25 + 0.5 * golpe + 0.6 * agudos) * 0.18 * peso;
    }

    {
        float2 o = float2(0.5 * asp, -0.05);
        float2 d = p - o;
        float an = (0.03 + d.y * 0.10);
        float spot = ex(-(d.x * d.x) / (an * an)) * smoothstep(0.0, 0.1, d.y) * ex(-d.y * 0.6);
        float2 dp = float2((p.x - 0.5 * asp) / 0.22, (p.y - 0.86) / 0.05);
        float charco = ex(-dot(dp, dp));
        float3 colV = mix(float3(1.0, 0.93, 0.82), cA, 0.2);
        luz += colV * (spot * humo * 0.32 + charco * 0.25) * voz * (1.0 - 0.9 * silencio);
    }

    luz += mix(cA, cB, 0.5) * smoothstep(0.5, 1.0, p.y) * humo * (0.10 + 0.22 * graves + 0.10 * golpe) * (1.0 - suave * 0.5);

    if (fiesta > 0.01) {
        float cuanto = fiesta * (0.10 + 0.30 * energia + 0.6 * climax);
        for (int c = 0; c < 3; c++) {
            float fcap = float(c);
            float escala = 5.0 + 4.0 * fcap;
            float vel = 0.16 - 0.035 * fcap;
            float2 q = float2(uv.x * asp * escala, (uv.y - treal * vel) * escala) + float2(fcap * 13.7, fcap * 5.3);
            float2 cel = floor(q);
            float h = hash(cel + fcap * 7.0);
            if (h > 1.0 - cuanto * 0.75) {
                float2 centro = cel + 0.5 + (float2(hash(cel + 3.1), hash(cel + 9.7)) - 0.5) * 0.6;
                centro.x += 0.3 * sin(treal * 1.4 + h * 20.0);
                float2 d = q - centro;
                float ang = treal * (1.5 + 3.0 * h) + h * 10.0;
                float2 r = float2(d.x * cos(ang) - d.y * sin(ang), d.x * sin(ang) + d.y * cos(ang));
                float voltea = abs(sin(treal * (4.0 + 5.0 * h) + h * 30.0));
                float ancho = 0.16 * (0.25 + 0.75 * voltea);
                float pieza = smoothstep(ancho, ancho - 0.04, abs(r.x)) * smoothstep(0.075, 0.045, abs(r.y));
                float brillo = 0.55 + 0.45 * voltea + 0.6 * pw(voltea, 12.0);
                luz += tono(h * 3.7 + semilla) * pieza * brillo * (1.0 - 0.25 * fcap) * (0.8 + 0.4 * golpe);
            }
        }

        float canion = climax * fiesta * smoothstep(0.5, 0.9, golpe);
        for (int k = 0; k < 2; k++) {
            float xk = (k == 0) ? 0.18 : 0.82;
            float dx = (uv.x - xk) * asp;
            float alto = 1.0 - uv.y;
            float pluma = ex(-dx * dx / (0.004 + alto * alto * 0.06)) * smoothstep(0.65, 0.0, alto) * fbm(float2(dx * 6.0, alto * 4.0 - treal * 3.0));
            luz += float3(0.9, 0.92, 1.0) * pluma * canion * 1.2;
        }
    }

    if (fuerte > 0.01) {
        luz += float3(1.0) * max(golpe - 0.6, 0.0) * 0.8 * fuerte;
        float llamas = climax * fuerte * (0.3 + 0.7 * golpe);
        if (llamas > 0.02) {
            for (int k = 0; k < 4; k++) {
                float xk = 0.14 + 0.24 * float(k);
                float dx = (uv.x - xk) * asp;
                float y = 1.0 - uv.y;
                float alto = 0.18 + 0.32 * llamas;
                float n = fbm(float2(dx * 9.0, y * 5.0 - treal * 4.0 + float(k)));
                float forma = clamp(1.0 - y / alto - abs(dx) * 6.0 + (n - 0.5) * 1.2, 0.0, 1.0);
                float calor = forma * forma;
                float3 colF = mix(float3(0.9, 0.2, 0.03), float3(1.0, 0.85, 0.4), smoothstep(0.4, 1.0, calor));
                luz += colF * calor * 1.4 * llamas;
            }
        }
    }

    if (suave > 0.01) {
        float2 dc = float2((uv.x - 0.5) * asp, (uv.y - 0.86) * 3.0);
        luz += float3(1.0, 0.8, 0.6) * ex(-dot(dc, dc) * 18.0) * 0.35 * suave * (0.6 + 0.4 * energia);
        float bola = climax * suave;
        if (bola > 0.01) {

            float2 cb = float2(0.5 * asp, 0.075);
            float2 db = p - cb;
            float rb = length(db);
            float facetas = step(0.5, fract(atan(db.x, db.y) * 4.0 + treal * 0.4)) * 0.25 + 0.75;
            luz += mix(float3(0.85, 0.85, 0.9), c1, 0.2) * smoothstep(0.042, 0.038, rb) * facetas * (0.5 + 0.5 * bola);
            luz += float3(1.0) * ex(-rb * rb * 900.0) * 0.6 * bola;

            float ang = atan(db.x, db.y) + treal * 0.22;
            float2 q = float2(ang * 9.0, rb * 13.0);
            float2 cel = floor(q);
            float2 f = q - cel - 0.5;
            float h = hash(cel);
            float tam = 0.10 + 0.08 * h;
            float punto = step(0.62, h) * ex(-dot(f, f) / (tam * tam)) * (0.55 + 0.45 * sin(treal * 4.0 + h * 40.0)) * smoothstep(0.05, 0.12, rb);
            luz += mix(float3(1.0, 0.88, 0.75), c1, 0.25) * punto * bola * 1.1;
        }
    }

    if (medio > 0.01) {
        float laser = climax * medio;
        if (laser > 0.01) {
            float2 o = float2(0.5 * asp, -0.02);
            float2 d = p - o;
            float ang = atan(d.x, d.y);
            for (int k = 0; k < 9; k++) {
                float ak = (float(k) - 4.0) * 0.16 + 0.22 * sin(t * 0.9 + float(k) * 0.7);
                float da = (ang - ak) * length(d);
                luz += mix(c1, c2, float(k) / 8.0) * ex(-da * da * 40000.0) * (0.6 + 0.8 * golpe) * laser;
            }
        }
    }
    luz += float3(1.0) * max(chasquido - 0.55, 0.0) * 0.30 * (0.4 + fuerte);
    luz *= 1.0 - 0.9 * silencio;
    float sombra = 0.42 + 0.15 * (1.0 - golpe) + 0.15 * suave;
    return salida(luz, sombra);
}
"""

    /** SEDA: Cintas de satín: el golpe las sacude, el bajo les da peso, la voz las levanta, los platillos les sacan destellos. */
    val SEDA = COMUNES + """
float cu(float x) { return x * x; }
float tri(float u) { return asin(sin(u)) * 0.6366; }
half4 main(float2 fc) {
    float2 uv = fc / res;
    float asp = res.x / res.y;
    float x = uv.x * asp;
    float y = uv.y;
    float duro = smoothstep(0.35, 0.8, caracter);
    float fiesta = smoothstep(0.42, 0.58, baile);
    float vivo = 1.0 - 0.8 * silencio;
    float vel = (0.35 + 1.1 * duro + 0.5 * energia) * (1.0 + 0.3 * fiesta);
    float tt = t * vel;
    float abre = 0.035 + 0.11 * energia + 0.12 * climax;
    float centro = 0.56 - voz * 0.09 - climax * 0.08 + silencio * 0.22;
    float meneo = fiesta * sin(3.14159 * pulso) * 0.07;
    float3 luz = float3(0.0);
    for (int i = 0; i < 7; i++) {
        float fi = float(i);
        float lado = (fi - 3.0) / 3.0;
        float rango = abs(fi - 3.0);

        float activa = smoothstep(rango - 0.6, rango + 0.4, 0.8 + energia * 2.6 + climax * 3.0);
        if (activa < 0.01) continue;
        float sem = fi * 1.7 + semilla * 13.0;

        float u1 = x * (2.2 + 0.8 * duro) + tt * 1.05 + sem;
        float onda = mix(sin(u1), tri(u1), duro * 0.75);
        float amp = (0.03 + 0.10 * graves + 0.03 * energia) * (1.0 + 0.4 * climax) * (1.0 + 0.7 * duro) * (1.0 - 0.7 * silencio);
        float u2 = x * 5.7 - tt * 1.4 + sem * 0.7;
        float onda2 = mix(sin(u2), tri(u2), duro * 0.6) * 0.28;

        float frente = uv.x - (fase * (1.1 + 1.6 * duro)) + 0.05 * lado;
        float paquete = ex(-cu(frente) * (10.0 + 30.0 * duro));
        float sacudida = golpe * paquete * sin(uv.x * (14.0 + 26.0 * duro) - fi) * (0.03 + 0.09 * duro);

        float aleteo = sin(x * 45.0 - treal * 35.0 + fi * 3.0) * 0.0035 * agudos;
        float yc = centro + lado * abre + onda * amp + onda2 * amp + sacudida + aleteo + meneo * (0.6 + 0.4 * sin(x * 1.3 + fi));
        float pend = cos(u1) * amp * 2.6 + golpe * paquete * cos(uv.x * 20.0) * 0.4;

        float grosor = (0.008 + 0.014 * (0.5 + 0.5 * sin(x * 1.6 + sem + t * 0.3))) * (1.0 + 0.8 * voz) * (1.0 - 0.25 * duro);
        float dy = (y - yc) / grosor;
        float satin = 0.5 + 0.5 * sin(pend * 9.0 + dy * 0.9 + fi * 1.3 + t * 0.6);
        float cuerpo = ex(-dy * dy);
        float filo = ex(-dy * dy * 9.0);
        float halo = ex(-dy * dy * 0.05);
        float3 col = mix(mix(c1, c2, vaiven), mix(c2, c1, vaiven), fi / 6.0);
        col = mix(col, col * col * 1.6, duro * 0.35);
        float vida = (0.65 + 0.45 * energia + 0.5 * golpe * paquete + 0.35 * climax) * activa * vivo;

        float pos = x * 26.0 + fi * 7.0 - treal * (6.0 + 8.0 * duro);
        float celda = floor(pos);
        float destello = step(0.86, hash(float2(celda, fi))) * ex(-cu(fract(pos) - 0.5) * 30.0) * agudos * 1.8;
        luz += col * cuerpo * (0.25 + 0.75 * satin) * vida * 0.8;
        luz += mix(col, float3(1.0), 0.75) * filo * satin * satin * vida * (0.35 + 0.5 * agudos + destello + 0.4 * climax);
        luz += col * halo * 0.03 * (0.4 + golpe + voz * 0.5) * activa * vivo;
    }

    float fondoLuz = ex(-cu((y - centro) / (0.12 + abre * 2.5))) * (0.05 + 0.08 * energia + 0.06 * voz) * vivo;
    luz += mix(c1, c2, uv.x) * fondoLuz;
    return salida(luz * (1.0 + 0.5 * duro), 0.22);
}
"""

    /** ESTRELLAS: Viaje entre estrellas: el golpe da un salto de velocidad; en el clímax, hiperespacio. */
    val ESTRELLAS = COMUNES + """
float cu(float x) { return x * x; }
half4 main(float2 fc) {
    float2 p0 = (fc - 0.5 * res) / res.y;
    float duro = smoothstep(0.35, 0.8, caracter);
    float fiesta = smoothstep(0.42, 0.58, baile);
    float vivo = 1.0 - 0.85 * silencio;

    float giro = fiesta * 0.18 * sin(3.14159 * pulso) + 0.03 * sin(t * 0.2);
    float2 p = float2(p0.x * cos(giro) - p0.y * sin(giro), p0.x * sin(giro) + p0.y * cos(giro));
    float r = length(p);
    float2 rad = p / max(r, 0.0001);
    float3 cA = mix(c1, c2, vaiven);
    float3 cB = mix(c2, c1, vaiven);
    float vel = (0.10 + 0.45 * energia * (0.6 + 0.8 * duro) + 0.6 * golpe * (0.4 + duro) + 1.4 * climax * (0.4 + 0.6 * duro)) * vivo;
    float3 luz = float3(0.0);

    float ang = t * 0.03;
    float2 pn = float2(p.x * cos(ang) - p.y * sin(ang), p.x * sin(ang) + p.y * cos(ang));
    float neb = fbm(pn * 2.2 + float2(3.0, 1.0));
    float neb2 = fbm(pn * 4.5 - float2(1.0, t * 0.02));
    float3 colNeb = mix(cA, cB, neb2);
    luz += colNeb * pw(neb, 2.2) * (0.06 + 0.12 * graves + 0.18 * voz + 0.1 * climax) * smoothstep(0.05, 0.6, r + 0.2) * vivo;
    for (int c = 0; c < 5; c++) {
        float fcap = float(c);

        float capa = smoothstep(fcap - 0.5, fcap + 0.5, 1.5 + energia * 3.5 + climax * 2.0);
        if (capa < 0.01) continue;
        float prof = fract(viaje * 0.32 * (0.4 + 0.6 * duro + 0.3 * energia) + fcap * 0.2);
        float esc = mix(22.0, 1.2, prof);
        float2 q = p * esc + float2(fcap * 13.1, fcap * 7.7);
        float2 celda = floor(q);
        float2 f = q - celda - 0.5;
        float h = hash(celda + fcap * 3.7);
        float2 pos = (float2(hash(celda + 3.1), hash(celda + 7.7)) - 0.5) * 0.36;
        float2 d = f - pos;
        float largo = dot(d, rad);
        float lado = d.x * rad.y - d.y * rad.x;
        float estela = min(0.03 + vel * 0.3 * prof, 0.2 + 0.3 * climax);
        float grueso = 0.0012 + 0.0012 * graves;
        float marco = smoothstep(0.5, 0.36, max(abs(f.x), abs(f.y)));
        float punto = (ex(-(lado * lado) / grueso - (largo * largo) / (estela * estela)) + 1.5 * ex(-(lado * lado) / (grueso * 0.2) - (largo * largo) / (estela * estela * 0.25))) * marco;

        float destello = step(0.82, fract(h * 37.0 + floor(treal * 8.0) * 0.618)) * agudos * 2.0;
        float titila = 0.7 + 0.3 * sin(treal * (2.0 + 6.0 * duro) + h * 50.0);
        float aparece = smoothstep(0.0, 0.2, prof) * smoothstep(1.0, 0.8, prof);
        float brillo = step(0.38, h) * prof * prof * (titila + destello) * aparece * smoothstep(0.02, 0.12, r) * capa;
        float3 col = h > 0.85 ? float3(1.0) : mix(mix(cA, float3(1.0), 0.45), mix(cB, float3(1.0), 0.35), step(0.68, h));
        col = mix(col, (h > 0.75) ? float3(1.0, 0.35, 0.25) : float3(0.92, 0.95, 1.0), duro * 0.5);
        luz += col * punto * brillo * (1.6 + 0.7 * voz + 0.6 * golpe) * vivo;
    }

    if (climax > 0.01) {
        float a = atan(p.y, p.x);
        float rayas = pw(0.5 + 0.5 * cos(a * 70.0 + hash(float2(floor(a * 11.1), 1.0)) * 6.0), 18.0);
        float corre = 0.5 + 0.5 * sin(log(r + 0.02) * 12.0 + treal * (8.0 + 10.0 * duro));
        luz += mix(cA, float3(1.0), 0.5) * rayas * corre * smoothstep(0.05, 0.5, r) * climax * (0.25 + 0.35 * energia) * vivo;
    }

    luz += mix(cA, float3(1.0), 0.4) * ex(-r * r * (220.0 - 120.0 * duro)) * (0.03 + 0.5 * golpe * (0.4 + 0.6 * duro) + 0.1 * voz) * vivo;
    return salida(luz, 0.25);
}
"""

    /** AGUA: Lago de noche con luna: cada golpe cae como gota (g0..g5), la voz enciende el reflejo; tormenta solo en canciones fuertes. */
    val AGUA = COMUNES + """
uniform float4 g0; uniform float4 g1; uniform float4 g2; uniform float4 g3; uniform float4 g4; uniform float4 g5;

float anillo(float2 w, float4 g) {
    float edad = treal - g.z;
    if (edad < 0.0 || edad > 3.5) return 0.0;
    float d = length(w - g.xy);
    float vel = 0.45 + 0.45 * fuerza;
    float fr = d - edad * vel;
    float ancho = 60.0 - 30.0 * fuerza;
    return ex(-fr * fr * ancho) * ex(-edad * (1.3 - 0.4 * fuerza)) * g.w * cos(fr * (45.0 + 25.0 * fuerza));
}
float tormentaF() { return clima * smoothstep(0.55, 0.7, caracter) * (1.0 - smoothstep(0.42, 0.58, baile)); }
float lluviaEn(float2 w) {
    float clima = tormentaF();

    if (clima < 0.02) return 0.0;
    float2 q = w * 3.0;
    float2 c = floor(q);
    float2 f = q - c - 0.5;
    float h = hash(c);
    float ciclo = fract(treal * (0.8 + 0.9 * fuerza) + h * 7.0);
    float vivo = step(h, clima * (0.3 + 0.6 * fuerza));
    float r = length(f - (float2(hash(c + 1.3), hash(c + 2.7)) - 0.5) * 0.6);
    float fr = r - ciclo * 0.45;
    return vivo * ex(-fr * fr * 400.0) * (1.0 - ciclo) * 0.6;
}
float olas(float2 w) {
    float a = (0.004 + 0.030 * fuerza * (0.35 + graves) + 0.010 * energia) * (1.0 - silencio);
    float vel = 0.5 + 1.2 * fuerza;
    float h = a * (sin(w.x * 3.0 + treal * 0.7 * vel + sin(w.y * 1.3)) + 0.8 * sin(w.y * 5.0 - treal * 1.1 * vel + w.x));
    h += a * 0.9 * (fbm(w * (2.5 + 3.0 * fuerza) + float2(treal * 0.08, -treal * 0.15 * vel)) - 0.5) * (1.0 + 2.0 * fuerza);
    float lado = sin(3.14159 * pulso);
    h += baile * (0.010 + 0.012 * graves) * (sin(w.x * 2.4 + lado * 1.6) * cos(6.2832 * fase) + 0.6 * sin(w.y * 3.1 - lado * 2.0)) * (1.0 - silencio);
    h += 0.05 * (anillo(w, g0) + anillo(w, g1) + anillo(w, g2) + anillo(w, g3) + anillo(w, g4) + anillo(w, g5));
    h += 0.012 * lluviaEn(w);
    return h;
}

float salpica(float2 uv, float asp, float hz, float4 g) {
    float edad = treal - g.z;
    if (edad < 0.0 || edad > 0.45 || fuerza < 0.35) return 0.0;
    float prof = 0.10 / g.y - 0.006;
    float sx = 0.5 + g.x / (asp * g.y);
    float sy = hz + prof;
    float dx = (uv.x - sx) * asp;
    float dy = sy - uv.y;
    float alto = (0.03 + 0.09 * fuerza * g.w) * (1.0 - edad / 0.45) * smoothstep(0.0, 0.08, edad) * (0.4 + prof * 3.0);
    float chorros = pw(abs(sin(dx * 90.0 + g.x * 13.0)), 8.0);

    float forma = step(0.0, dy) * ex(-max(dy, 0.0) / max(alto, 0.001) * 2.5) * ex(-dx * dx / (0.0016 + prof * 0.004));
    return forma * (0.35 + 0.65 * chorros) * (fuerza - 0.3);
}
half4 main(float2 fc) {
    float2 uv = fc / res;
    float asp = res.x / res.y;
    float hz = 0.36;
    float torm = tormentaF();
    float lunaX = 0.28 + 0.44 * fract(semilla * 7.13) + 0.04 * sin(t * 0.04);
    float lunaY = hz * (0.30 + 0.38 * avance);

    float3 claro = mix(mix(c1, float3(1.0), 0.75), float3(1.0, 0.82, 0.6), smoothstep(0.25, 0.45, fuerza) * (1.0 - smoothstep(0.55, 0.8, fuerza)));
    claro = mix(claro, float3(1.0, 0.22, 0.12), smoothstep(0.6, 0.92, fuerza));

    float rayo = step(0.62, fuerza) * smoothstep(0.58, 0.64, caracter) * max(step(0.35, torm), climax) * smoothstep(0.75 - 0.2 * climax, 0.95, golpe);
    float3 luz = float3(0.0);

    float lluvia = 0.0;
    if (torm > 0.02) {
        float2 q = float2(fc.x / res.y * 70.0 + fc.y / res.y * 18.0 * fuerza, fc.y / res.y * 9.0 - treal * (14.0 + 16.0 * fuerza));
        float2 c = floor(q);
        float h = hash(c);
        float f = q.y - c.y;
        lluvia = step(1.0 - torm * 0.35 * (0.35 + 0.65 * fuerza), h) * ex(-pw(abs(q.x - c.x - 0.5) * 5.0, 2.0)) * smoothstep(0.0, 0.2, f) * smoothstep(1.0, 0.5, f) * 0.35;
    }
    if (uv.y < hz) {
        float2 pm = float2((uv.x - lunaX) * asp, uv.y - lunaY);
        float dm = length(pm);

        float nubes = fbm(float2(uv.x * asp * 3.0 + treal * 0.05 * (1.0 + fuerza), uv.y * 4.0)) * torm;
        float rl = 0.05 * (1.0 + 0.35 * climax);
        luz += claro * (smoothstep(rl * 1.04, rl * 0.92, dm) * 0.95 + ex(-dm * (7.0 - 2.5 * climax)) * (0.18 + 0.12 * golpe + 0.2 * voz + 0.25 * climax)) * (1.0 - nubes * 0.85);
        float2 qe = fc / (res.y * 0.012);
        float2 cel = floor(qe) + floor(semilla * 97.0);
        float2 fe = qe - floor(qe) - 0.5;
        float est = step(0.965, hash(cel)) * ex(-dot(fe, fe) * 40.0) * (0.55 + 0.45 * sin(treal * 2.0 + hash(cel + 3.0) * 40.0) * (0.4 + agudos * 1.5));
        luz += float3(est) * 0.8 * (1.0 - uv.y / hz) * smoothstep(0.05, 0.08, dm) * (1.0 - torm);
        luz += mix(c2, c1, 0.5) * ex(-(hz - uv.y) * 14.0) * 0.12;
        luz += float3(0.7, 0.75, 0.9) * nubes * 0.08 * (1.0 + rayo * 6.0);
        luz += float3(0.75, 0.8, 1.0) * rayo * 0.35;
        luz += float3(0.75, 0.8, 0.9) * lluvia;
        return salida(luz, 0.35 + 0.25 * clima * fuerza);
    }
    float prof = uv.y - hz;
    float z = 0.10 / (prof + 0.006);
    float2 w = float2((uv.x - 0.5) * asp * z, z);
    float e = 0.004 * z;
    float h0 = olas(w);
    float hx = (olas(w + float2(e, 0.0)) - h0) / e;
    float hy = (olas(w + float2(0.0, e)) - h0) / e;

    float tiembla = 0.35 + voz * (0.5 + medios);
    float dx = (uv.x - lunaX - baile * 0.05 * sin(3.14159 * pulso)) * asp + clamp(hx, -0.25, 0.25) * tiembla;
    float ancho = (0.012 + prof * 0.10) * (0.7 + 0.6 * fuerza) * (1.0 + 0.6 * climax);
    float columna = ex(-dx * dx / (ancho * ancho));
    float destello = pw(clamp(0.5 + hy * 3.0 + hx * 0.6, 0.0, 1.0), 6.0);
    luz += claro * columna * (0.45 + 0.9 * destello * (1.0 - 0.45 * fuerza)) * (0.55 + 0.45 * voz) * (0.7 + 0.3 * golpe) * (1.25 - 0.5 * fuerza) * (1.0 + 0.6 * climax);
    luz += mix(c2, float3(1.0), 0.5) * destello * 0.12 * (0.3 + voz * medios) * smoothstep(0.0, 0.3, prof) * (1.0 - 0.6 * fuerza);

    float edadL = treal - linea;
    if (edadL >= 0.0 && edadL < 1.8) {
        float px = -0.15 + edadL * 0.75;
        float bx = (uv.x - px) * asp;
        luz += float3(1.0, 0.8, 0.45) * ex(-bx * bx * 40.0) * (0.25 + destello) * smoothstep(1.8, 1.0, edadL) * smoothstep(0.0, 0.15, prof) * 0.55;
    }
    float2 qd = float2(uv.x * asp * 90.0, prof * 260.0 / (0.3 + prof * 3.0));
    float2 cd = floor(qd);
    float hd = hash(cd + floor(treal * 9.0) * 0.37);
    float2 fd = qd - cd - 0.5;
    float chispaAgua = step(0.94 - 0.04 * climax, hd) * ex(-dot(fd, fd) * 45.0) * agudos * smoothstep(0.0, 0.15, prof) * (0.35 + 1.4 * columna);
    luz += mix(claro, float3(1.0), 0.5) * chispaAgua * 1.6;
    float an = abs(anillo(w, g0)) + abs(anillo(w, g1)) + abs(anillo(w, g2)) + abs(anillo(w, g3)) + abs(anillo(w, g4)) + abs(anillo(w, g5));
    luz += mix(mix(c1, c2, clamp(prof * 2.0, 0.0, 1.0)), float3(1.0), fuerza * 0.4) * min(an, 0.8) * (0.75 + 0.4 * golpe - 0.25 * fuerza) * (1.0 - 0.55 * smoothstep(0.25, 0.6, prof) * fuerza);
    luz += float3(0.8, 0.85, 1.0) * lluviaEn(w) * 0.5;
    float sp = salpica(uv, asp, hz, g0) + salpica(uv, asp, hz, g1) + salpica(uv, asp, hz, g2) + salpica(uv, asp, hz, g3) + salpica(uv, asp, hz, g4) + salpica(uv, asp, hz, g5);
    luz += mix(claro, float3(1.0), 0.6) * sp * 1.4;
    luz += mix(c2, c1, 0.5) * ex(-prof * 18.0) * 0.10;
    luz += float3(0.75, 0.8, 1.0) * rayo * 0.25 * columna;
    luz += float3(0.75, 0.8, 0.9) * lluvia * 0.6;
    luz += float3(0.55, 0.62, 0.75) * pw(clamp(hy * 2.0, 0.0, 1.0), 3.0) * fuerza * 0.25;
    luz *= 1.0 - 0.4 * fuerza * smoothstep(0.15, 0.6, prof);
    float sombra = 0.45 + 0.3 * smoothstep(0.0, 0.6, prof) + 0.15 * clima * fuerza;
    return salida(luz, sombra);
}
"""

    /** FUEGO: Fogata: llamaradas con el golpe, cuerpo con el bajo, sube con la voz, chispas con los platillos. */
    val FUEGO = COMUNES + """
float3 tono(float h) { return 0.5 + 0.5 * cos(6.2832 * (h + float3(0.0, 0.33, 0.67))); }
float cu(float x) { return x * x; }
float llamas(float x, float y, float alto, float vel, float detalle) {
    float lengua = 0.65 + 0.7 * fbm(float2(x * 2.4, t * 0.35 * vel));
    float h = y / max(alto * lengua, 0.02);
    float2 q = float2(x * detalle, y * 2.6 - t * vel);
    float n = fbm(q + fbm(q * 0.7 + float2(3.0, -t * 0.5 * vel)) * 1.2);
    float base = 0.78 + 0.22 * ruido(float2(x * 9.0 - t * vel * 0.6, 0.5));
    return clamp((1.0 - h) * base + (n - 0.52) * (0.9 + 1.6 * h), 0.0, 1.0);
}
float3 colorFuego(float calor, float duro, float azul) {
    float3 brasa = mix(float3(0.45, 0.05, 0.02), float3(0.55, 0.02, 0.02), duro);
    float3 col = mix(brasa, float3(0.95, 0.30, 0.04), smoothstep(0.05, 0.35, calor));
    col = mix(col, mix(float3(1.0, 0.62, 0.16), float3(1.0, 0.7, 0.25), duro), smoothstep(0.35, 0.7, calor));
    col = mix(col, mix(float3(1.0, 0.86, 0.5), float3(1.0, 0.97, 0.88), duro), smoothstep(0.72, 1.0, calor));
    float3 frio = mix(float3(0.02, 0.15, 0.85), float3(0.55, 0.9, 1.0), smoothstep(0.4, 1.0, calor));
    return mix(col, frio, azul * smoothstep(0.45, 0.9, calor));
}
half4 main(float2 fc) {
    float2 uv = fc / res;
    float asp = res.x / res.y;
    float y = 1.0 - uv.y;
    float x = (uv.x - 0.5) * asp;
    float duro = smoothstep(0.35, 0.8, caracter);
    float fiesta = smoothstep(0.42, 0.58, baile);
    float suave = (1.0 - smoothstep(0.38, 0.5, caracter)) * (1.0 - fiesta);
    float medio = clamp(1.0 - fiesta - suave - smoothstep(0.55, 0.68, caracter), 0.0, 1.0);
    float vivo = 1.0 - 0.85 * silencio;

    float meneo = fiesta * 0.10 * sin(3.14159 * pulso) * y;

    float k = floor(pulso);
    float cx = (hash(float2(k, 1.0)) - 0.5) * asp * 0.6;
    float llamarada = golpe * (0.06 + 0.38 * duro) * ex(-cu(x - cx) * (14.0 - 8.0 * duro));
    float alto = ((0.06 + 0.10 * graves + energia * (0.16 + 0.24 * duro) + voz * (0.07 + 0.12 * suave + 0.05 * medio)
                 + golpe * 0.06 * (1.0 - suave)) * vivo
                 + climax * (0.30 * duro + 0.12 * suave + 0.12 * fiesta + 0.12 * medio)) * (0.8 + 0.35 * duro) + llamarada;
    float vel = (0.7 + 2.6 * duro + 0.9 * energia) * (1.0 - 0.35 * suave);
    float detalle = 4.8 + 4.5 * duro;
    float ll = llamas(x - meneo, y, alto, vel, detalle);
    float calor = pw(ll, 1.35 - 0.2 * duro - 0.3 * suave);
    float azul = medio * climax * 0.8;
    float3 luz = colorFuego(calor, duro, azul) * calor * (0.9 + 0.2 * suave + 0.35 * energia + 0.35 * golpe * (1.0 - suave));

    luz += mix(float3(1.0, 0.35, 0.08), float3(1.0, 0.5, 0.15), suave) * ex(-y * 3.5) * (0.05 + 0.18 * graves + 0.25 * golpe * duro) * vivo;

    for (int c = 0; c < 2; c++) {
        float fcap = float(c);
        float esc = 15.0 + 10.0 * fcap;
        float subir = (0.05 + 0.04 * fcap) * (0.6 + 2.2 * duro + 0.8 * energia);
        float2 q = float2(x * esc + sin(y * 5.0 + t * 0.6 + fcap) * 0.7, (y - treal * subir) * esc);
        float2 cel = floor(q);
        float h = hash(cel + fcap * 5.0);
        float2 f = q - cel - 0.5 - (float2(hash(cel + 3.1), hash(cel + 7.7)) - 0.5) * 0.7;
        float parpadeo = 0.5 + 0.5 * sin(treal * (4.0 + 10.0 * h) + h * 40.0);
        float cuantas = 0.03 + 0.06 * energia + 0.40 * agudos + 0.12 * climax;
        float tam = 50.0 + 90.0 * hash(cel + 1.3);
        float alcance = smoothstep(alto * 2.0 + 0.15, alto * 0.4, y);
        float chispa = step(1.0 - cuantas, h) * ex(-dot(f, f) * tam) * (0.45 + 0.55 * parpadeo) * alcance;
        float3 colC = mix(float3(1.0, 0.72, 0.32), float3(1.0, 0.55, 0.2), suave);
        colC = mix(colC, tono(h + semilla), fiesta * 0.6);
        luz += colC * chispa * (1.0 + 0.8 * agudos) * vivo;
    }

    float humo = fbm(float2(x * 1.6, y * 1.4 - t * 0.4)) * smoothstep(alto * 0.8, alto * 2.0 + 0.2, y) * (1.0 - smoothstep(0.7, 1.0, y));
    luz += float3(0.5, 0.42, 0.38) * humo * 0.05;
    return salida(luz, 0.3);
}
"""

    /** AURORA: Auroras boreales sobre montañas nevadas: ola de luz con el golpe, suben con la voz; corona en el clímax. */
    val AURORA = COMUNES + """
float cu(float x) { return x * x; }
half4 main(float2 fc) {
    float2 uv = fc / res;
    float asp = res.x / res.y;
    float x = uv.x * asp;
    float y = uv.y;
    float duro = smoothstep(0.35, 0.8, caracter);
    float fiesta = smoothstep(0.42, 0.58, baile);
    float vivo = 1.0 - 0.85 * silencio;
    float vel = 0.25 + 0.9 * duro + 0.5 * energia;
    float meneo = fiesta * 0.08 * sin(3.14159 * pulso);
    float3 luz = float3(0.0);

    float2 qe = fc / (res.y * 0.011);
    float2 ce = floor(qe);
    float he = hash(ce + floor(semilla * 50.0));
    luz += float3(0.85, 0.9, 1.0) * step(0.975, he) * ex(-dot(qe - ce - 0.5, qe - ce - 0.5) * 30.0) * (0.5 + 0.5 * sin(treal * 2.0 + he * 40.0)) * (1.0 - y) * 0.7;
    luz += mix(c2, float3(0.05, 0.12, 0.2), 0.6) * smoothstep(0.9, 0.3, y) * 0.06;
    for (int k = 0; k < 3; k++) {
        float fk = float(k);
        float activa = smoothstep(fk - 0.5, fk + 0.5, 0.9 + energia * 2.2 + climax * 2.0);
        if (activa < 0.01) continue;
        float sem = fk * 3.7 + semilla * 11.0;
        float xx = x + meneo * (1.0 + fk * 0.5);
        float base = 0.48 + 0.08 * fk - voz * 0.06 + (fbm(float2(xx * 0.9 + sem, t * 0.10 * vel)) - 0.5) * 0.34
                   + sin(xx * 1.3 + t * 0.25 * vel + sem) * 0.07 + sin(xx * 4.0 - t * 0.6 * vel + sem) * 0.015 * (1.0 + 2.0 * duro);
        float alto = (0.10 + 0.16 * graves + 0.12 * voz + 0.1 * climax) * (1.0 - 0.25 * fk);
        float sobre = base - y;
        float perfil = (sobre > 0.0) ? ex(-sobre / max(alto, 0.02)) * (1.0 + 0.8 * ex(-sobre * 60.0)) : ex(-cu(sobre) * 1400.0) * 1.8;

        float pliegue = fbm(float2(xx * 3.0 + sem, t * 0.25 * vel)) * 4.0;
        float rayos = 0.15 + 1.4 * pw(fbm(float2(xx * (16.0 + 8.0 * duro) + pliegue, t * 0.35 * vel + fk)), 2.2);
        rayos *= 0.75 + 0.25 * sin(treal * (6.0 + 14.0 * agudos) + xx * 30.0) * agudos + 0.25;

        float frente = uv.x - fract(fase * (0.9 + 1.2 * duro) + fk * 0.3);
        float ola = ex(-cu(frente) * 60.0) * golpe;
        float altura = clamp(sobre / max(alto * 2.5, 0.02), 0.0, 1.0);
        float3 verde = mix(float3(0.15, 1.0, 0.55), c1, 0.25);
        float3 arriba = mix(float3(0.75, 0.25, 1.0), c2, 0.3);
        float3 col = mix(verde, arriba, altura);
        col = mix(col, mix(float3(1.0, 0.18, 0.25), float3(1.0, 0.5, 0.2), altura), duro * 0.55);
        luz += col * perfil * rayos * (0.45 + 0.4 * energia + 0.35 * voz + 1.2 * ola) * activa * vivo * (1.0 - 0.2 * fk);
    }

    if (climax > 0.01) {
        float2 cz = float2((uv.x - 0.5) * asp, y + 0.15);
        float a = atan(cz.x, cz.y);
        float rr = length(cz);
        float coro2 = pw(0.5 + 0.5 * sin(a * 40.0 + fbm(float2(a * 3.0, t * 0.3)) * 6.0 + t * 0.5), 3.0);
        luz += mix(float3(0.3, 1.0, 0.7), c2, 0.4) * coro2 * ex(-rr * 2.2) * smoothstep(0.1, 0.35, rr) * climax * (0.5 + 0.6 * golpe) * vivo;
    }

    float v = abs(fract(x * 0.75 + semilla * 3.0) - 0.5) * 2.0;
    float v2 = abs(fract(x * 1.6 + semilla * 7.0 + 0.3) - 0.5) * 2.0;
    float cresta = min(0.70 + 0.16 * v, 0.76 + 0.10 * v2) + 0.015 * fbm(float2(x * 9.0, 2.0));
    float monte = smoothstep(cresta - 0.002, cresta + 0.002, y);
    float hondo = clamp((y - cresta) / 0.12, 0.0, 1.0);
    float nieve = (1.0 - smoothstep(0.0, 0.35, hondo)) * (0.6 + 0.4 * fbm(float2(x * 20.0, y * 30.0)));
    float3 roca = mix(float3(0.05, 0.06, 0.09), float3(0.015, 0.018, 0.03), hondo);
    float3 brilloAurora = mix(float3(0.25, 0.9, 0.6), float3(1.0, 0.3, 0.3), duro * 0.55);
    luz = mix(luz, roca + mix(float3(0.55, 0.65, 0.8), brilloAurora, 0.35) * nieve * (0.12 + 0.18 * energia + 0.1 * voz) * vivo, monte);
    return salida(luz, 0.2);
}
"""

    /** ECLIPSE: Eclipse total: llamarada en cada golpe, el anillo se enciende con la voz; anillo de diamante en el clímax. */
    val ECLIPSE = COMUNES + """
float cu(float x) { return x * x; }
half4 main(float2 fc) {
    float2 uv = fc / res;
    float asp = res.x / res.y;
    float2 p = float2((uv.x - 0.5) * asp, uv.y - 0.42);
    float r = length(p);
    float a = atan(p.y, p.x);
    float duro = smoothstep(0.35, 0.8, caracter);
    float fiesta = smoothstep(0.42, 0.58, baile);
    float vivo = 1.0 - 0.85 * silencio;
    float R = 0.16 + 0.006 * graves;
    float giro = t * (0.02 + 0.08 * duro) + fiesta * 0.25 * sin(3.14159 * pulso);
    float ag = a + giro;
    float3 luz = float3(0.0);

    float2 qe = fc / (res.y * 0.012);
    float2 ce = floor(qe);
    float he = hash(ce + floor(semilla * 50.0));
    luz += float3(0.9) * step(0.97, he) * ex(-dot(qe - ce - 0.5, qe - ce - 0.5) * 30.0) * (0.4 + 0.6 * agudos * sin(treal * 5.0 + he * 40.0)) * 0.6;
    float3 plata = mix(float3(0.85, 0.9, 1.0), c1, 0.25);
    float3 oro = mix(float3(1.0, 0.8, 0.45), c2, 0.25);
    float3 rojo = float3(1.0, 0.25, 0.08);
    float fuera = max(r - R, 0.0);

    float largo = (0.035 + 0.07 * energia + 0.04 * graves + 0.06 * climax) * (1.0 + 0.4 * duro);
    float serp = fbm(float2(ag * 6.0 / 3.14159 * 3.0, fuera * 6.0 - t * (0.2 + 0.8 * duro)));
    float serp2 = pw(0.5 + 0.5 * sin(ag * (14.0 + 10.0 * duro) + serp * 5.0), 2.0);
    float corona = ex(-fuera / largo) * (0.35 + 0.65 * serp2) * (0.6 + 0.8 * serp) * step(R, r);
    float3 colC = mix(mix(plata, oro, 0.5 + 0.5 * sin(ag * 2.0)), mix(rojo, float3(1.0, 0.6, 0.2), serp), duro * 0.7);
    luz += colC * corona * (0.45 + 0.45 * energia + 0.3 * voz) * vivo;

    float anillo = ex(-cu((r - R) / (0.004 + 0.004 * voz)));
    luz += mix(colC, float3(1.0), 0.6) * anillo * (0.35 + 0.9 * voz + 0.3 * golpe) * vivo;

    float perla = step(0.82, hash(float2(floor(ag * 30.0), floor(treal * 10.0)))) * ex(-cu((r - R) / 0.006)) * agudos;
    luz += float3(1.0, 0.97, 0.9) * perla * 2.0;

    if (golpe > 0.02) {
        float k = floor(pulso);
        float ak = hash(float2(k, 3.0)) * 6.2832;
        float da = atan(sin(a - ak), cos(a - ak));
        float alto = (0.03 + 0.12 * golpe) * (0.5 + 0.8 * duro + 0.3 * graves);
        float forma = ex(-cu(da / (0.06 + 0.05 * fuera / max(alto, 0.01)))) * ex(-fuera / alto) * step(R, r);
        float turb = 0.6 + 0.6 * fbm(float2(da * 20.0, fuera * 30.0 - treal * 3.0));
        luz += mix(float3(1.0, 0.45, 0.15), float3(1.0, 0.85, 0.6), 1.0 - duro) * forma * turb * golpe * 1.6 * vivo;
    }

    if (climax > 0.01) {
        float ad = 0.8 + semilla * 3.0;
        float2 pd = float2(cos(ad), sin(ad)) * R;
        float2 dd = p - pd;
        float rd = length(dd);
        float rayos = pw(abs(cos(atan(dd.y, dd.x) * 3.0)), 30.0) * ex(-rd * 6.0) + pw(abs(sin(atan(dd.y, dd.x) * 3.0)), 30.0) * ex(-rd * 9.0) * 0.6;
        luz += float3(1.0, 0.98, 0.94) * (ex(-rd * rd * 4000.0) * 2.0 + rayos * 0.8 + ex(-rd * 14.0) * 0.3) * climax * (0.7 + 0.5 * golpe) * vivo;
    }

    float disco = smoothstep(R + 0.002, R - 0.002, r);
    luz = mix(luz, float3(0.012, 0.012, 0.02) + c2 * 0.015 * (1.0 - r / R), disco);
    return salida(luz, 0.18);
}
"""

    /** HALO: Anillo de filamentos: abajo escucha el bajo, a los lados la voz y arriba los platillos. */
    val HALO = COMUNES + """
float cu(float x) { return x * x; }
half4 main(float2 fc) {
    float2 uv = fc / res;
    float asp = res.x / res.y;
    float2 p = float2((uv.x - 0.5) * asp, uv.y - 0.45);
    float duro = smoothstep(0.35, 0.8, caracter);
    float fiesta = smoothstep(0.42, 0.58, baile);
    float vivo = 1.0 - 0.85 * silencio;
    float giro = t * (0.03 + 0.12 * duro) + fiesta * 0.3 * sin(3.14159 * pulso);
    float r = length(p);
    float a = atan(p.x, -p.y);
    float R = 0.15 + 0.025 * graves + 0.02 * voz;
    float N = 96.0;
    float ag = a + giro;
    float u = (ag / 6.2832 + 0.5) * N;
    float k = floor(u);
    float fu = fract(u) - 0.5;

    float ak = (k + 0.5) / N * 6.2832 - 3.14159 - giro;
    float abajo = cu(0.5 + 0.5 * cos(ak));
    float arriba = cu(0.5 - 0.5 * cos(ak));
    float lados = 1.0 - abajo - arriba;
    float oido = abajo * graves + lados * voz + arriba * min(agudos * 1.5, 1.0);
    float azar = hash(float2(k, floor(semilla * 30.0)));
    float vaivenF = 0.5 + 0.5 * sin(treal * (1.0 + 3.0 * duro) + azar * 20.0);
    float largo = (0.02 + 0.10 * oido * (0.6 + 0.4 * vaivenF) + 0.06 * energia + 0.09 * golpe * (0.5 + duro) + 0.05 * climax) * vivo;
    float fuera = r - R;

    float grueso = mix(0.30, 0.14, duro);
    float lateral = ex(-cu(fu / grueso));
    float cuerpo = step(0.0, fuera) * smoothstep(largo, largo * (0.2 + 0.5 * (1.0 - duro)), fuera) * lateral;
    float punta = ex(-cu((fuera - largo) / 0.006)) * lateral * (0.4 + 1.2 * arriba * agudos);
    float3 col = mix(mix(c1, c2, abajo), mix(c2, c1, 0.5), arriba);
    col = mix(col, mix(float3(1.0, 0.25, 0.2), float3(1.0), arriba), duro * 0.45);
    float3 luz = float3(0.0);
    luz += col * cuerpo * (0.6 + 0.5 * energia + 0.6 * golpe) * vivo;
    luz += mix(col, float3(1.0), 0.7) * punta * vivo;

    luz += mix(col, float3(1.0), 0.5) * ex(-cu(fuera / 0.004)) * (0.5 + 0.6 * voz + 0.4 * golpe) * vivo;
    luz += mix(c1, c2, 0.5) * ex(-cu(max(-fuera, 0.0) / (0.05 + 0.05 * voz))) * step(fuera, 0.0) * (0.08 + 0.3 * voz) * vivo;
    luz += mix(c1, c2, 0.5) * ex(-r * 4.0) * 0.05 * (1.0 + golpe);

    if (climax > 0.01) {
        float R2 = R + 0.13 + 0.03 * golpe;
        float u2 = ((a - giro * 1.7) / 6.2832 + 0.5) * 60.0;
        float rayo = ex(-cu((fract(u2) - 0.5) / 0.12));
        float f2 = r - R2;
        float l2 = 0.03 + 0.06 * energia * hash(float2(floor(u2), 9.0));
        luz += mix(c2, float3(1.0), 0.4) * rayo * step(0.0, f2) * smoothstep(l2, 0.0, f2) * climax * 0.9 * vivo;
        luz += mix(c2, float3(1.0), 0.6) * ex(-cu(f2 / 0.003)) * climax * 0.6 * vivo;
    }
    return salida(luz, 0.2);
}
"""

    /** CRISTAL: Ecualizador de vidrio en espejo (bandas en b0..b3, tapitas en p0..p3). */
    val CRISTAL = COMUNES + """
uniform float4 b0; uniform float4 b1; uniform float4 b2; uniform float4 b3;
uniform float4 p0; uniform float4 p1; uniform float4 p2; uniform float4 p3;

float cu(float x) { return x * x; }
float banda(int i) {
    if (i < 4) return i == 0 ? b0.x : (i == 1 ? b0.y : (i == 2 ? b0.z : b0.w));
    if (i < 8) return i == 4 ? b1.x : (i == 5 ? b1.y : (i == 6 ? b1.z : b1.w));
    if (i < 12) return i == 8 ? b2.x : (i == 9 ? b2.y : (i == 10 ? b2.z : b2.w));
    return i == 12 ? b3.x : (i == 13 ? b3.y : (i == 14 ? b3.z : b3.w));
}
float tapa(int i) {
    if (i < 4) return i == 0 ? p0.x : (i == 1 ? p0.y : (i == 2 ? p0.z : p0.w));
    if (i < 8) return i == 4 ? p1.x : (i == 5 ? p1.y : (i == 6 ? p1.z : p1.w));
    if (i < 12) return i == 8 ? p2.x : (i == 9 ? p2.y : (i == 10 ? p2.z : p2.w));
    return i == 12 ? p3.x : (i == 13 ? p3.y : (i == 14 ? p3.z : p3.w));
}
half4 main(float2 fc) {
    float2 uv = fc / res;
    float duro = smoothstep(0.35, 0.8, caracter);
    float fiesta = smoothstep(0.42, 0.58, baile);
    float vivo = 1.0 - 0.85 * silencio;
    float piso = 0.66;

    float lado = abs(uv.x - 0.5) / 0.47;
    float fb = lado * 16.0;
    int i = int(min(floor(fb), 15.0));
    float fx = fract(fb) - 0.5;
    float v = banda(i) * (0.75 + 0.35 * energia) * vivo;
    float pk = tapa(i) * vivo;
    float altoMax = 0.46;
    float alto = v * altoMax;
    float yb = piso - uv.y;
    float3 cA = mix(c1, c2, vaiven);
    float3 cB = mix(c2, c1, vaiven);
    float hue = float(i) / 15.0;
    float3 col = mix(cA, cB, hue);
    col = mix(col, 0.5 + 0.5 * cos(6.2832 * (hue * 0.8 + semilla + float3(0.0, 0.33, 0.67))), duro * 0.5);

    col = mix(col, float3(1.0), fiesta * 0.5 * ex(-cu(fract(pulso * 0.5) * 18.0 - float(i))) );
    float3 luz = float3(0.0);
    float media = 0.40 + 0.05 * (1.0 - duro);
    float borde = mix(0.06, 0.02, duro);
    float dentro = smoothstep(media, media - borde, abs(fx)) * step(-0.002, yb) * smoothstep(alto + 0.004, alto - 0.002, yb) * step(lado, 1.0);
    if (dentro > 0.0) {

        float orilla = pw(abs(fx) / media, 6.0);
        float veta = duro * pw(0.5 + 0.5 * sin((fx * 4.0 + yb * 9.0) * 6.0), 8.0);
        float sube = clamp(yb / max(alto, 0.01), 0.0, 1.0);
        float3 vidrio = col * (0.25 + 0.55 * sube) + mix(col, float3(1.0), 0.7) * (orilla * 0.7 + veta * 0.5);
        vidrio += float3(1.0) * golpe * 0.25 * sube;
        luz += vidrio * dentro;
    }

    luz += mix(col, float3(1.0), 0.6) * ex(-cu((yb - alto) / 0.003)) * smoothstep(media, media - borde, abs(fx)) * step(lado, 1.0) * (0.5 + 0.5 * v);

    float tp = ex(-cu((yb - pk * altoMax - 0.01) / 0.0035)) * smoothstep(media, media - borde, abs(fx)) * step(lado, 1.0);
    luz += mix(col, float3(1.0), 0.8) * tp * (0.7 + 1.2 * agudos * step(0.6, hash(float2(float(i), floor(treal * 10.0)))));

    float yr = -yb;
    if (yr > 0.0) {
        float ond = sin(yr * 120.0 - treal * 10.0) * 0.002 * (0.3 + golpe);
        float lado2 = abs(uv.x + ond - 0.5) / 0.47;
        int j = int(min(floor(lado2 * 16.0), 15.0));
        float fx2 = fract(lado2 * 16.0) - 0.5;
        float v2 = banda(j) * (0.75 + 0.35 * energia) * vivo * altoMax;
        float refl = smoothstep(media, media - borde, abs(fx2)) * step(yr, v2) * step(lado2, 1.0) * ex(-yr * 9.0);
        float3 col2 = mix(cA, cB, float(j) / 15.0);
        luz += col2 * refl * 0.35;
    }
    luz += mix(cA, cB, 0.5) * ex(-cu(yb / 0.004)) * 0.25 * (0.5 + golpe);

    luz += mix(cA, cB, 0.5) * ex(-cu((uv.y - 0.45) / 0.22) - cu((uv.x - 0.5) / 0.35)) * (0.05 + 0.22 * voz) * vivo;

    if (climax > 0.01 && yb > 0.0) {
        float rayo = ex(-cu(fx / 0.08)) * smoothstep(alto, alto + 0.3, yb) * (1.0 - smoothstep(alto + 0.3, alto + 0.6, yb)) * step(lado, 1.0) * v;
        luz += mix(col, float3(1.0), 0.5) * rayo * climax * 0.6;
    }
    return salida(luz, 0.25);
}
"""

    /** ONDA: Ondas de choque: cada golpe suelta una onda (historia en o0..o3). */
    val ONDA = COMUNES + """
uniform float4 o0; uniform float4 o1; uniform float4 o2; uniform float4 o3;

float cu(float x) { return x * x; }
float3 onda(float2 p, float4 o, float duro, float3 c, float alcance) {
    float edad = treal - o.x;
    if (edad < 0.0 || edad > 2.4 || o.y < 0.01) return float3(0.0);
    float2 d = p - o.zw * 0.0;
    float r = length(p - float2(o.z, o.w) * 0.12);
    float vel = 0.35 + 0.35 * duro + 0.15 * o.y;
    float rr = edad * vel;
    float ancho = (0.006 + 0.016 * o.y) * (1.0 + edad * (1.0 - duro) * 1.5);
    float vida = ex(-edad * (2.2 - 1.2 * alcance));
    float frente = ex(-cu((r - rr) / ancho));
    float estela = (r < rr) ? ex(-(rr - r) / (0.03 + 0.05 * (1.0 - duro))) * 0.35 : 0.0;

    float ang = atan(p.y, p.x);
    float chis = step(0.86, hash(float2(floor(ang * 18.0 + o.x * 7.0), floor(treal * 12.0)))) * agudos * frente * 2.0;
    return mix(c, float3(1.0), 0.35 + 0.4 * duro) * (frente + estela + chis) * vida * (0.5 + o.y);
}
half4 main(float2 fc) {
    float2 uv = fc / res;
    float asp = res.x / res.y;
    float2 p = float2((uv.x - 0.5) * asp, uv.y - 0.45);
    float duro = smoothstep(0.35, 0.8, caracter);
    float vivo = 1.0 - 0.85 * silencio;
    float3 cA = mix(c1, c2, vaiven);
    float3 cB = mix(c2, c1, vaiven);

    float edad0 = treal - o0.x;
    float2 q = p;
    if (duro > 0.01 && edad0 > 0.0 && edad0 < 1.0) {
        float r0 = length(p);
        float rr = edad0 * (0.35 + 0.35 * duro + 0.15 * o0.y);
        q += normalize(p + 0.0001) * ex(-cu((r0 - rr) / 0.03)) * 0.012 * duro * o0.y * ex(-edad0 * 2.0);
    }
    float alcance = clamp(energia + 0.3 * climax, 0.0, 1.0);
    float3 luz = float3(0.0);
    luz += onda(q, o0, duro, cA, alcance) + onda(q, o1, duro, cB, alcance) + onda(q, o2, duro, cA, alcance) + onda(q, o3, duro, cB, alcance);
    float r = length(q);

    float nucleo = ex(-r * r / (0.002 + 0.004 * graves + 0.003 * voz));
    luz += mix(cA, float3(1.0), 0.6) * nucleo * (0.4 + 0.5 * voz + 0.6 * golpe) * vivo;
    luz += mix(cA, cB, 0.5) * ex(-r * (6.0 - 2.0 * voz)) * (0.06 + 0.12 * graves + 0.15 * voz) * vivo;

    float a = atan(q.y, q.x) + t * (0.05 + 0.2 * duro);
    float Rp = 0.22 + 0.03 * graves + 0.04 * climax;
    float2 cp = float2(floor(a * 24.0 / 6.2832), 0.0);
    float hp = hash(cp + floor(semilla * 40.0));
    float rp = Rp + (hp - 0.5) * 0.05 + 0.02 * sin(treal * 2.0 + hp * 20.0);
    float2 pp = float2(cos((cp.x + 0.5) * 6.2832 / 24.0 - t * (0.05 + 0.2 * duro)), sin((cp.x + 0.5) * 6.2832 / 24.0 - t * (0.05 + 0.2 * duro))) * rp;
    float dp = length(q - pp);
    luz += mix(cB, float3(1.0), 0.5) * ex(-dp * dp * 9000.0) * (0.4 + 0.8 * agudos + 0.4 * golpe) * vivo;

    if (climax > 0.01) {
        float rayos = pw(0.5 + 0.5 * cos(atan(q.y, q.x) * 16.0 + t * 0.6), 14.0);
        luz += mix(cA, float3(1.0), 0.5) * rayos * ex(-r * 3.0) * smoothstep(0.03, 0.12, r) * climax * (0.3 + 0.6 * golpe) * vivo;
    }
    return salida(luz, 0.2);
}
"""

    /** CONSTELACIONES: Cada golpe enciende una estrella y la une a la anterior; cada 6, una constelación. */
    val CONSTELACIONES = COMUNES + """
float cu(float x) { return x * x; }
float3 tono(float h) { return 0.5 + 0.5 * cos(6.2832 * (h + float3(0.0, 0.33, 0.67))); }
float segmento(float2 p, float2 a, float2 b, float curva) {
    float2 ba = b - a;
    float k = clamp(dot(p - a, ba) / max(dot(ba, ba), 0.00001), 0.0, 1.0);
    float2 n = float2(-ba.y, ba.x);
    float2 q = a + ba * k + n * curva * k * (1.0 - k) * 1.2;
    return length(p - q);
}
float2 estrella(float cid, float i) {
    float2 cen = float2((hash(float2(cid, 1.0)) - 0.5) * 0.30, (hash(float2(cid, 2.0)) - 0.5) * 0.55 + 0.05);
    return cen + (float2(hash(float2(cid, 10.0 + i)), hash(float2(cid, 20.0 + i))) - 0.5) * float2(0.30, 0.30);
}
half4 main(float2 fc) {
    float2 p = (fc - 0.5 * res) / res.y;
    float duro = smoothstep(0.35, 0.8, caracter);
    float fiesta = smoothstep(0.42, 0.58, baile);
    float vivo = 1.0 - 0.85 * silencio;
    float giro = fiesta * 0.06 * sin(3.14159 * pulso) + 0.02 * sin(t * 0.1);
    p = float2(p.x * cos(giro) - p.y * sin(giro), p.x * sin(giro) + p.y * cos(giro));
    float3 luz = float3(0.0);

    float2 qe = fc / (res.y * 0.010);
    float2 ce = floor(qe);
    float he = hash(ce + floor(semilla * 50.0));
    luz += float3(0.85, 0.9, 1.0) * step(0.965, he) * ex(-dot(qe - ce - 0.5, qe - ce - 0.5) * 25.0) * (0.35 + 0.35 * sin(treal * (2.0 + 8.0 * agudos) + he * 40.0) + 0.6 * agudos * step(0.5, fract(he * 13.0 + floor(treal * 8.0) * 0.37))) * 0.55 * vivo;
    luz += mix(c1, c2, 0.5 + 0.5 * p.y) * pw(fbm(p * 2.0 + float2(semilla * 7.0, t * 0.01)), 2.5) * (0.05 + 0.12 * voz) * vivo;
    float n = floor(pulso);
    float cidAct = floor(n / 6.0);
    float iAct = n - cidAct * 6.0;
    float vivas = 1.0 + floor(energia * 3.0 + climax * 3.0);
    float curva = (1.0 - duro) * 0.5;
    for (int c = 0; c < 4; c++) {
        float fc2 = float(c);
        if (fc2 >= vivas && climax < 0.01) continue;
        float cid = cidAct - fc2;
        if (cid < 0.0) continue;
        float completas = (c == 0) ? iAct : 5.0;
        float apaga = (c == 0) ? 1.0 : max(1.0 - (fc2 - 0.0) / (vivas + 0.5), 0.15);
        apaga = max(apaga, climax);
        float3 col = mix(tono(cid * 0.31 + semilla), mix(c1, c2, fract(cid * 0.5)), 0.4);
        float2 prev = estrella(cid, 0.0);
        for (int i = 0; i <= 5; i++) {
            float fi = float(i);
            if (fi > completas) break;
            float2 st = estrella(cid, fi);

            float nueva = (c == 0 && fi == completas) ? golpe : 0.0;
            float tam = 0.0024 + 0.0026 * graves + 0.005 * nueva;
            float2 d = p - st;
            float dd = dot(d, d);
            luz += mix(col, float3(1.0), 0.7) * (ex(-dd / (tam * tam * 0.4)) * 1.6 + ex(-dd / (tam * tam * 6.0)) * 0.35) * apaga * vivo;

            if (i > 0) {
                float avanceL = (c == 0 && fi == completas) ? clamp(fase * (2.5 + 3.0 * duro), 0.0, 1.0) : 1.0;
                float2 meta = mix(prev, st, avanceL);
                float ds = segmento(p, prev, meta, curva * 0.15);
                float grueso = 0.0018 + 0.0012 * voz;
                luz += col * ex(-cu(ds / grueso)) * (0.45 + 0.5 * voz + 0.3 * climax) * apaga * vivo;
                luz += col * ex(-cu(ds / (grueso * 6.0))) * 0.08 * (0.5 + voz) * apaga * vivo;
            }
            prev = st;
        }

        if (c > 0 || iAct >= 5.0) {
            float2 cen = float2((hash(float2(cid, 1.0)) - 0.5) * 0.36, (hash(float2(cid, 2.0)) - 0.5) * 0.7);
            luz += col * ex(-dot(p - cen, p - cen) * 25.0) * 0.06 * (1.0 + voz) * apaga * vivo;
        }
    }
    return salida(luz, 0.22);
}
"""

    /** GALAXIA: Galaxia en espiral: el golpe enciende el núcleo y manda una ola por los brazos. */
    val GALAXIA = COMUNES + """
float cu(float x) { return x * x; }
half4 main(float2 fc) {
    float2 p0 = (fc - 0.5 * res) / res.y;
    float duro = smoothstep(0.35, 0.8, caracter);
    float fiesta = smoothstep(0.42, 0.58, baile);
    float vivo = 1.0 - 0.85 * silencio;
    float inc = semilla * 6.2832 + fiesta * 0.15 * sin(3.14159 * pulso);
    float2 g = float2(p0.x * cos(inc) - p0.y * sin(inc), p0.x * sin(inc) + p0.y * cos(inc));
    g.y *= 1.75 + 0.2 * sin(t * 0.05);
    float rg = length(g);
    float ag = atan(g.y, g.x);
    float giro = viaje * (0.05 + 0.12 * duro) + t * 0.02;
    float apriete = 2.4 + 1.2 * duro;
    float fasebrazo = ag - apriete * log(rg + 0.015) - giro;
    float brazos = pw(0.5 + 0.5 * cos(2.0 * fasebrazo), 2.2 - 0.8 * (1.0 - duro));
    float polvo = fbm(g * 7.0 + float2(cos(giro), sin(giro)) * 2.0);
    float disco = ex(-rg * 3.0);

    float ola = ex(-cu((rg - fase * (0.5 + 0.6 * duro)) / 0.03)) * golpe;
    float3 azul = mix(c1, float3(0.6, 0.75, 1.0), 0.5);
    float3 oro = mix(c2, float3(1.0, 0.82, 0.55), 0.45);
    float3 col = mix(azul, oro, polvo);
    col = mix(col, mix(float3(1.0, 0.25, 0.3), float3(0.7, 0.3, 1.0), polvo), duro * 0.5);
    float3 luz = float3(0.0);
    luz += col * brazos * disco * (0.25 + 0.4 * polvo) * (0.6 + 0.35 * energia + 0.5 * voz + 1.2 * ola) * vivo;

    luz *= 1.0 - 0.35 * smoothstep(0.55, 0.75, fbm(g * 12.0 + 3.0)) * brazos;

    float nuc = ex(-rg * rg / (0.0025 + 0.004 * graves + 0.002 * climax));
    luz += mix(oro, float3(1.0), 0.6) * nuc * (0.7 + 0.4 * graves + 0.9 * golpe) * vivo;
    luz += oro * ex(-rg * 9.0) * (0.15 + 0.2 * graves + 0.2 * voz) * vivo;

    float2 q = g * 70.0;
    float2 ce = floor(q);
    float h = hash(ce);
    float densa = brazos * disco;
    float chispa = 0.5 + 0.5 * sin(treal * 3.0 + h * 40.0) + 1.5 * agudos * step(0.7, fract(h * 17.0 + floor(treal * 9.0) * 0.41));
    luz += float3(1.0) * step(0.985 - 0.25 * densa, h) * ex(-dot(q - ce - 0.5, q - ce - 0.5) * 25.0) * chispa * (0.3 + 0.7 * densa) * vivo;

    float2 qb = fc / (res.y * 0.012);
    float2 cb = floor(qb);
    float hb = hash(cb + 7.0);
    luz += float3(0.8, 0.85, 1.0) * step(0.975, hb) * ex(-dot(qb - cb - 0.5, qb - cb - 0.5) * 30.0) * 0.4 * vivo;

    if (climax > 0.01) {
        for (int j = 0; j < 3; j++) {
            float fj = float(j);
            float per = 1.8 + fj * 0.7;
            float nn = floor(treal / per + fj * 0.37);
            float e = fract(treal / per + fj * 0.37);
            float2 ini = float2(hash(float2(nn, fj)) * 0.5 - 0.05, -0.1 + 0.6 * hash(float2(fj, nn)));
            float2 dir = normalize(float2(-1.0, -0.5));
            float2 d = p0 - (ini + dir * e * 0.9);
            float atras = -dot(d, dir);
            float lado = d.x * dir.y - d.y * dir.x;
            float traza = step(0.0, atras) * ex(-lado * lado / 0.000004) * ex(-atras * 7.0) * smoothstep(0.0, 0.15, e) * smoothstep(1.0, 0.6, e);
            luz += float3(1.0, 0.95, 0.85) * (traza * 1.2 + ex(-dot(d, d) * 9000.0) * smoothstep(1.0, 0.6, e)) * climax;
        }
    }
    return salida(luz, 0.22);
}
"""

    /** VELAS: Velas encendidas: la llama brinca con el golpe y sube con la voz; farolitos en el clímax. */
    val VELAS = COMUNES + """
float cu(float x) { return x * x; }
half4 main(float2 fc) {
    float2 uv = fc / res;
    float asp = res.x / res.y;
    float x = (uv.x - 0.5) * asp;
    float y = 1.0 - uv.y;
    float duro = smoothstep(0.35, 0.8, caracter);
    float fiesta = smoothstep(0.42, 0.58, baile);
    float vivo = 1.0 - 0.8 * silencio;
    float3 luz = float3(0.0);
    float meneo = fiesta * 0.5 * sin(3.14159 * pulso);

    float mesa = 0.17;

    for (int b = 0; b < 6; b++) {
        float fb = float(b);
        float2 cb = float2((hash(float2(fb, 3.0 + floor(semilla * 20.0))) - 0.5) * asp * 0.95, 0.38 + 0.4 * hash(float2(fb, 7.0)));
        float rb = 0.05 + 0.05 * hash(float2(fb, 9.0));
        float db = length(float2(x, y) - cb);
        luz += mix(float3(1.0, 0.6, 0.3), c1, 0.3) * smoothstep(rb, rb * 0.8, db) * (0.03 + 0.05 * voz + 0.02 * sin(treal * 0.7 + fb)) * vivo;
    }
    for (int k = 0; k < 7; k++) {
        float fk = float(k);
        float orden = abs(fk - 3.0);

        float prendida = smoothstep(orden - 0.6, orden + 0.4, 0.7 + energia * 2.8 + climax * 3.0) * vivo;
        float cx = (fk - 3.0) * 0.078 + 0.008 * sin(fk * 5.0 + semilla * 9.0);
        float altoV = 0.08 + 0.10 * hash(float2(fk, floor(semilla * 30.0)));
        float base = mesa;
        float tope = base + altoV;
        float anchoV = 0.028 + 0.006 * hash(float2(fk, 4.0));
        float dx = x - cx;

        float cuerpo = smoothstep(anchoV, anchoV - 0.002, abs(dx)) * step(base, y) * step(y, tope);
        float cerca = ex(-(tope - y) * 18.0);
        float3 cera = mix(float3(0.85, 0.8, 0.72), mix(c1, float3(1.0), 0.6), 0.25);
        luz += cera * cuerpo * (0.18 + 0.5 * cerca * prendida) * (0.4 + 0.6 * prendida);
        if (prendida < 0.01) continue;

        float inquieta = (0.003 + 0.008 * duro) * sin(treal * (7.0 + 9.0 * duro) + fk * 3.0) + 0.004 * fbm(float2(treal * (2.0 + 5.0 * duro), fk)) - 0.002;
        float brinco = golpe * (0.25 + 0.35 * duro);
        float alto = (0.036 + 0.04 * voz + 0.015 * energia) * (1.0 + brinco + 0.3 * climax) * prendida;
        float lean = (meneo * 0.012 + inquieta) * clamp((y - tope) / max(alto, 0.01), 0.0, 1.5);
        float2 dl = float2((dx - lean) / (0.013 + 0.003 * graves), (y - tope - 0.010) / max(alto, 0.005));
        float gota = ex(-(dl.x * dl.x + max(dl.y, 0.0) * max(dl.y, 0.0) * 1.2 + min(dl.y, 0.0) * min(dl.y, 0.0) * 6.0) * 1.5);
        float centro = ex(-(dl.x * dl.x * 4.0 + cu(dl.y + 0.3) * 3.0) * 2.0);
        luz += mix(float3(1.0, 0.45, 0.1), float3(1.0, 0.92, 0.7), gota) * gota * (1.2 + 0.4 * voz) * prendida;
        luz += float3(0.35, 0.5, 1.0) * centro * 0.18 * prendida;

        float2 dg = float2(dx, y - tope - 0.015);
        luz += mix(float3(1.0, 0.55, 0.25), c1, 0.15) * ex(-dot(dg, dg) / (0.004 + 0.01 * graves + 0.006 * voz)) * (0.25 + 0.2 * energia + 0.25 * golpe) * prendida;

        float2 dr = float2(dx * 0.8, (y - mesa + 0.01) * 3.0);
        luz += float3(1.0, 0.6, 0.3) * ex(-dot(dr, dr) * 120.0) * 0.25 * prendida * step(y, mesa);
    }

    float tabla = step(y, mesa);
    luz += mix(float3(0.06, 0.035, 0.025), float3(0.12, 0.07, 0.04), fbm(float2(x * 3.0, y * 40.0))) * tabla * (0.4 + 0.6 * energia) * vivo;

    float2 q = float2(x * 30.0 + sin(y * 6.0 + t) * 0.5, (y - treal * (0.05 + 0.08 * duro)) * 30.0);
    float2 ce = floor(q);
    float h = hash(ce);
    luz += float3(1.0, 0.7, 0.35) * step(0.985 - 0.04 * agudos, h) * ex(-dot(q - ce - 0.5, q - ce - 0.5) * 30.0) * smoothstep(0.65, 0.25, y) * step(mesa + 0.05, y) * (0.3 + 1.2 * agudos) * vivo;

    if (climax > 0.01) {
        for (int k = 0; k < 7; k++) {
            float fk = float(k);
            float h1 = hash(float2(fk, 11.0 + floor(semilla * 50.0)));
            float sube = fract(treal * (0.035 + 0.02 * h1) + h1);
            float2 cen = float2((h1 - 0.5) * asp * 0.9 + 0.05 * sin(treal * 0.5 + fk), 0.3 + sube * 0.85);
            float tam = 0.016 + 0.016 * hash(float2(fk, 3.0));
            float2 d = (float2(x, y) - cen) / tam;
            float farol = smoothstep(0.75 + 0.25 * d.y, 0.6 + 0.25 * d.y, abs(d.x)) * smoothstep(1.05, 0.95, abs(d.y));
            float fade = smoothstep(1.15, 0.85, cen.y) * climax;
            luz += mix(float3(1.0, 0.85, 0.5), float3(0.95, 0.4, 0.12), clamp(d.y * 0.5 + 0.5, 0.0, 1.0)) * farol * 0.9 * fade;
            luz += float3(1.0, 0.5, 0.2) * ex(-dot(d, d) * 0.12) * 0.12 * fade;
        }
    }
    return salida(luz, 0.35);
}
"""

    /** Todos (para la autoprueba del celular). */
    val TODOS = listOf("CONCIERTO" to CONCIERTO, "SEDA" to SEDA, "ESTRELLAS" to ESTRELLAS, "AGUA" to AGUA, "FUEGO" to FUEGO, "AURORA" to AURORA, "ECLIPSE" to ECLIPSE, "HALO" to HALO, "CRISTAL" to CRISTAL, "ONDA" to ONDA, "CONSTELACIONES" to CONSTELACIONES, "GALAXIA" to GALAXIA, "VELAS" to VELAS)
}
