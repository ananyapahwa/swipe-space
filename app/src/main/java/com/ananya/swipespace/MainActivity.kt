package com.ananya.swipespace

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.ananya.swipespace.permissions.MediaPermissionGate
import com.ananya.swipespace.ui.navigation.SwipeSpaceNavHost
import com.ananya.swipespace.ui.theme.SwipeSpaceTheme

/** The app's only Activity. All screens are Compose destinations inside it. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SwipeSpaceTheme {
                MediaPermissionGate { access, requestMore ->
                    SwipeSpaceNavHost(access = access, onRequestMoreAccess = requestMore)
                }
            }
        }
    }
}
