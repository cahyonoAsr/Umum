package com.example

import android.content.ComponentCallbacks2
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AuthScreen
import com.example.data.SatpamRepository
import com.example.data.local.MemoryL1Cache
import com.example.data.local.SevenLayerEngine
import com.example.data.local.SyncMetadataStore
import com.example.ui.screens.SatpamMainScreen
import com.example.ui.theme.SatpamRsmppTheme
import com.example.viewmodel.SatpamViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Warm up Lapis 6 (Firestore persistent disk cache) off the main thread so
        // MainActivity's first SurfaceSyncGroup frame completes well under 1000ms.
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching { SevenLayerEngine.getConfiguredFirestore(applicationContext) }
        }

        setContent {
            val context = LocalContext.current
            val metaStore = remember(context) { SyncMetadataStore(context.applicationContext) }
            val darkOverride by metaStore.darkModeOverrideFlow.collectAsStateWithLifecycle(initialValue = null)
            val effectiveDarkTheme = darkOverride ?: isSystemInDarkTheme()
            val scope = rememberCoroutineScope()

            SatpamRsmppTheme(darkTheme = effectiveDarkTheme) {
                SatpamAppRoot(
                    isDarkMode = effectiveDarkTheme,
                    onToggleDarkMode = { enabled ->
                        scope.launch { metaStore.setDarkModeOverride(enabled) }
                    }
                )
            }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            // Release in-memory hot caches under RAM/background pressure (L2 Room SQLite stays warm)
            MemoryL1Cache.clearAll()
            com.example.util.MediaHelper.trimMemoryCache()
        }
    }
}

private data class StartupDeps(
    val db: FirebaseFirestore,
    val engine: SevenLayerEngine
)

@Composable
fun SatpamAppRoot(
    isDarkMode: Boolean = false,
    onToggleDarkMode: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current.applicationContext
    var authInstance by remember { mutableStateOf<FirebaseAuth?>(null) }
    var authReady by remember { mutableStateOf(false) }
    var currentUser by remember { mutableStateOf<FirebaseUser?>(null) }

    LaunchedEffect(Unit) {
        val auth = withContext(Dispatchers.IO) { Firebase.auth }
        authInstance = auth
        currentUser = auth.currentUser
        authReady = true
    }

    DisposableEffect(authInstance) {
        val auth = authInstance ?: return@DisposableEffect onDispose {}
        val listener = FirebaseAuth.AuthStateListener { updatedAuth ->
            currentUser = updatedAuth.currentUser
            authReady = true
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (!authReady) {
        StartupLoadingSurface()
        return
    }

    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val uid = user.uid
        val email = user.email.orEmpty()
        val displayName = user.displayName.orEmpty()

        val initialCachedDb = remember { SevenLayerEngine.getCachedFirestoreOrNull() }
        val startupDeps by produceState<StartupDeps?>(
            initialValue = initialCachedDb?.let { StartupDeps(it, SevenLayerEngine(context)) },
            key1 = uid
        ) {
            if (value == null) {
                value = withContext(Dispatchers.IO) {
                    val db = SevenLayerEngine.getConfiguredFirestore(context)
                    val engine = SevenLayerEngine(context)
                    engine.warmUp()
                    StartupDeps(db = db, engine = engine)
                }
            }
        }

        val deps = startupDeps
        if (deps == null) {
            StartupLoadingSurface()
        } else {
            key(uid) {
                val viewModel: SatpamViewModel = viewModel(
                    key = uid,
                    factory = viewModelFactory {
                        initializer {
                            checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            SatpamViewModel(
                                repository = SatpamRepository(
                                    db = deps.db,
                                    localEngine = deps.engine
                                ),
                                currentUserUid = uid,
                                currentUserEmail = email,
                                currentUserName = displayName
                            )
                        }
                    }
                )
                SatpamMainScreen(
                    viewModel = viewModel,
                    isDarkMode = isDarkMode,
                    onToggleDarkMode = onToggleDarkMode,
                    onSignedOut = { currentUser = null }
                )
            }
        }
    }
}

@Composable
private fun StartupLoadingSurface() {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
    }
}
