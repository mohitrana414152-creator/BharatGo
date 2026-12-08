package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AmberWarningContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSuccessContainer
import java.io.File

data class AppPermissionsSnapshot(
    val cameraGranted: Boolean,
    val microphoneGranted: Boolean,
    val locationGranted: Boolean,
    val notificationsGranted: Boolean
) {
    companion object {
        fun read(context: Context): AppPermissionsSnapshot {
            val cam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
            val mic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            val loc = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            val notif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
            return AppPermissionsSnapshot(cam, mic, loc, notif)
        }
    }
}

/**
 * Zero-storage-permission Camera capture launcher using FileProvider cache URI + ActivityResultContracts.TakePicture.
 */
@Composable
fun rememberCameraCaptureLauncher(
    onPhotoCaptured: (Uri) -> Unit,
    onPermissionDenied: () -> Unit = {}
): () -> Unit {
    val context = LocalContext.current
    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCaptureUri
        if (success && uri != null) {
            onPhotoCaptured(uri)
        }
    }

    fun launchCameraInternal() {
        val dir = File(context.cacheDir, "camera_photos").apply { mkdirs() }
        val photoFile = File(dir, "brizlo_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            photoFile
        )
        pendingCaptureUri = uri
        runCatching { takePictureLauncher.launch(uri) }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchCameraInternal() else onPermissionDenied()
    }

    return {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            launchCameraInternal()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }
}

@Composable
fun PermissionsHubCard(
    isHindi: Boolean,
    onPermissionsUpdated: (AppPermissionsSnapshot) -> Unit = {}
) {
    val context = LocalContext.current
    var snapshot by remember { mutableStateOf(AppPermissionsSnapshot.read(context)) }

    fun refreshSnapshot() {
        snapshot = AppPermissionsSnapshot.read(context)
        onPermissionsUpdated(snapshot)
    }

    val multiPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshSnapshot()
    }

    val singlePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        refreshSnapshot()
    }

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isHindi) "कैमरा, माइक, लोकेशन व ऐप अनुमतियां" else "Camera, Mic, Location & App Permissions",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isHindi) "लाइव मैप, वॉइस खोज, फ़ोटो खींचने और बुकिंग अलर्ट के लिए अनुमतियां चालू करें"
                        else "Grant runtime permissions for Live Map GPS, Camera photos, Voice search & Alerts",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(
                    onClick = {
                        val perms = buildList {
                            add(Manifest.permission.CAMERA)
                            add(Manifest.permission.RECORD_AUDIO)
                            add(Manifest.permission.ACCESS_FINE_LOCATION)
                            add(Manifest.permission.ACCESS_COARSE_LOCATION)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                add(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }.toTypedArray()
                        multiPermLauncher.launch(perms)
                    },
                    modifier = Modifier.testTag("grant_all_permissions_btn")
                ) {
                    Text(if (isHindi) "सभी अनुमति दें" else "Grant All")
                }
            }

            PermissionStatusRow(
                icon = Icons.Filled.CameraAlt,
                title = if (isHindi) "कैमरा (CAMERA)" else "Camera (CAMERA)",
                description = if (isHindi) "घर, होटल, खाना व सेवा फ़ोटो सीधे खींचें" else "Take photos of rentals, hotels, dining & services",
                granted = snapshot.cameraGranted,
                isHindi = isHindi,
                onGrant = { singlePermLauncher.launch(Manifest.permission.CAMERA) },
                testTag = "perm_camera_btn"
            )
            PermissionStatusRow(
                icon = Icons.Filled.Mic,
                title = if (isHindi) "माइक्रोफ़ोन (RECORD_AUDIO)" else "Microphone (RECORD_AUDIO)",
                description = if (isHindi) "हिंदी और अंग्रेज़ी में बोलकर खोजें" else "Voice dictation in Search & Gemini AI Guide",
                granted = snapshot.microphoneGranted,
                isHindi = isHindi,
                onGrant = { singlePermLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                testTag = "perm_mic_btn"
            )
            PermissionStatusRow(
                icon = Icons.Filled.MyLocation,
                title = if (isHindi) "सटीक लोकेशन (GPS / FINE_LOCATION)" else "Precise Location (GPS)",
                description = if (isHindi) "लाइव मैप पर आपका स्थान और नजदीकी किराया" else "Center Live Map on your exact GPS coordinates",
                granted = snapshot.locationGranted,
                isHindi = isHindi,
                onGrant = {
                    multiPermLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                },
                testTag = "perm_location_btn"
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                PermissionStatusRow(
                    icon = Icons.Filled.NotificationsActive,
                    title = if (isHindi) "नोटिफिकेशन (POST_NOTIFICATIONS)" else "Notifications",
                    description = if (isHindi) "बुकिंग, OTP और नए पार्टनर अलर्ट पाएं" else "Receive live booking confirmations & OTP alerts",
                    granted = snapshot.notificationsGranted,
                    isHindi = isHindi,
                    onGrant = { singlePermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                    testTag = "perm_notif_btn"
                )
            }

            OutlinedButton(
                onClick = {
                    val intent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null)
                    ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                    runCatching { context.startActivity(intent) }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isHindi) "Android ऐप सेटिंग्स खोलें" else "Open Android App Settings")
            }
        }
    }
}

@Composable
private fun PermissionStatusRow(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    isHindi: Boolean,
    onGrant: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (granted) EmeraldSuccess else MaterialTheme.colorScheme.primary
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (granted) {
                Surface(color = EmeraldSuccessContainer, shape = RoundedCornerShape(50)) {
                    Text(
                        text = if (isHindi) "चालू ✓" else "Granted ✓",
                        color = EmeraldSuccess,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            } else {
                Surface(
                    onClick = onGrant,
                    color = AmberWarningContainer,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.testTag(testTag)
                ) {
                    Text(
                        text = if (isHindi) "अनुमति दें" else "Allow",
                        color = AmberWarning,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}
