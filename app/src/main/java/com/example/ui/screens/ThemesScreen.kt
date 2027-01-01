package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.keyboard.model.KeyboardThemeCatalog
import com.example.keyboard.model.KeyboardThemeSpec
import com.example.keyboard.model.ThemeCategory
import com.example.ui.SwiftKeyViewModel
import java.io.File

@Composable
fun ThemesScreen(
    viewModel: SwiftKeyViewModel,
    onShowSnackbar: (String) -> Unit
) {
    val context = LocalContext.current
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()

    var selectedCategory by remember { mutableStateOf<ThemeCategory?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.setCustomPhotoTheme(uri.toString())
            onShowSnackbar("Custom photo theme applied!")
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            viewModel.setCustomPhotoTheme(uri.toString())
            onShowSnackbar("Camera photo applied as keyboard theme!")
        }
    }

    fun launchCameraForTheme() {
        val dir = File(context.cacheDir, "camera_photos").apply { mkdirs() }
        val file = File(dir, "theme_cam_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        pendingCameraUri = uri
        takePictureLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchCameraForTheme()
        else onShowSnackbar("Camera permission is needed to take a photo.")
    }

    val filteredThemes = remember(selectedCategory, searchQuery) {
        KeyboardThemeCatalog.allThemes.filter { theme ->
            val catMatch = selectedCategory == null || theme.category == selectedCategory
            val qMatch = searchQuery.isBlank() || theme.name.contains(searchQuery, ignoreCase = true)
            catMatch && qMatch
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .widthIn(max = 760.dp)
    ) {
        Text("Themes & Customizer", style = MaterialTheme.typography.headlineMedium)
        Text(
            "${KeyboardThemeCatalog.allThemes.size} colorful themes + custom photo backgrounds",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(10.dp))

        // Custom Photo Theme Studio Card
        ElevatedCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("Custom Photo Keyboard", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f).testTag("themes_pick_photo_btn")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pick Photo")
                    }
                    OutlinedButton(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) launchCameraForTheme()
                            else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        },
                        modifier = Modifier.weight(1f).testTag("themes_camera_photo_btn")
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Camera")
                    }
                }

                if (prefs.activeThemeId == "custom_photo" && !prefs.customPhotoUri.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    // Live Custom Photo Keyboard Preview matching Screenshot 4
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(112.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                            .testTag("themes_custom_photo_preview")
                    ) {
                        AsyncImage(
                            model = Uri.parse(prefs.customPhotoUri),
                            contentDescription = "Custom photo keyboard preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize()
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(Color.Black.copy(alpha = prefs.customPhotoDim))
                        )
                        val keyBgColor = Color(0xFF1E293B).copy(alpha = prefs.customPhotoKeyOpacity)
                        val borderMod = if (prefs.showKeyBorders) {
                            Modifier.border(0.7.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(5.dp))
                        } else Modifier
                        Column(
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(8.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                                listOf("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P").forEach { k ->
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(26.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(keyBgColor)
                                            .then(borderMod)
                                    ) {
                                        Text(k, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp)) {
                                listOf("A", "S", "D", "F", "G", "H", "J", "K", "L").forEach { k ->
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(26.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(keyBgColor)
                                            .then(borderMod)
                                    ) {
                                        Text(k, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1.3f)
                                        .height(24.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(keyBgColor.copy(alpha = (prefs.customPhotoKeyOpacity - 0.1f).coerceIn(0.2f, 0.9f)))
                                        .then(borderMod)
                                ) { Text("123", color = Color.White, fontSize = 9.sp) }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(3.8f)
                                        .height(24.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(keyBgColor)
                                        .then(borderMod)
                                ) { Text("Encodal SwiftKey", color = Color.White.copy(alpha = 0.8f), fontSize = 9.sp) }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1.3f)
                                        .height(24.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(Color(0xFF0EA5E9))
                                ) { Text("↵", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.updateToggles(showKeyBorders = !prefs.showKeyBorders) }
                            .padding(vertical = 4.dp)
                            .testTag("themes_custom_key_borders_toggle")
                    ) {
                        Text("Key borders", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(
                            checked = prefs.showKeyBorders,
                            onCheckedChange = { viewModel.updateToggles(showKeyBorders = it) }
                        )
                    }

                    Text("Background darkness: ${(prefs.customPhotoDim * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = prefs.customPhotoDim,
                        onValueChange = { viewModel.updateCustomPhotoTuning(it, prefs.customPhotoKeyOpacity) },
                        valueRange = 0.1f..0.85f
                    )
                    Text("Keycap opacity: ${(prefs.customPhotoKeyOpacity * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = prefs.customPhotoKeyOpacity,
                        onValueChange = { viewModel.updateCustomPhotoTuning(prefs.customPhotoDim, it) },
                        valueRange = 0.25f..0.95f
                    )
                    Row(
                        horizontalArrangement = Arrangement.End,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = {
                                viewModel.selectTheme("swiftkey_cobalt")
                                onShowSnackbar("Reset to default Cobalt theme")
                            },
                            modifier = Modifier.testTag("themes_custom_reset_btn")
                        ) {
                            Text("Reset Theme")
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "AMOLED Pure Black Mode",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Override dark themes with true #000000 OLED surfaces",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = prefs.amoledPureBlackEnabled,
                        onCheckedChange = { enabled ->
                            viewModel.setAmoledPureBlackEnabled(enabled)
                            onShowSnackbar(
                                if (enabled) "AMOLED Pure Black enabled for dark themes"
                                else "AMOLED Pure Black disabled"
                            )
                        },
                        modifier = Modifier.testTag("themes_amoled_toggle")
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Material You Dynamic Colors",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Match app surfaces to wallpaper palette on Android 12+",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = prefs.dynamicColorEnabled,
                        onCheckedChange = { enabled ->
                            viewModel.setDynamicColorEnabled(enabled)
                            onShowSnackbar(
                                if (enabled) "Material You dynamic colors enabled"
                                else "Using default Encodal SwiftKey colors"
                            )
                        },
                        modifier = Modifier.testTag("themes_dynamic_color_toggle")
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Rounded Keycaps",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Switch between modern rounded keys and crisp classic corners",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = prefs.roundedKeycapsEnabled,
                        onCheckedChange = { enabled ->
                            viewModel.setRoundedKeycapsEnabled(enabled)
                        },
                        modifier = Modifier.testTag("themes_rounded_keycaps_toggle")
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search 100+ themes...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("themes_search_input")
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp)
        ) {
            FilterChip(
                selected = selectedCategory == null,
                onClick = { selectedCategory = null },
                label = { Text("All (${KeyboardThemeCatalog.allThemes.size})") }
            )
            ThemeCategory.entries.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat.label) }
                )
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 156.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            items(
                items = filteredThemes,
                key = { it.id },
                contentType = { "theme_card" }
            ) { rawTheme ->
                val theme = KeyboardThemeCatalog.applyAmoledOverride(rawTheme, prefs.amoledPureBlackEnabled)
                val isSelected = prefs.activeThemeId == rawTheme.id
                ThemePreviewCard(
                    theme = theme,
                    isSelected = isSelected,
                    onClick = {
                        viewModel.selectTheme(theme.id)
                        onShowSnackbar("Applied theme: ${theme.name}")
                    }
                )
            }
        }
    }
}

@Composable
private fun ThemePreviewCard(
    theme: KeyboardThemeSpec,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    ElevatedCard(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isSelected) Modifier.border(2.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
                else Modifier
            )
            .clickable(onClick = onClick)
    ) {
        Column {
            // Miniature realistic keycap layout preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(86.dp)
                    .background(Brush.verticalGradient(listOf(theme.bgStart, theme.bgEnd)))
                    .padding(8.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val gap = 3.dp.toPx()
                    val radius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    val rowGap = 4.dp.toPx()
                    val row1H = 20.dp.toPx()
                    val row2H = 20.dp.toPx()
                    val row3H = 18.dp.toPx()

                    // Row 1: 6 mini keys
                    val r1Count = 6
                    val r1KeyW = (size.width - gap * (r1Count - 1)) / r1Count
                    for (i in 0 until r1Count) {
                        drawRoundRect(
                            color = theme.keyBg,
                            topLeft = Offset(i * (r1KeyW + gap), 0f),
                            size = Size(r1KeyW, row1H),
                            cornerRadius = radius
                        )
                    }

                    // Row 2: 5 centered mini keys
                    val inset2 = 8.dp.toPx()
                    val r2Count = 5
                    val r2Span = (size.width - inset2 * 2f).coerceAtLeast(10f)
                    val r2KeyW = (r2Span - gap * (r2Count - 1)) / r2Count
                    val r2Y = row1H + rowGap
                    for (i in 0 until r2Count) {
                        drawRoundRect(
                            color = theme.keyBg,
                            topLeft = Offset(inset2 + i * (r2KeyW + gap), r2Y),
                            size = Size(r2KeyW, row2H),
                            cornerRadius = radius
                        )
                    }

                    // Row 3: Shift/Symbols + Spacebar + Accent Enter
                    val r3Y = r2Y + row2H + rowGap
                    val r3Gap = 4.dp.toPx()
                    val r3Avail = (size.width - r3Gap * 2f).coerceAtLeast(12f)
                    val leftW = r3Avail * (1.2f / 5.7f)
                    val spaceW = r3Avail * (3.2f / 5.7f)
                    val enterW = r3Avail * (1.3f / 5.7f)
                    drawRoundRect(
                        color = theme.specialKeyBg,
                        topLeft = Offset(0f, r3Y),
                        size = Size(leftW, row3H),
                        cornerRadius = radius
                    )
                    drawRoundRect(
                        color = theme.keyBg,
                        topLeft = Offset(leftW + r3Gap, r3Y),
                        size = Size(spaceW, row3H),
                        cornerRadius = radius
                    )
                    drawRoundRect(
                        color = theme.accent,
                        topLeft = Offset(leftW + r3Gap + spaceW + r3Gap, r3Y),
                        size = Size(enterW, row3H),
                        cornerRadius = radius
                    )
                }
                if (isSelected) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = "Selected",
                        tint = theme.accent,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(20.dp)
                            .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                    )
                }
            }

            Column(modifier = Modifier.padding(10.dp)) {
                Text(theme.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(theme.category.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
