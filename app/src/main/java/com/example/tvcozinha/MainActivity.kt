package com.example.tvcozinha

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.media.AudioManager
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.tv.material3.Text

private class TargetApp(
    val label: String,
    val launchIntent: Intent,
    val icon: Drawable,
)

private class AppSpec(
    val knownPackages: List<String>,
    val labelKeywords: List<String>,
)

private val CAMERA_SPEC = AppSpec(
    knownPackages = listOf("com.xiaomi.smarthome", "com.xiaomi.smarthome.tv.global4"),
    labelKeywords = listOf("xiaomi home", "mi home", "xiaomi"),
)

private val TV_SPEC = AppSpec(
    knownPackages = listOf("com.vodafone.vtv.atv.pt"),
    labelKeywords = listOf("vodafone tv", "vodafone"),
)

private const val CAMERA_VOLUME = 0
private const val TV_VOLUME = 23

private enum class Screen { MENU, ALL_APPS }

private val MENU_ALLOWED_KEYS = setOf(
    KeyEvent.KEYCODE_DPAD_UP,
    KeyEvent.KEYCODE_DPAD_DOWN,
    KeyEvent.KEYCODE_DPAD_LEFT,
    KeyEvent.KEYCODE_DPAD_RIGHT,
    KeyEvent.KEYCODE_DPAD_CENTER,
    KeyEvent.KEYCODE_ENTER,
    KeyEvent.KEYCODE_NUMPAD_ENTER,
    KeyEvent.KEYCODE_0, KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_2,
    KeyEvent.KEYCODE_NUMPAD_0, KeyEvent.KEYCODE_NUMPAD_1, KeyEvent.KEYCODE_NUMPAD_2,
    KeyEvent.KEYCODE_POWER,
    KeyEvent.KEYCODE_TV_POWER,
    KeyEvent.KEYCODE_SLEEP,
    KeyEvent.KEYCODE_SOFT_SLEEP,
    KeyEvent.KEYCODE_WAKEUP,
)

private val DPAD_KEYS = setOf(Key.DirectionLeft, Key.DirectionRight, Key.DirectionUp, Key.DirectionDown)

class MainActivity : ComponentActivity() {

    private var cameraApp by mutableStateOf<TargetApp?>(null)
    private var tvApp by mutableStateOf<TargetApp?>(null)
    private var allApps by mutableStateOf<List<TargetApp>>(emptyList())
    private var screen by mutableStateOf(Screen.MENU)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            BackHandler(enabled = screen == Screen.ALL_APPS) { screen = Screen.MENU }
            when (screen) {
                Screen.MENU -> MenuScreen(
                    camera = cameraApp,
                    tv = tvApp,
                    onOpenCamera = { openCamera() },
                    onOpenTv = { openTv() },
                )
                Screen.ALL_APPS -> AllAppsScreen(
                    apps = allApps,
                    settingsIcon = settingsApp()?.icon,
                    onOpen = { startActivity(it.launchIntent) },
                    onOpenSettings = { openSettings() },
                    onBack = { screen = Screen.MENU },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        cameraApp = findApp(CAMERA_SPEC)
        tvApp = findApp(TV_SPEC)
        allApps = listAllApps()
    }

    /**
     * Chamado quando se carrega na casa. Se já estávamos no ecrã (a ver o menu ou a lista),
     * volta ao menu principal. Se vimos de outra app, mantém o ecrã onde estávamos.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            screen = Screen.MENU
        }
    }

    /** No menu dos avós, ignora todas as teclas do comando excepto as permitidas. */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (screen == Screen.MENU && event.keyCode !in MENU_ALLOWED_KEYS) return true
        return super.dispatchKeyEvent(event)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_NUMPAD_1 -> if (screen == Screen.MENU) {
                openCamera(); return true
            }
            KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_NUMPAD_2 -> if (screen == Screen.MENU) {
                openTv(); return true
            }
            KeyEvent.KEYCODE_0, KeyEvent.KEYCODE_NUMPAD_0 -> {
                screen = if (screen == Screen.MENU) Screen.ALL_APPS else Screen.MENU
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun openCamera() {
        if (cameraApp != null) {
            AutoOpen.arm()
            setVolume(CAMERA_VOLUME)
        }
        open(cameraApp, "Câmara")
    }

    private fun openTv() {
        if (tvApp != null) setVolume(TV_VOLUME)
        open(tvApp, "Televisão")
    }

    private fun setVolume(level: Int) {
        val audio = getSystemService(AudioManager::class.java)
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val min = audio.getStreamMinVolume(AudioManager.STREAM_MUSIC)
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, level.coerceIn(min, max), 0)
    }

    private fun open(app: TargetApp?, name: String) {
        if (app == null) {
            Toast.makeText(this, "A aplicação de $name não está instalada", Toast.LENGTH_LONG).show()
            return
        }
        startActivity(app.launchIntent)
    }

    private fun openSettings() {
        startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun settingsApp(): TargetApp? {
        val intent = Intent(Settings.ACTION_SETTINGS)
        val info = packageManager.resolveActivity(intent, 0) ?: return null
        return TargetApp("Definições", intent, info.loadIcon(packageManager))
    }

    private fun settingsPackage(): String? =
        packageManager.resolveActivity(Intent(Settings.ACTION_SETTINGS), 0)?.activityInfo?.packageName

    private fun launchableActivities() =
        listOf(Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER)
            .flatMap { category ->
                packageManager.queryIntentActivities(
                    Intent(Intent.ACTION_MAIN).addCategory(category),
                    PackageManager.MATCH_ALL,
                )
            }
            .filter { it.activityInfo.packageName != packageName }

    private fun toTargetApp(info: android.content.pm.ResolveInfo): TargetApp {
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setClassName(info.activityInfo.packageName, info.activityInfo.name)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return TargetApp(info.loadLabel(packageManager).toString(), intent, info.loadIcon(packageManager))
    }

    private fun listAllApps(): List<TargetApp> =
        launchableActivities()
            .filter { it.activityInfo.packageName != settingsPackage() }
            .distinctBy { it.activityInfo.packageName }
            .map(::toTargetApp)
            .sortedBy { it.label.lowercase() }

    private fun findApp(spec: AppSpec): TargetApp? {
        val candidates = launchableActivities()
        val match =
            candidates.firstOrNull { it.activityInfo.packageName in spec.knownPackages }
                ?: spec.labelKeywords.firstNotNullOfOrNull { keyword ->
                    candidates.firstOrNull {
                        it.loadLabel(packageManager).toString().contains(keyword, ignoreCase = true)
                    }
                }
                ?: return null
        return toTargetApp(match)
    }
}

@Composable
private fun MenuScreen(
    camera: TargetApp?,
    tv: TargetApp?,
    onOpenCamera: () -> Unit,
    onOpenTv: () -> Unit,
) {
    val firstTile = remember { FocusRequester() }
    LaunchedEffect(Unit) { firstTile.requestFocus() }
    // A borda só aparece depois de carregar numa seta do comando.
    var showFocus by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D1B2A))
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key in DPAD_KEYS) {
                    showFocus = true
                }
                false
            }
            .padding(horizontal = 40.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(32.dp),
        ) {
            AppTile(
                number = 1,
                title = "CÂMARA",
                app = camera,
                color = Color(0xFF00AD8F),
                showFocus = showFocus,
                onClick = onOpenCamera,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(firstTile),
            )
            AppTile(
                number = 2,
                title = "TELEVISÃO",
                app = tv,
                color = Color(0xFFC62828),
                showFocus = showFocus,
                onClick = onOpenTv,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun AppTile(
    number: Int,
    title: String,
    app: TargetApp?,
    color: Color,
    showFocus: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var hasFocus by remember { mutableStateOf(false) }
    val focused = hasFocus && showFocus
    val shape = RoundedCornerShape(32.dp)

    Box(
        modifier = modifier
            .fillMaxSize()
            .onFocusChanged { hasFocus = it.isFocused }
            .border(
                width = if (focused) 10.dp else 3.dp,
                color = if (focused) Color.White else Color(0xFF3E5470),
                shape = shape,
            )
            .background(if (focused || !showFocus) color else color.copy(alpha = 0.55f), shape)
            .clickable(onClick = onClick)
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        ) {
            Box(
                modifier = Modifier
                    .size(130.dp)
                    .background(Color.White, RoundedCornerShape(28.dp))
                    .padding(12.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (app != null) {
                    Image(
                        bitmap = remember(app) { app.icon.toBitmap(256, 256).asImageBitmap() },
                        contentDescription = title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text("?", fontSize = 80.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                }
            }
            Text(
                text = title,
                color = Color.White,
                fontSize = 48.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .background(Color.White, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = number.toString(),
                        color = color,
                        fontSize = 48.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
                Text(
                    text = "Prima o $number\npara entrar",
                    color = Color.White,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
            if (app == null) {
                Text(
                    text = "Aplicação não encontrada",
                    color = Color(0xFFFFE0B2),
                    fontSize = 24.sp,
                )
            }
        }
    }
}

@Composable
private fun AllAppsScreen(
    apps: List<TargetApp>,
    settingsIcon: Drawable?,
    onOpen: (TargetApp) -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
) {
    val firstItem = remember { FocusRequester() }
    LaunchedEffect(Unit) { firstItem.requestFocus() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D1B2A))
            .padding(horizontal = 32.dp, vertical = 20.dp),
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                BackButton(onClick = onBack)
            }
            item {
                GridItem(
                    label = "DEFINIÇÕES",
                    icon = settingsIcon,
                    onClick = onOpenSettings,
                    modifier = Modifier.focusRequester(firstItem),
                )
            }
            items(apps, key = { it.launchIntent.component?.packageName ?: it.label }) { app ->
                GridItem(label = app.label, icon = app.icon, onClick = { onOpen(app) })
            }
        }
    }
}

@Composable
private fun BackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .border(
                width = if (focused) 6.dp else 2.dp,
                color = if (focused) Color.White else Color(0xFF3E5470),
                shape = shape,
            )
            .background(Color(0xFF00AD8F).copy(alpha = if (focused) 1f else 0.6f), shape)
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "VOLTAR AO MENU",
            color = Color.White,
            fontSize = 36.sp,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}

@Composable
private fun GridItem(
    label: String,
    icon: Drawable?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(20.dp)
    val base = Color(0xFF1B2D44)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .border(
                width = if (focused) 6.dp else 2.dp,
                color = if (focused) Color.White else Color(0xFF3E5470),
                shape = shape,
            )
            .background(if (focused) base.copy(alpha = 1f) else base.copy(alpha = 0.7f), shape)
            .clickable(onClick = onClick)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .background(Color.White, RoundedCornerShape(16.dp))
                .padding(6.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (icon != null) {
                Image(
                    bitmap = remember(icon) { icon.toBitmap(192, 192).asImageBitmap() },
                    contentDescription = label,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Text(
            text = label,
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
