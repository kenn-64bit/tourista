package ph.lakbay.medals

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ph.lakbay.medals.ui.theme.LakbayTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            LakbayTheme {
                Surface(Modifier.fillMaxSize()) {
                    Text("Lakbay Medals", Modifier.safeDrawingPadding().padding(16.dp))
                }
            }
        }
    }
}
