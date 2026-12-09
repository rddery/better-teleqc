package ca.betterteleqc.tv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import ca.betterteleqc.tv.core.designsystem.TeleQcTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TeleQcTheme {
                TeleQcApp(
                    appVersion = BuildConfig.VERSION_NAME,
                    debugTools = BuildConfig.DEBUG,
                )
            }
        }
    }
}
