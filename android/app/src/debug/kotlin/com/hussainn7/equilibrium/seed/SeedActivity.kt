package com.hussainn7.equilibrium.seed

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.HealthConnectClient
import com.hussainn7.equilibrium.data.health.HealthConnectAccess
import kotlinx.coroutines.launch

/** Fills Health Connect with the demo person, so a real sync can be tested without a band. */
class SeedActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val seeder = HealthSeeder(HealthConnectClient.getOrCreate(this))
        setContent {
            val scope = rememberCoroutineScope()
            var status by remember { mutableStateOf("Replaces everything this app wrote to Health Connect before.") }
            val ask = rememberLauncherForActivityResult(HealthConnectAccess.requestContract()) { granted ->
                scope.launch {
                    status = "Writing…"
                    status = if (granted.containsAll(HealthSeeder.permissions)) {
                        "Wrote ${seeder.run()} records"
                    } else {
                        "Every write permission is needed."
                    }
                }
            }
            MaterialTheme {
                Surface {
                    Column(Modifier.safeDrawingPadding().padding(16.dp)) {
                        Button({ ask.launch(HealthSeeder.permissions) }) { Text("Seed") }
                        Text(status)
                    }
                }
            }
        }
    }
}
