package com.symbiux.memory.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.symbiux.memory.data.LicenceEntry
import com.symbiux.memory.data.LicenceLoader
import com.symbiux.memory.ui.components.CircularBackHeader
import com.symbiux.memory.ui.theme.FloatingPillDark
import com.symbiux.memory.ui.theme.FloatingPillLight
import com.symbiux.memory.ui.theme.LocalIsDarkTheme

// Licences screen styled after 28-Licences mockup with dark Memory header card
// and a clean grouped list including GeoNames (CC BY 4.0) and Manrope (OFL 1.1).
@Composable
fun LicencesScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val result = remember(context) { LicenceLoader.load(context) }
    val isDark = LocalIsDarkTheme.current

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        Box(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
            CircularBackHeader(
                title = stringResource(R.string.licences_title),
                onBack = onBack,
                backTestTag = "licences_back_button"
            )
        }

        result.fold(
            onSuccess = { entries ->
                if (entries.isEmpty()) {
                    Text(
                        text = stringResource(R.string.licences_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp)
                    )
                } else {
                    // Display key human-friendly entries first (GeoNames, Manrope, Coil, SQLCipher, Room, Media3, WorkManager)
                    val others = entries.filter { it.name != "Memory" }
                    LazyColumn(
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(horizontal = 20.dp)
                            .testTag("licences_list"),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Dark Memory header card matching 28-Licences.
                        item {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = if (isDark) FloatingPillDark else FloatingPillLight,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_memory_logo),
                                        contentDescription = stringResource(R.string.cd_memory_logo),
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column {
                                        Text(
                                            text = stringResource(R.string.licences_memory_header),
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White
                                        )
                                        Text(
                                            text = stringResource(R.string.licences_memory_license),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.72f)
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            Text(
                                text = stringResource(R.string.licences_section_used),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(start = 4.dp)
                            )
                        }

                        item {
                            Surface(
                                shape = RoundedCornerShape(26.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column {
                                    others.forEachIndexed { idx, entry ->
                                        LicenceCompactRow(entry)
                                        if (idx < others.lastIndex) {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(horizontal = 20.dp),
                                                color = MaterialTheme.colorScheme.outlineVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        item { Spacer(modifier = Modifier.height(24.dp)) }
                    }
                }
            },
            onFailure = {
                Text(
                    text = stringResource(R.string.licences_error),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(24.dp)
                )
            }
        )
    }
}

@Composable
private fun LicenceCompactRow(entry: LicenceEntry) {
    val shortLicence = remember(entry.licence) {
        when {
            entry.licence.contains("Apache", ignoreCase = true) -> "Apache 2.0"
            entry.licence.contains("BSD", ignoreCase = true) -> "BSD-style"
            entry.licence.contains("MIT", ignoreCase = true) -> "MIT-style"
            entry.licence.contains("CC BY 4.0", ignoreCase = true) -> "CC BY 4.0"
            entry.licence.contains("OFL", ignoreCase = true) -> "OFL 1.1"
            entry.licence.contains("SDK", ignoreCase = true) -> "Google terms"
            else -> "Upstream"
        }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = entry.name,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = entry.artifact,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = shortLicence,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
