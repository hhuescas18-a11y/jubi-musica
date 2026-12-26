package com.vidayretiroconh.jubimusica

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import com.vidayretiroconh.jubimusica.data.Ambiente
import com.vidayretiroconh.jubimusica.data.Paleta
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.app.PictureInPictureParams
import android.content.res.Configuration
import android.util.Rational
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.lifecycle.ViewModelProvider
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.vidayretiroconh.jubimusica.playback.PlaybackService
import com.vidayretiroconh.jubimusica.ui.AppViewModel
import com.vidayretiroconh.jubimusica.ui.Pantalla
import com.vidayretiroconh.jubimusica.ui.components.Haptica
import com.vidayretiroconh.jubimusica.ui.components.LocalVibrar
import com.vidayretiroconh.jubimusica.ui.components.MiniReproductor
import com.vidayretiroconh.jubimusica.ui.components.Toque
import com.vidayretiroconh.jubimusica.ui.screens.DialogoQueHayDeNuevo
import com.vidayretiroconh.jubimusica.ui.screens.PantallaNovedades
import com.vidayretiroconh.jubimusica.ui.screens.Versiones
import com.vidayretiroconh.jubimusica.ui.screens.PantallaAjustes
import com.vidayretiroconh.jubimusica.ui.screens.PantallaBienvenida
import com.vidayretiroconh.jubimusica.ui.screens.PantallaCarpeta
import com.vidayretiroconh.jubimusica.ui.screens.PantallaInicio
import com.vidayretiroconh.jubimusica.ui.screens.PantallaReproductor
import com.vidayretiroconh.jubimusica.ui.screens.PantallaSincronizar
import com.vidayretiroconh.jubimusica.ui.screens.PantallaPortada
import com.vidayretiroconh.jubimusica.ui.screens.PantallaResumen
import com.vidayretiroconh.jubimusica.ui.screens.PantallaBuscar
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import com.vidayretiroconh.jubimusica.ui.theme.TemaJubi

class MainActivity : ComponentActivity() {
    private lateinit var vm: AppViewModel
    private var controlador: ListenableFuture<MediaController>? = null
    /** true mientras el video está en la ventana flotante (picture-in-picture). */
    private val enVentana = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        // ── Seguridad: copia modificada o alguien espiando con un depurador ──
        if (Seguridad.espiando()) { super.onCreate(savedInstanceState); finishAndRemoveTask(); return }
        if (!Seguridad.esOficial(this)) {
            super.onCreate(savedInstanceState)
            setContent { CopiaNoOficial() }
            return
        }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        vm = ViewModelProvider(this)[AppViewModel::class.java]
        if (savedInstanceState == null) recibir(intent)
        // solo en el armado de prueba del celular virtual (en tu app no existe: R8 lo quita)
        if (BuildConfig.AUTOPRUEBA && savedInstanceState == null && intent?.getBooleanExtra("autoprueba", false) == true) {
            vm.viewModelScope.launch { runCatching { AutoPrueba.correr(applicationContext, vm) }.onFailure { android.util.Log.e("JUBI_AUTOPRUEBA", "ERROR general", it) } }
        }
        // El color de acento se aplica antes de dibujar y cada vez que cambia
        Jc.ponerAcento(Color(vm.ajustes.value.acento))
        Jc.ponerPaleta(Ambiente.ahora(vm.ajustes.value))
        Jc.ponerAjustesAmbiente(vm.ajustes.value)
        lifecycleScope.launch {
            vm.ajustes.collect {
                Jc.ponerAcento(Color(it.acento))
                animarAmbiente(Ambiente.ahora(it))
                Jc.ponerAjustesAmbiente(it)
            }
        }
        // Ambiente vivo: revisa la hora cada 20 segundos (solo con el reloj del celular, sin datos)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    val a = vm.ajustes.value
                    animarAmbiente(Ambiente.ahora(a))
                    Jc.ponerAjustesAmbiente(a)
                    delay(20_000)
                }
            }
        }
        // el temporizador pidió «pausar y cerrar la app»
        lifecycleScope.launch { vm.cerrarApp.collect { if (it) { vm.cierreAtendido(); finishAndRemoveTask() } } }
        // la entrada animada sale solo al abrir la app desde cero (no al girar el celular ni en la prueba automática)
        arranque.value = savedInstanceState == null && !BuildConfig.AUTOPRUEBA && vm.ajustes.value.bienvenidaHecha && !vieneDeWidget
        setContent {
            val a by vm.ajustes.collectAsState()
            val ctx = this
            val nivel = a.vibracion
            val vibrar: (Toque) -> Unit = remember(nivel) { { t: Toque -> Haptica.vibrar(ctx, nivel, t) } }
            TemaJubi(a.escalaLetra) {
                val presion = androidx.compose.material3.ripple()
                val indicacion = remember(vibrar) { com.vidayretiroconh.jubimusica.ui.components.IndicacionConVibra(presion, vibrar) }
                CompositionLocalProvider(LocalVibrar provides vibrar, androidx.compose.foundation.LocalIndication provides indicacion) {
                    if (enVentana.value) VentanaFlotante() else Box(Modifier.fillMaxSize()) {
                        Raiz(vm)
                        if (arranque.value) com.vidayretiroconh.jubimusica.ui.components.PantallaArranque { arranque.value = false }
                    }
                }
            }
        }
    }

    private val arranque = androidx.compose.runtime.mutableStateOf(false)
    private var vieneDeWidget = false
    private var animacionAmbiente: kotlinx.coroutines.Job? = null

    /** Cambia de paleta con un fundido suave (no de golpe). */
    private fun animarAmbiente(destino: Paleta) {
        val desde = Jc.paletaReal
        if (desde == destino) return
        animacionAmbiente?.cancel()
        animacionAmbiente = lifecycleScope.launch {
            val pasos = 24
            for (i in 1..pasos) {
                val t = i / pasos.toFloat()
                Jc.ponerPaleta(Ambiente.mezclar(desde, destino, t * t * (3 - 2 * t)))
                delay(28)
            }
            Jc.ponerPaleta(destino)
        }
    }

    /** Mientras suena en la tele, los botones de volumen del celular le suben o bajan a la tele. */
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        val k = event.keyCode
        if (com.vidayretiroconh.jubimusica.playback.Transmision.activa &&
            (k == android.view.KeyEvent.KEYCODE_VOLUME_UP || k == android.view.KeyEvent.KEYCODE_VOLUME_DOWN)
        ) {
            if (event.action == android.view.KeyEvent.ACTION_DOWN) {
                com.vidayretiroconh.jubimusica.playback.Transmision.subirVolumen(if (k == android.view.KeyEvent.KEYCODE_VOLUME_UP) .05f else -.05f)
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (::vm.isInitialized) recibir(intent)
    }

    override fun onStart() {
        super.onStart()
        if (!::vm.isInitialized) return
        // Conectarse al servicio mantiene viva la música en segundo plano y en la pantalla de bloqueo
        if (controlador == null) {
            controlador = MediaController.Builder(
                this, SessionToken(this, ComponentName(this, PlaybackService::class.java)),
            ).buildAsync()
        }
    }

    /** Al salir de la app con un video sonando, sigue en una ventanita flotante. */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (::vm.isInitialized && vm.debeFlotar() && packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
            runCatching {
                enterPictureInPictureMode(PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build())
            }
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        enVentana.value = isInPictureInPictureMode
    }

    override fun onDestroy() {
        controlador?.let { MediaController.releaseFuture(it) }
        controlador = null
        super.onDestroy()
    }

    /** Canciones que llegan con "Compartir" o "Abrir con" desde otra app. */
    private fun recibir(i: Intent?) {
        if (i == null) return
        // desde el widget: abrir el reproductor, el karaoke o una carpeta
        i.getStringExtra(com.vidayretiroconh.jubimusica.widget.Widgets.EXTRA_DESTINO)?.let { d ->
            i.removeExtra(com.vidayretiroconh.jubimusica.widget.Widgets.EXTRA_DESTINO)
            arranque.value = false
            vieneDeWidget = true
            vm.abrirDesdeWidget(d)
        }
        val uris: List<Uri> = when (i.action) {
            Intent.ACTION_SEND -> listOfNotNull(IntentCompat.getParcelableExtra(i, Intent.EXTRA_STREAM, Uri::class.java))
            Intent.ACTION_SEND_MULTIPLE -> IntentCompat.getParcelableArrayListExtra(i, Intent.EXTRA_STREAM, Uri::class.java) ?: emptyList()
            Intent.ACTION_VIEW -> listOfNotNull(i.data)
            else -> emptyList()
        }.filter { it.scheme == "content" } // seguridad: solo archivos compartidos con permiso, nunca rutas directas
        if (uris.isNotEmpty()) {
            vm.agregar(uris)
            i.action = Intent.ACTION_MAIN // para no agregarlas dos veces
        }
    }
}

/** Lo único que se ve en la ventana flotante: el video. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun VentanaFlotante() {
    androidx.compose.ui.viewinterop.AndroidView(
        modifier = Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black),
        factory = { ctx ->
            (android.view.LayoutInflater.from(ctx).inflate(R.layout.video_jubi, null) as androidx.media3.ui.PlayerView).apply {
                player = com.vidayretiroconh.jubimusica.playback.Reproductor.obtener(ctx)
            }
        },
        onRelease = { it.player = null },
    )
}

@Composable
internal fun Raiz(vm: AppViewModel) {
    val pantalla = vm.pila.lastOrNull() ?: Pantalla.Inicio
    val repro by vm.repro.collectAsState()
    val mensaje by vm.mensaje.collectAsState()
    val avisos = remember { SnackbarHostState() }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val ajustes by vm.ajustes.collectAsState()

    BackHandler(enabled = vm.pila.size > 1) { vm.regresar() }

    // Permiso de notificaciones (Android 13+) para ver los controles en la pantalla de bloqueo
    var pedido by rememberSaveable { mutableStateOf(false) }
    val permiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(pantalla) {
        if (!pedido && pantalla == Pantalla.Inicio && Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            pedido = true
            permiso.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(mensaje) {
        val m = mensaje ?: return@LaunchedEffect
        avisos.currentSnackbarData?.dismiss()
        avisos.showSnackbar(m)
        vm.avisoVisto()
    }

    val conMini = repro.cancion != null && (pantalla == Pantalla.Inicio || pantalla is Pantalla.VerCarpeta)
    val espacio = if (conMini) 110 else 0

    Box(Modifier.fillMaxSize().background(Jc.Fondo)) {
        AnimatedContent(
            targetState = pantalla,
            transitionSpec = {
                if (targetState == Pantalla.Reproduciendo) {
                    (slideInVertically { it / 3 } + fadeIn()) togetherWith fadeOut()
                } else fadeIn() togetherWith fadeOut()
            },
            label = "pantallas",
        ) { p ->
            when (p) {
                Pantalla.Bienvenida -> PantallaBienvenida(vm)
                Pantalla.Inicio -> Box(Modifier.fillMaxSize().background(Jc.FondoBrillo).statusBarsPadding()) { PantallaInicio(vm, espacio) }
                is Pantalla.VerCarpeta -> PantallaCarpeta(vm, p.id, espacio)
                Pantalla.Reproduciendo -> PantallaReproductor(vm)
                is Pantalla.Sincronizar -> PantallaSincronizar(vm, p.cancionId)
                Pantalla.Ajustes -> PantallaAjustes(vm)
                Pantalla.Novedades -> PantallaNovedades(vm)
                is Pantalla.EditarPortada -> PantallaPortada(vm, p.carpetaId, p.uri, p.esVideo)
                Pantalla.Resumen -> PantallaResumen(vm)
                Pantalla.Buscar -> PantallaBuscar(vm)
                Pantalla.Ambiente -> com.vidayretiroconh.jubimusica.ui.screens.PantallaAmbiente(vm)
                Pantalla.Fiesta -> com.vidayretiroconh.jubimusica.ui.screens.PantallaFiesta(vm)
            }
        }
        if (conMini) com.vidayretiroconh.jubimusica.ui.components.MiniReproductorSiHaceFalta(vm, pantalla == Pantalla.Inicio, Modifier.align(Alignment.BottomCenter))
        // «Qué hay de nuevo»: una sola vez por versión, ya con la app configurada
        if (ajustes.bienvenidaHecha && pantalla == Pantalla.Inicio && ajustes.ultimaVersionVista < Versiones.actual.numero) {
            DialogoQueHayDeNuevo(
                alCerrar = { vm.cambiarAjustes { it.copy(ultimaVersionVista = Versiones.actual.numero) } },
                alVerTodo = {
                    vm.cambiarAjustes { it.copy(ultimaVersionVista = Versiones.actual.numero) }
                    vm.ir(Pantalla.Novedades)
                },
            )
        }
        // canciones repetidas: comparar y decidir
        if (ajustes.bienvenidaHecha) com.vidayretiroconh.jubimusica.ui.screens.VentanasRepetidas(vm)
        SnackbarHost(avisos, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(12.dp)) { datos ->
            Snackbar(
                containerColor = Jc.Tarjeta2, contentColor = Jc.Texto,
                shape = RoundedCornerShape(18.dp),
            ) { Text(datos.visuals.message, fontSize = 18.sp, fontWeight = FontWeight.SemiBold) }
        }
    }
}

/** Si alguien modificó la app y la volvió a firmar, no abre la música: avisa y nada más. */
@androidx.compose.runtime.Composable
private fun CopiaNoOficial() {
    androidx.compose.foundation.layout.Box(
        androidx.compose.ui.Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF0C0B0A)).padding(32.dp),
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
        androidx.compose.material3.Text(
            "🔒 Esta copia de Cocoteando ATM fue modificada por alguien más y no es la oficial.\n\nPor tu seguridad no se abrirá. Instala la versión original.",
            color = androidx.compose.ui.graphics.Color.White, fontSize = 20.sp, lineHeight = 28.sp,
        )
    }
}
