package uz.gapir.app

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.content.IntentCompat
import uz.gapir.app.ui.GapirRoot
import uz.gapir.app.ui.theme.GapirTheme

class MainActivity : ComponentActivity() {
    private val container get() = (application as GapirApp).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) openShared(intent)
        setContent { GapirTheme { GapirRoot(container) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openShared(intent)
    }

    private fun openShared(intent: Intent) {
        val uri = when (intent.action) {
            Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            Intent.ACTION_VIEW -> intent.data
            else -> null
        }
        // only content URIs: a file:// URI could point the app at its own private files
        if (uri?.scheme == ContentResolver.SCHEME_CONTENT && !container.openFile(uri)) {
            Toast.makeText(this, R.string.busy, Toast.LENGTH_LONG).show()
        }
    }
}
