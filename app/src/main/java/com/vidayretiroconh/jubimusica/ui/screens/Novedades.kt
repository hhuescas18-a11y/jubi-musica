package com.vidayretiroconh.jubimusica.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidayretiroconh.jubimusica.ui.AppViewModel
import com.vidayretiroconh.jubimusica.ui.components.BordeOro
import com.vidayretiroconh.jubimusica.ui.theme.Jc

data class Version(val numero: Int, val nombre: String, val titulo: String, val fecha: String, val cambios: List<String>)

/** Historial de versiones. La primera de la lista es la actual. */
object Versiones {
    val lista = listOf(
        Version(
            15, "13.1", "Carpetas a tu forma", "26 de diciembre de 2026",
            listOf(
                "🔷 Cada carpeta escoge su forma en el inicio: círculo, curvitas, cuadrada, arco, hexágono, flor o corazón (con su neón siguiendo la forma). Sirve en todas: las tuyas, Favoritas, Karaoke, tus artistas, tus géneros y tus mezclas.",
                "🎤 La foto de tus artistas ya se puede cambiar: pon la foto o el video que quieras y así se ve en el inicio.",
                "🎬 Los videos de portada ahora duran hasta 10 segundos, en todas las carpetas.",
                "🍻 «Preparar más karaokes»: el botón ✓ Preparar ahora está arriba, siempre a la vista, y se forman en la fila una tras otra.",
                "🧹 Las carpetas que arma Jubi solas ya no traen «Guardarla como mi carpeta».",
            ),
        ),
        Version(
            14, "13", "Personalización extrema", "26 de diciembre de 2026",
            listOf(
                "📸 Compartir en redes, rehecho: 30 diseños (Ticket de la peda, Chat, Nota del celular, Pizarrón de cantina, Cartel de palenque, Neón en la pared, Pantalla de karaoke, Periódico, Postal…), 24 fondos más tu propia foto, 60 stickers y el modo Libre para armarla desde cero.",
                "✌️ Con dos dedos, como en Instagram: mueves, agrandas y giras cualquier cosa; se pega sola derecha o en diagonal (con vibración) y hay guías al centro.",
                "🥥 La marca va siempre dentro de la zona que ninguna red recorta, nunca más chica que su tamaño normal; la puedes agrandar y girar.",
                "🍻 En la fiesta, tus amigos también comparten la letra desde su celular, con el momento congelado: nada los saca del editor aunque cambie la canción o se acabe la fiesta.",
                "✨ Tus amigos pueden poner de fondo los efectos de verdad de la app (Fuego, Galaxia, Aurora, Velas…) latiendo con el ADN de la canción.",
                "🎤 Karaoke más fino: una IA nueva para la música y el modo máximo junta dos IA (voz y música). Lo medimos con pistas de estudio reales. Escoges qué canciones convertir (por carpeta o una por una) y se preparan aunque cierres la app, con su notificación.",
                "⚡ Si tu celular tiene chip de inteligencia artificial, se mide y se usa solo si de verdad es más rápido y sale igual.",
                "🧬 El ADN ahora sí se hace en todas tus canciones (las de antes se quedaban sin él), con su avance real: «ADN listo en X de Y».",
                "🎆 Efectos: a resolución completa en celulares de gama alta (sin cuadritos), se congelan en pausa y reviven al darle play, y más vida cuando la música regresa de golpe.",
                "🎰 Fiesta: «¿A quién le toca cantar?» al azar, a alguien en especial o ¡todos juntos!; dedicatorias con nombre o anónimas; mensajes del DJ a todos o a una persona; «DJ Cocoteando ya vio tu pedido»; 38 emojis y «Lo que sonó» al final.",
                "📺 La tele del inicio ahora es una tele de los 90 de verdad: tubo curvo, antenas de conejo, rejilla y perillas.",
                "📱 Widget: escoges sus botones (línea de tiempo, ±10 s, ⏮ ⏭, karaoke), botones de cristal y hasta 6 de las carpetas que más escuchas.",
                "🔥 «Las que más escucho» ahora es tu top 20. Y la vibración fina está en todo lo que tocas.",
            ),
        ),
        Version(
            13, "12", "Fiesta Cocoteando", "26 de diciembre de 2026",
            listOf(
                "🍻 Fiesta Cocoteando: tus amigos escanean tu QR (o les mandas la invitación por WhatsApp con Jubi y los cocos) y ven la letra de lo que suena en su propio celular, al mismo tiempo que tú. No instalan nada.",
                "🎧 Hoy pone la música DJ Cocoteando: ellos solo ven la letra. Nunca tu menú, tus notificaciones ni nada más de tu celular.",
                "⏱️ Sin retraso: cada celular dibuja la letra con el reloj de tu celular, así que todos van al mismo tiempo aunque el Wi-Fi esté lento. Si la música sale por una bocina Bluetooth, ajustas su retraso para todos.",
                "🎨 Cada invitado acomoda SU pantalla: tamaño de letra, 6 fondos (playa, fogata, estrellas, neón, negro y uno claro para el sol), estilo y color de la letra, traducción y alto contraste.",
                "🎤 «¡TODOS!» cuando llega el coro, cuenta regresiva antes de que empiece la letra, y pantalla de «a bailar» en las canciones sin letra.",
                "🍻 Reacciones que flotan en todas las pantallas (y en la tuya), pedidos de canción con dedicatoria que tú decides si pones, y la ruleta «¿A quién le toca cantar?».",
                "📶 «El Wi-Fi de la fiesta»: tu celular crea una red solo para la fiesta, sin compartir tu internet, y tus amigos se conectan con un QR sin escribir contraseña.",
                "🔋 La fiesta sigue aunque salgas de la app o apagues la pantalla, mientras suene la música. Si se va la señal, todos se reconectan solos justo donde va la canción. Si la app se cierra de golpe, la fiesta revive con el mismo código.",
                "🔒 Pausar compartir, cerrar la puerta a invitados nuevos, silenciar o sacar a alguien, y la fiesta se cierra sola si la música se queda parada.",
                "🏆 Al final, a todos les sale «¡Estuvo buena la fiesta!» con el resumen de la noche, y tú puedes compartir el recuerdo.",
            ),
        ),
        Version(
            12, "11", "Efectos que viven tu canción", "26 de diciembre de 2026",
            listOf(
                "🧬 El ADN de cada canción: la app estudia solita el sonido de cada canción (los golpes de la batería, el bajo, la voz y los platillos) y los efectos lo siguen al instante. La fuerza de la voz se mide con la misma inteligencia del karaoke, poco a poco mientras tu celular se carga. Tú no haces nada.",
                "🔥 13 efectos rehechos, y cada uno siempre es él mismo: el golpe es un impulso, el bajo da tamaño, la voz los levanta y los platillos sacan destellos. En el rock todo es violento; en la balada, lento y cálido; en la cumbia, baila. Nuevos: Constelaciones, Galaxia y Velas. Se fue «Fiesta de confeti».",
                "🔋 Los efectos ahora cuidan tu batería: se pintan a la mitad de resolución (no se nota) y a 60 cuadros por segundo.",
                "📺 Tu inicio es una tele con la playa viva de fondo (de día, de tarde o de noche): tu saludo, tus canciones, tu ambiente, la canción con ⏮ ▶ ⏭ y tus botones en una barrita. El título COCOTEANDO, más grande y al centro.",
                "📸 Compartir, más libre que nunca: el botón va junto al corazón y CONGELA el momento (aunque cambie la canción). Escoges cuánta letra (de una línea hasta la imagen llena), el fondo puede ser tu pantalla con el efecto, estilos de letra (neón, fiesta, degradado, contorno), stickers y tu texto que mueves, agrandas y giras con los dedos, la marca se acomoda sola donde no tapa y también la mueves. Deshacer y rehacer.",
                "🍻 Nueva carpeta «Karaoke» en tu inicio: se llena sola con cada canción que conviertes en karaoke. Desde ahí suenan directo sin la voz para que cantes (en el reproductor le regresas la voz cuando quieras).",
                "📁 Carpetas: agrega canciones desde cualquier carpeta (copiar o mover, por carpeta o por canción, ordenadas A-Z, Z-A, recientes o antiguas). Al borrar una carpeta escoges: solo la carpeta (tus canciones regresan a sus géneros) o con todo y canciones. Los géneros ya no dicen «guardarla como mi carpeta». Y ves el lugar de tu carpeta mientras la subes o la bajas.",
                "🎚️ Sonido: los estilos del ecualizador ahora se distinguen de verdad, el refuerzo de graves agrega armónicos para que el bajo se sienta hasta en la bocina del celular, y el espacio abre también canciones que vienen casi en mono.",
                "📺 Roku: ya no se reinicia Media Assistant al cambiar de canción, adelantar y atrasar funciona de verdad (10 segundos por toque) y el reloj de la tele ya no se adelanta.",
                "🖥️ «Para ti en la red» ahora son monitores de computadora con la portada y YouTube. «Tu Resumen» trae tu corazón musical y tu ADN musical (¿eres de fiesta, de rock o romántico?).",
                "📱 Widgets: 6 diseños (Cristal, Neón, Playa, Vinilo, Casete y Mínimo) y color fijo si quieres. Títulos con la letra gordita de Cocoteando. El menú del reproductor ya no vibra.",
            ),
        ),
        Version(
            11, "10", "Tu tele Roku y tu última canción", "25 de diciembre de 2026",
            listOf(
                "🔍 Nuevo «Revisar mi tele» (en «Mandar a…»): revisa tu Wi-Fi paso a paso, encuentra la tele aunque el módem no ayude, te dice si la Roku está bloqueando a las apps y qué opción cambiar, instala «Media Assistant» si falta, y tiene «Probar sonido en la tele» y el plan B de Smart View.",
                "📺 Roku: desde 2022 Roku cerró su reproductor «Play on Roku» a otras apps; ahora la música llega por el canal gratis «Media Assistant». Si tu tele no lo tiene, la app te abre la tienda en la tele para agregarlo con un clic.",
                "📱 Widgets nuevos: 5 controles (anterior, atrás 10 s, tocar/pausar, adelante 10 s, siguiente) y la barra se toca para brincar a esa parte de la canción. Nuevo widget «Tus carpetas» con las 4 que más escuchas y su portada. En Ajustes → Widgets: qué tan transparente, con o sin letra y la portada de fondo.",
                "📸 Compartir en redes: en el menú del reproductor, «Compartir en redes». Cada canción trae 3 diseños (de 12) con la onda REAL de su sonido, los colores de su portada y la línea que iba sonando; 🔀 te trae otros 3. Modo «Estrofa»: escoges hasta 8 líneas y salen en hoja de letra, cita o pantalla de concierto. Cambias el fondo, el neón y el tamaño de letra; tamaño historia o publicación; compartir directo o guardar en tu galería.",
                "🔤 Ordena cada carpeta como quieras: de la A a la Z, de la Z a la A, las más nuevas o las más viejas primero (por cuándo las descargaste). Lo aplicas solo ahí, en todas tus carpetas (y las nuevas nacen así) o en las que escojas con palomita.",
                "💎 Botones y línea del tiempo premium: 4 estilos de botones (Joya dorada, Cristal, Minimal con el anillo de la canción, Neón) y 5 de línea del tiempo (la onda REAL de tu canción, hilo de oro, cápsula de cristal, neón y perlas). Se eligen en Ajustes → Reproductor, con vista previa.",
                "🎆 Pulido gráfico: Concierto (haces de luz con humo de verdad), Seda (cintas de satín), Polvo de estrellas (salto entre capas de estrellas sobre una nebulosa), Agua (lago de noche con la luna) y Fuego ahora se dibujan con la tarjeta gráfica, pixel por pixel. Y saben cuándo entra el coro: ahí todo se enciende más.",
                "💓 Efectos con corazón: ahora aprenden el tempo de CADA canción y laten exactamente a tiempo, aunque un golpe no se oiga. Las baladas se mueven lento y suave; las movidas, rápido y con todo. Cada canción se ve distinta.",
                "🎤 Concierto rehecho: los reflectores cambian de posición en cada golpe como en un show programado, el público brinca al ritmo y levanta las manos con la tarola.",
                "✨ Polvo de estrellas y Seda: cada golpe te empuja entre las estrellas y los fuertes te lanzan a la velocidad de la luz; los hilos de seda se abren con una ola en cada golpe y cambian de color cada compás.",
                "🔥 Nuevo efecto Fuego: llamas que crecen con el bajo, saltan con cada golpe y sueltan chispas con los agudos.",
                "💧 Agua nueva: un lago de noche con la luna reflejada; cada golpe cae como una gota que salpica y abre anillos de luz.",
                "📺 Roku: ya puedes adelantar y atrasar (la canción se vuelve a mandar desde ese segundo), sigue donde ibas al conectarte, y al terminar pasa SOLA a la siguiente.",
                "📺 Roku: si la tele está en modo «limitado» la música igual suena y la app lleva la cuenta del tiempo; si algo no se deja (pausa, volumen), te dice exactamente por qué en vez de solo fallar.",
                "🖼️ Portada en alta calidad (⋮ → «Portada en alta calidad»): busca la portada OFICIAL en el catálogo de Apple Music, te enseña las opciones y guarda la que escojas en 1 500 × 1 500. Se ve nítida en el celular y en la tele.",
                "🌐 Ajustes › Internet y datos: ahora empieza en «Solo Wi-Fi» (tus datos móviles no se tocan, ni aunque el Wi-Fi se caiga a medio camino). Dice claro qué usa internet, cuánto gasta y qué nunca lo usa.",
                "🔋 Los efectos con la música ya no calculan nada cuando nadie los ve (pantalla apagada, app cerrada o efecto «Ninguno»).",
                "⚡ Afinar la letra AL INSTANTE (segundos, sin IA): escucha dónde entra el cantante (la voz va al centro de las bocinas) y acomoda cada línea y palabra. «Afinar fino con IA» sigue ahí para las canciones muy mezcladas.",
                "🎉 Se quitó la «Fiesta en toda la casa» (y con ella el uso del micrófono): la app queda más ligera y enfocada.",
                "📺 Encuentra más aparatos: además de preguntar en el Wi-Fi, revisa la red casa por casa (dirección por dirección) buscando teles Roku, en cualquier Wi-Fi donde estés. Cada Wi-Fi enseña solo sus aparatos.",
                "▶️ Seguir escuchando: al volver a abrir la app aparece la canción en la que te quedaste, en el mismo segundo. El widget también la recuerda y su ▶ la sigue.",
                "❤️ «Me encanta» ahora va arriba, junto a la portada y el nombre (como Spotify), lejos de donde se toca para salir.",
                "🎚️ Ecualizador: la primera opción es «Manual» y es la única que se mueve con el dedo (ya no se mueve por error). Los demás tienen «Editar», «Mantén para oír cómo estaba», «Restablecer», «Guardar» y «Guardar como nuevo». Hasta 10 sonidos tuyos, con nombre, y se pueden renombrar o borrar.",
                "💪 Mezclas para tu vida: ahora solo las que TÚ creas (la app ya no las arma sola).",
                "🌅 Ambiente vivo: agrega tus propios horarios con un reloj sencillo; cada uno dice «desde las… hasta las…».",
            ),
        ),
        Version(
            10, "9", "A la tele y al Nest Hub", "24 de diciembre de 2026",
            listOf(
                "👆 Sincronizar al instante: si la letra va adelantada o atrasada, tocas «¡YA!» cuando el cantante empieza una línea y la letra completa se mueve a ese momento. Con 3 o 4 toques queda al milisegundo, y se guarda.",
                "«Afinar con la voz (IA)» ahora enseña su avance: paso 1 de 2 (separar la voz) con porcentaje y cuánto falta, y paso 2 (acomodar cada palabra). En el reproductor aparece «🎤 IA %» mientras trabaja.",
                "«Mandar a…»: tu música suena en la tele, el Nest Hub, las bocinas Nest, un Chromecast o Google TV, y en teles Samsung, LG, Sony y más. Todo por tu mismo Wi-Fi, sin costo.",
                "🎉 Fiesta en toda la casa: la misma canción en varios aparatos a la vez (Nest, Chromecast, Google TV, Samsung, Roku). Un solo reloj para toda la casa: cada aparato se revisa varias veces por segundo y se corrige solo, primero tocando un poquito más rápido o más lento (sin que se note) y, si hace falta, brincando al punto exacto según lo que ese aparato tarda (lo aprende solo).",
                "Prueba de aplausos y «ajuste fino» por aparato para empatar las bocinas de oído; se guarda para la próxima fiesta. Volumen de cada aparato por separado.",
                "La app encuentra sola los aparatos de la casa donde estés y te los muestra con su nombre. Escoges uno y listo.",
                "Tu celular se vuelve el control: pausa, adelanta, cambia de canción y ve la letra; los botones de volumen del celular le suben o bajan a la tele.",
                "Con el karaoke prendido, a la tele le llega la canción sin la voz. Los videos musicales se ven en la tele.",
                "Sigue sonando aunque apagues la pantalla o cambies de app, con una notificación para pausar, cambiar de canción o regresar la música al celular. Los botones del widget y de tus audífonos también le mandan la orden a la tele.",
                "Teles Roku (HKPRO, Hisense, TCL…): también aparecen y la música se abre en su reproductor «Play on Roku».",
                "El temporizador para dormir funciona en cualquier aparato: le baja el volumen poco a poco a la tele o bocina, la pausa al final y la deja lista con tu volumen.",
                "Alexa y bocinas Bluetooth: un botón te lleva directo a conectarlas. Por Bluetooth funcionan el ecualizador, los efectos y todo lo demás.",
                "Seguridad: solo los aparatos de tu Wi-Fi pueden pedir la música, con una llave secreta para cada canción, y todo se apaga al regresar la música al celular.",
            ),
        ),
        Version(
            9, "8", "Cocoteando ATM", "24 de diciembre de 2026",
            listOf(
                "Nuevo nombre y nuevo logo: Cocoteando ATM, con Jubi y los cocos H y G de fiesta. Entrada animada al abrir.",
                "Ambiente vivo: los colores de toda la app cambian solos con la hora (rosa en la mañana, atardecer en la tarde, morado neón en la noche). Sin internet: solo con el reloj de tu celular. También «Según el sol» de tu ciudad o un solo tema todo el día.",
                "29 ambientes en 5 grupos (Fiesteros, Suavecitos, Con carácter, Mexicanísimos y Clásicos) y tus propios temas con la rueda de color o con «Sorpréndeme».",
                "Neón en las carpetas: uno o varios colores que giran, con grosor, resplandor y movimiento a tu gusto.",
                "Recuadros vivos para tu pantalla de inicio (chico, mediano y grande) con los colores de la hora, la portada, la letra que se canta, controles, karaoke y tus carpetas.",
                "Karaoke calidad estudio con un modelo de inteligencia artificial mucho más fino: voz y música separadas limpias, sin sonido «encerrado». Opción de calidad máxima.",
                "Sonido profesional: el ecualizador ahora da exactamente lo que marcan las barras, sin bajar el volumen y sin distorsión (limitador que ve los picos antes de que lleguen). Graves con más cuerpo, Espacio real y botón «Comparar» para oír el original.",
                "Temporizador para dormir: el volumen baja parejito de principio a fin del tiempo que elegiste, y la luna muestra la cuenta regresiva.",
                "Letra de lujo: contorno, grosor, sombra, brillo, intensidad, cualquier color con la rueda, la fuente «Fiesta» y dos animaciones nuevas: Brinco y Arcoíris.",
                "Afinador de letra con IA: escucha la voz del cantante y pega cada línea y cada palabra justo cuando se canta. Si una letra viene sin tiempos, la sincroniza sola.",
                "Letras para todas: buscador mucho más listo (artista principal, sin «feat», sin acentos ni apóstrofos), una segunda fuente y «Buscar con otro nombre».",
                "Acomodo inteligente: Jubi arma solo carpetas de tus artistas (de 2 canciones para arriba) y de tus géneros (banda, norteño, corridos, sierreño, salsa, bachata, reggaetón, rock…), y «Por acomodar» con lo nuevo. Una canción puede estar en varias carpetas sin ocupar el doble.",
                "Mezclas para tu vida: Jubi escucha el ritmo y la energía de cada canción (dentro de tu celular) y arma Pesas, Cardio, Para bailar y Tranquilas. Guárdalas como tus carpetas con un toque.",
                "Tú también mandas: en las mezclas y en las carpetas de artistas y géneros agregas o quitas canciones a mano, y Jubi respeta tus cambios aunque siga acomodando sola (puedes regresar las quitadas o dejarla como la arma Jubi).",
                "Crea tus propias mezclas con tus reglas: géneros, ritmo y energía con barras, ideas listas (Gimnasio de corridos, Salsa cardio, Fiesta total…) y vista en vivo de cuántas canciones entran.",
                "Canciones repetidas: al agregar, la app reconoce si ya tienes la misma grabación aunque se llame distinto. Las comparas escuchándolas y eliges cuál dejar. También revisa tu biblioteca.",
                "Efectos que laten exacto con el bombo y la tarola (sincronizados con tu bocina o tu Bluetooth). Nuevos: Concierto, Onda de choque y Fiesta de confeti.",
                "Menú del reproductor nuevo: mosaicos con el estado de cada cosa en vivo.",
            ),
        ),
        Version(
            8, "7", "Karaoke con inteligencia artificial", "23 de diciembre de 2026",
            listOf(
                "Karaoke de verdad: tu celular separa la voz del cantante de los instrumentos con inteligencia artificial, sin internet y sin mandar tu música a ningún lado.",
                "Dos barras tipo consola de sonido: «Voz del cantante» y «Música», cada una de 0 a 150 %. Bájale la voz para cantar tú, o quita la música para oír solo la voz.",
                "Mezclas de un toque: Karaoke, Con guía (la voz muy bajita para no perderte), Original, Voz al frente, Solo voz y Solo música.",
                "Los cambios se oyen al instante, mientras suena la canción, sin cortes.",
                "Se prepara una sola vez por canción (más o menos medio minuto) con un anillo que te dice cuánto lleva; después queda lista para siempre.",
                "«Preparar mis 10 más escuchadas» de una vez, una tras otra mientras usas la app.",
                "Botón de micrófono en el reproductor y en Ajustes cuánto espacio ocupa el karaoke, con opción de borrarlo.",
                "Las letras sincronizadas, el ecualizador y los efectos siguen funcionando igual con el karaoke.",
            ),
        ),
        Version(
            7, "6", "Tu mundo y máxima seguridad", "23 de diciembre de 2026",
            listOf(
                "Seguridad: el código va revuelto y encogido (quien abra el instalable no puede leerlo ni copiarlo fácil).",
                "Seguridad: al abrir, la app revisa que siga firmada con tu llave; si alguien la modifica y la vuelve a firmar, no abre y avisa.",
                "Seguridad: internet solo cifrado (HTTPS) y solo con certificados del sistema; nadie puede espiar con certificados falsos.",
                "Seguridad: los datos internos no salen en respaldos, no se deja espiar con depuradores y solo acepta archivos compartidos con permiso.",
                "Sigue sin pedir permisos de más: nada de contactos, fotos, micrófono ni ubicación.",
                "«Tu Resumen» por semana, mes, año o desde siempre: tiempo total, tus 10 canciones y 5 artistas con barras, tu obsesión (la que más repetiste en un día), comparaciones divertidas, tu reloj de 24 horas con tu personalidad musical, tu día más musical, calendario de 12 semanas, rachas, la canción de cada mes, la que redescubriste y la que casi nunca terminas.",
                "«Ver mi historia»: tu resumen en historias a pantalla completa, con tu canción número 1 sonando desde la mitad y los efectos de fondo.",
                "Compartir tu resumen como imagen por WhatsApp.",
                "Buscar por un pedazo de la letra: escribe lo que traes en la cabeza y la app encuentra la canción y empieza justo en esa parte.",
                "Cola de reproducción: «Reproducir a continuación», «Agregar a la cola», y en el reproductor ⋮ › Lo que sigue para subir, bajar, quitar o saltar.",
                "«Para ti en la red»: ideas según lo que más escuchas (lo más nuevo de tus artistas, en vivo, artistas parecidos, versiones). Se abren en YouTube con Brave, y antes te avisa si estás en Wi-Fi o gastando tus datos.",
                "Botón de buscar en Inicio y la tarjeta de «Tu Resumen».",
                "Arreglo: las portadas de Favoritas y las carpetas automáticas ya no se pierden después de escuchar música.",
            ),
        ),
        Version(
            6, "5", "Sonido pro y temporizador completo", "23 de diciembre de 2026",
            listOf(
                "Ecualizador de 10 bandas que se mueve con el dedo, con el sonido en vivo detrás y curva suave.",
                "15 ecualizaciones listas: Banda sinaloense, Norteño, Corridos tumbados, Mariachi, Baladas, Urbano, Pop, Rock, Electrónica, Voz clara, Graves potentes, De noche, Audífonos y Bocina del celular. Y puedes guardar las tuyas («Mi sonido»).",
                "Refuerzo de graves y Espacio (sonido más amplio), sin distorsión: la app protege para que nunca truene.",
                "Volumen parejo: las canciones muy bajitas o muy fuertes suenan al mismo nivel.",
                "Transición suave entre canciones (3 a 12 segundos).",
                "Botón directo a los efectos de tu Samsung (Dolby Atmos, Adapt Sound).",
                "Temporizador completo: 3, 10, 15, 30, 45, 50 o 60 minutos, a tu medida (minutos y segundos hasta 60:00) o al terminar de 1 a 10 canciones.",
                "Bajada de volumen suave: eliges cuándo empieza, hasta qué volumen llega y qué pasa al final (pausar, pausar y cerrar, o seguir bajito). Te dice a qué hora se apaga y puedes sumar 5 minutos.",
                "Las ondas de los efectos ahora reflejan el sonido ya ecualizado.",
            ),
        ),
        Version(
            5, "4", "Letra de lujo y traductor", "23 de diciembre de 2026",
            listOf(
                "Karaoke de verdad: el color llena la línea letra por letra al ritmo de la voz (Relleno), palabra por palabra con brillo (Palabra) o toda de una vez (Línea).",
                "Si la letra trae tiempos de cada palabra (LRC mejorado), se usan exactos; si no, la app los calcula sola.",
                "Estilos de letra: 4 tipografías (Moderna, Suave, Clásica y A mano), color de la línea que se canta, qué tan visibles son las demás líneas y acomodo al centro o a la izquierda.",
                "Traductor dentro del celular: detecta el idioma de la canción y la traduce al español, gratis y sin anuncios. Después de bajar cada idioma una vez, funciona sin internet.",
                "4 formas de ver la traducción: original y abajo traducida, traducida y abajo original, solo traducida o solo original. También en los subtítulos.",
                "Medidor «¿La letra va desfasada?» con explicación ⓘ, pasos de una décima y de medio segundo, y botón para regresarla a su lugar original.",
                "«Toca al ritmo» rehecho: tutorial animado, modo palabra por palabra, velocidad lenta para practicar, cuenta regresiva 3-2-1, revisión escuchándola y corrección fina antes de guardar.",
                "Todo lo de la letra junto en el menú ⋮ › Letra: tamaño, estilo, traducción y tiempos.",
            ),
        ),
        Version(
            4, "3", "Efectos de obra de arte y carpetas vivas", "23 de diciembre de 2026",
            listOf(
                "9 efectos nuevos que escuchan la canción de verdad: Agua (cada golpe del bajo cae como gota y abre anillos con reflejos), Aurora, Seda, Halo, Polvo de estrellas, Lava, Cristal, Eclipse y Nebulosa.",
                "Cada efecto se ve moviéndose en su propia tarjeta antes de elegirlo.",
                "Intensidad visual de 10 % a 100 % y colores del efecto: tu color, dúo o arcoíris.",
                "Resaltar la línea que se canta: sombra suave, cápsula de cristal o resplandor de tu color, con su fuerza ajustable. También en los subtítulos.",
                "La línea que se canta queda siempre en medio: arriba la que ya pasó y abajo la que sigue.",
                "«Video y letra» de pie llega hasta 90 % de video; con poco espacio la letra cambia sola a 3 líneas que caben siempre, y los controles se acomodan sobre el video para no taparlas.",
                "«Solo video» y «Con subtítulo»: tamaño del video desde ajustado hasta 100 % de la pantalla, de pie y acostado.",
                "Luz ambiental rehecha: lo negro alrededor del video se ilumina de verdad con sus colores, con intensidad de 0 a 100 % y vista previa.",
                "Candado nuevo: mantén presionado 2.5 segundos y un anillo se llena para que sepas cuánto falta.",
                "El aviso del zoom se esconde solo a los 2.5 segundos.",
                "Velocidad de reproducción de 0.1× a 4× con botones − y +, atajos y tono natural o de disco.",
                "Portadas vivas: cualquier carpeta (también Favoritas y las automáticas) puede llevar una foto o un video de hasta 8 segundos, de tu galería o de tus videos musicales.",
                "Editor de portada: pellizca, arrastra, «Llenar» o «Completa», y elige el momento exacto del video en una tira de cuadros.",
            ),
        ),
        Version(
            3, "2", "Rediseño de lujo y escenas", "23 de diciembre de 2026",
            listOf(
                "Nuevo diseño: negro profundo, cristal, tipografías modernas (Outfit y Manrope) y color de acento a tu gusto con rueda de color.",
                "Escenas del reproductor: Solo video, Con subtítulo, Video y letra, y Solo letra; una elección para el celular de pie y otra acostado.",
                "«Video y letra»: tú decides el espacio del video (de 40 % a 75 %; atajos 50/50, 60/40 y 70/30) y de qué lado va la letra.",
                "En pantalla dividida los controles viven solo sobre el video: la letra queda libre.",
                "La letra se ajusta sola al espacio; solo el texto responde al toque y tocar a los lados muestra los controles.",
                "«Solo letra» con el video borroso moviéndose de fondo.",
                "Efectos que reaccionan al sonido real: Aura, Ondas o Barras (sin micrófono ni permisos).",
                "Luz ambiental: las franjas negras toman en vivo los colores del video.",
                "Pellizca el video con dos dedos para acercarlo a tu medida.",
                "Gestos: desliza en la derecha para el volumen y en la izquierda para el brillo.",
                "Candado: bloquea los toques mientras ves un video (mantén presionado para quitarlo).",
                "Ventana flotante: el video sigue en una ventanita si sales de la app.",
                "Doble toque configurable de 1 a 60 segundos.",
                "Controles desde 50 % de tamaño; letra de la app desde 80 % y de las canciones desde 50 %; deslizadores nuevos.",
                "Internet claro: Nunca, Solo Wi-Fi o Wi-Fi y datos.",
                "Color propio para cada carpeta, también Favoritas y las automáticas, con rueda de color.",
                "«Las que más escucho»: ranking numerado con el tiempo real escuchado (horas, minutos y segundos).",
                "La canción que suena se resalta en un recuadro de cristal con barritas al ritmo.",
                "Arreglos: video que se cortaba o se encimaba con la letra, subtítulos encimados y paneles que chocaban en horizontal.",
            ),
        ),
        Version(
            2, "1.1", "Reproductor a tu medida", "23 de diciembre de 2026",
            listOf(
                "Pantalla completa de verdad, en vertical y en horizontal (sin barra de la hora ni botones de Android).",
                "Los controles se esconden solos (de 1 a 10 segundos, o nunca) y vuelven con un toque o con la flechita.",
                "Normal, Con letra y Karaoke ahora viven en el panel que aparece al tocar: la pantalla se ve limpia.",
                "La letra donde tú quieras: debajo, encima como subtítulo, a la izquierda, a la derecha o sola en toda la pantalla.",
                "En horizontal puedes dividir la pantalla 50/50, 60/40 o 40/60, y la app recuerda tu elección.",
                "Botón para girar la pantalla aunque tengas apagado el giro automático.",
                "Videos: «Completo» (se ve todo) o «Llenar pantalla» (sin franjas negras).",
                "Doble toque a la izquierda o a la derecha del video para regresar o adelantar 10 segundos.",
                "Tamaño de los controles de 70 % a 130 %, con vista previa.",
                "Botones nuevos más finos, con brillo dorado y efecto de presionado; barra de avance nueva con burbuja de tiempo.",
                "Toca el tiempo para ver cuánto falta en lugar de cuánto dura.",
                "Vibración por tipo de botón: apagada, suave, normal o fuerte.",
                "Nueva sección de Novedades y este aviso de «Qué hay de nuevo».",
                "Arreglo: textos de botones que se partían en dos renglones.",
            ),
        ),
        Version(
            1, "1.0", "Fase 1: tu rocola personal", "22 de diciembre de 2026",
            listOf(
                "Reproductor de MP3 y video MP4, con la pantalla apagada y controles en la pantalla de bloqueo.",
                "Agregar canciones con el botón o con «Compartir → Jubi Música».",
                "Carpetas con colores, dibujos y foto propia, más carpetas automáticas.",
                "Letra sincronizada que avanza sola; tocar un renglón lleva la canción a ese punto.",
                "«Toca al ritmo» para sincronizar letras a mano.",
                "Temporizador para dormir, modo sin datos y letra grande ajustable.",
                "Tu música vive en una carpeta tuya: si cambias de celular, todo regresa.",
            ),
        ),
    )
    val actual get() = lista.first()
}

@Composable
fun PantallaNovedades(vm: AppViewModel) {
    LazyColumn(
        Modifier.fillMaxSize().background(Jc.Fondo).statusBarsPadding().navigationBarsPadding(),
        contentPadding = PaddingValues(bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.regresar() }, modifier = Modifier.size(58.dp)) {
                    Icon(Icons.Rounded.ArrowBack, "Regresar", tint = Jc.Texto, modifier = Modifier.size(32.dp))
                }
                Text("Novedades", style = MaterialTheme.typography.headlineMedium, color = Jc.Oro)
            }
        }
        items(Versiones.lista, key = { it.numero }) { v -> TarjetaVersion(v, v == Versiones.actual) }
    }
}

@Composable
private fun TarjetaVersion(v: Version, esActual: Boolean) {
    val forma = RoundedCornerShape(24.dp)
    Column(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(forma)
            .background(Brush.verticalGradient(listOf(Jc.Tarjeta2, Jc.Tarjeta)))
            .then(if (esActual) Modifier.border(1.5.dp, BordeOro, forma) else Modifier)
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.clip(RoundedCornerShape(12.dp)).background(if (esActual) Jc.Dorado else Brush.linearGradient(listOf(Jc.Tarjeta2, Jc.Tarjeta2)))
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            ) { Text("v${v.nombre}", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = if (esActual) Jc.sobre(Jc.Oro) else Jc.Oro) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(v.titulo, fontWeight = FontWeight.Bold, fontSize = 19.sp, color = Jc.Texto)
                Text(v.fecha + if (esActual) " · la que tienes" else "", fontSize = 14.sp, color = Jc.TextoSuave)
            }
        }
        Spacer(Modifier.height(12.dp))
        v.cambios.forEach { ListaPunto(it) }
    }
}

@Composable
private fun ListaPunto(t: String) {
    Row(Modifier.padding(vertical = 4.dp)) {
        Box(Modifier.padding(top = 9.dp).size(7.dp).clip(CircleShape).background(Jc.Oro))
        Spacer(Modifier.width(10.dp))
        Text(t, fontSize = 16.sp, lineHeight = 23.sp, color = Jc.Texto)
    }
}

/** Aviso la primera vez que se abre una versión nueva. */
@Composable
fun DialogoQueHayDeNuevo(alCerrar: () -> Unit, alVerTodo: () -> Unit) {
    val v = Versiones.actual
    AlertDialog(
        onDismissRequest = alCerrar,
        containerColor = Jc.Fondo2,
        icon = { Icon(Icons.Rounded.AutoAwesome, null, tint = Jc.Oro, modifier = Modifier.size(38.dp)) },
        title = {
            Text("¿Qué hay de nuevo en la v${v.nombre}?", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Jc.Oro, textAlign = TextAlign.Center)
        },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                Text(v.titulo, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Jc.OroClaro)
                Spacer(Modifier.height(8.dp))
                v.cambios.forEach { ListaPunto(it) }
            }
        },
        confirmButton = { TextButton(onClick = alCerrar) { Text("¡Entendido!", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Jc.Oro) } },
        dismissButton = { TextButton(onClick = alVerTodo) { Text("Ver historial", fontSize = 17.sp, color = Jc.TextoSuave) } },
    )
}
