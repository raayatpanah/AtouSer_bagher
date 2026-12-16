package ir.sahebzaman.autoservice.test

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp

sealed class Screen {
    object Home : Screen()
    object Customers : Screen()
    object Reminders : Screen()
    object SmsSetup : Screen()
    class Form(val customer: Customer?) : Screen()
    class Detail(val id: Long) : Screen()
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val db = Db(applicationContext)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(
                    colorScheme = lightColorScheme(
                        primary = Color(0xFF0D47A1),
                        secondary = Color(0xFF1565C0)
                    )
                ) {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
                            App(db)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun App(db: Db) {
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    var refresh by remember { mutableIntStateOf(0) }

    BackHandler(enabled = screen !is Screen.Home) {
        screen = Screen.Home
    }

    when (val s = screen) {
        is Screen.Home -> HomeScreen(db, refresh) { screen = it }
        is Screen.Customers -> CustomersScreen(
            db, refresh,
            onBack = { screen = Screen.Home },
            onOpen = { screen = Screen.Detail(it) },
            onNew = { screen = Screen.Form(null) }
        )
        is Screen.Reminders -> RemindersScreen(
            db, refresh,
            onBack = { screen = Screen.Home },
            onSmsSetup = { screen = Screen.SmsSetup }
        )
        is Screen.SmsSetup -> SmsSetupScreen(onBack = { screen = Screen.Home })
        is Screen.Form -> FormScreen(
            db, s.customer,
            onBack = { screen = Screen.Customers },
            onDone = {
                refresh++
                screen = Screen.Customers
            }
        )
        is Screen.Detail -> DetailScreen(
            db, s.id,
            onBack = { screen = Screen.Customers },
            onEdit = { screen = Screen.Form(it) },
            onDeleted = {
                refresh++
                screen = Screen.Customers
            },
            onSmsSetup = { screen = Screen.SmsSetup }
        )
    }
}
