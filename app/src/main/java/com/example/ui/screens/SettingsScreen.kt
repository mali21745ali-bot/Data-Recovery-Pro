package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.preferences.UserPreferences
import com.example.ui.components.GradientActionButton
import com.example.ui.components.LanguageSelector
import com.example.ui.components.PremiumSettingsCard
import com.example.ui.components.PremiumToggle
import com.example.ui.components.RecoveryDestinationCard
import com.example.ui.components.StatusPillBadge
import com.example.ui.components.ThemeModeCard
import com.example.ui.components.ThemePreviewCard
import com.example.ui.theme.RecoveryTheme
import com.example.ui.theme.ThemeMode

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    hasStoragePermission: Boolean,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onToggleIncludeThumbnails: (Boolean) -> Unit,
    onToggleIncludeCaches: (Boolean) -> Unit,
    onToggleSkipTinyFiles: (Boolean) -> Unit,
    onPickRecoveryDestination: () -> Unit,
    onResetRecoveryDestination: () -> Unit,
    onRequestStoragePermission: () -> Unit,
    onAddSafScanFolder: () -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = RecoveryTheme.colors
    val context = LocalContext.current
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showNoEmailDialog by remember { mutableStateOf(false) }
    val versionLabel = "v${BuildConfig.VERSION_NAME}"
    val feedbackSubject = stringResource(R.string.settings_feedback_subject, BuildConfig.VERSION_NAME)
    val feedbackBody = stringResource(R.string.settings_feedback_body)
    val feedbackChooserTitle = stringResource(R.string.settings_send_feedback)
    val shareSubject = stringResource(R.string.app_name)
    val shareText = stringResource(R.string.settings_share_app_text, BuildConfig.APPLICATION_ID)
    val shareChooserTitle = stringResource(R.string.settings_share_chooser_title)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundAtmosphereBrush),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Matching 3D Dashboard Header Branding
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_recovery_logo_1795919382282),
                    contentDescription = stringResource(R.string.app_name),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(46.dp)
                        .shadow(8.dp, CircleShape, ambientColor = colors.glowBlue)
                        .clip(CircleShape)
                        .border(
                            1.5.dp,
                            Brush.linearGradient(listOf(colors.electricBlue, colors.violet)),
                            CircleShape
                        )
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.primaryText
                    )
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.electricBlue
                    )
                }
            }

            // 1. Appearance Section (3D Moon, Sun, System Display Cards)
            SettingsSectionLabel(text = stringResource(R.string.settings_appearance_section))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ThemeModeCard(
                    mode = ThemeMode.DARK,
                    title = stringResource(R.string.settings_theme_dark),
                    isSelected = preferences.themeMode == ThemeMode.DARK,
                    onClick = { onSelectTheme(ThemeMode.DARK) },
                    modifier = Modifier.weight(1f)
                )
                ThemeModeCard(
                    mode = ThemeMode.LIGHT,
                    title = stringResource(R.string.settings_theme_light),
                    isSelected = preferences.themeMode == ThemeMode.LIGHT,
                    onClick = { onSelectTheme(ThemeMode.LIGHT) },
                    modifier = Modifier.weight(1f)
                )
                ThemeModeCard(
                    mode = ThemeMode.SYSTEM,
                    title = stringResource(R.string.settings_theme_system),
                    isSelected = preferences.themeMode == ThemeMode.SYSTEM,
                    onClick = { onSelectTheme(ThemeMode.SYSTEM) },
                    modifier = Modifier.weight(1f)
                )
            }

            // 2. 3D Theme Preview Card (Electric Blue, Royal Blue, Deep Violet, Purple)
            ThemePreviewCard()

            // 3. Language Section (System Default, English, Urdu RTL)
            LanguageSelector(
                selectedCode = preferences.languageCode,
                onSelectLanguage = onSelectLanguage
            )

            // 4. Preferences & Storage Section
            SettingsSectionLabel(text = stringResource(R.string.settings_general_section))

            PremiumSettingsCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(Brush.linearGradient(listOf(colors.electricBlue, colors.deepPurple))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.settings_scan_prefs),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.primaryText
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                SettingsPremiumToggleRow(
                    label = stringResource(R.string.settings_scan_include_thumbs),
                    checked = preferences.includeThumbnails,
                    onCheckedChange = onToggleIncludeThumbnails,
                    testTag = "toggle_include_thumbs"
                )
                HorizontalDivider(color = colors.border.copy(alpha = 0.55f))
                SettingsPremiumToggleRow(
                    label = stringResource(R.string.settings_scan_include_caches),
                    checked = preferences.includeHiddenCaches,
                    onCheckedChange = onToggleIncludeCaches,
                    testTag = "toggle_include_caches"
                )
                HorizontalDivider(color = colors.border.copy(alpha = 0.55f))
                SettingsPremiumToggleRow(
                    label = stringResource(R.string.settings_scan_min_size),
                    checked = preferences.skipTinyFiles,
                    onCheckedChange = onToggleSkipTinyFiles,
                    testTag = "toggle_skip_tiny"
                )
            }

            // 5. 3D Recovery Destination Card
            RecoveryDestinationCard(
                currentPath = preferences.recoveryDestinationLabel
                    ?: stringResource(R.string.settings_default_destination),
                hasCustomDestination = preferences.recoveryDestinationUri != null,
                onSelectFolder = onPickRecoveryDestination,
                onResetDestination = onResetRecoveryDestination
            )

            // Storage Permissions & Recovery History
            PremiumSettingsCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 8.dp, horizontal = 14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(Brush.linearGradient(listOf(colors.royalBlue, colors.violet))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_storage_permissions),
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.primaryText
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        StatusPillBadge(
                            text = if (hasStoragePermission) {
                                stringResource(R.string.storage_status_granted)
                            } else {
                                stringResource(R.string.storage_status_limited)
                            },
                            accentColor = if (hasStoragePermission) colors.success else colors.warning
                        )
                    }
                    TextButton(
                        onClick = if (hasStoragePermission) onAddSafScanFolder else onRequestStoragePermission,
                        modifier = Modifier.testTag("settings_storage_action_button")
                    ) {
                        Text(
                            text = if (hasStoragePermission) {
                                stringResource(R.string.action_select_folder)
                            } else {
                                stringResource(R.string.action_grant)
                            },
                            color = colors.electricBlue
                        )
                    }
                }

                HorizontalDivider(color = colors.border.copy(alpha = 0.55f))

                SettingsNavRow(
                    icon = Icons.Default.History,
                    label = stringResource(R.string.settings_recovery_history),
                    onClick = onOpenHistory,
                    testTag = "settings_history_row"
                )
            }

            // 6. About & Support Section
            SettingsSectionLabel(text = stringResource(R.string.settings_about_support_section))

            PremiumSettingsCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_about_support_card"),
                contentPadding = PaddingValues(16.dp)
            ) {
                // App Version Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clickable { showAboutDialog = true }
                        .padding(vertical = 6.dp)
                        .testTag("settings_app_version_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(Brush.linearGradient(listOf(colors.electricBlue, colors.deepPurple))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = stringResource(R.string.settings_app_version),
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.settings_app_version),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.primaryText,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = colors.primaryBlue.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, colors.electricBlue.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = versionLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.electricBlue,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                HorizontalDivider(
                    color = colors.border.copy(alpha = 0.55f),
                    modifier = Modifier.padding(vertical = 4.dp)
                )

                // Privacy Policy Link Row
                SettingsNavRow(
                    icon = Icons.Default.Policy,
                    label = stringResource(R.string.settings_privacy_policy),
                    onClick = { showPrivacyDialog = true },
                    testTag = "settings_privacy_row"
                )

                HorizontalDivider(
                    color = colors.border.copy(alpha = 0.55f),
                    modifier = Modifier.padding(vertical = 4.dp)
                )

                // About App Details Row
                SettingsNavRow(
                    icon = Icons.Default.Info,
                    label = stringResource(R.string.settings_about_app),
                    onClick = { showAboutDialog = true },
                    testTag = "settings_about_row"
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Send Feedback Button with Email Intent
                GradientActionButton(
                    text = stringResource(R.string.settings_send_feedback),
                    icon = Icons.Default.Email,
                    onClick = {
                        val mailUri = Uri.parse(
                            "mailto:support@datarecoverypro.app?subject=${Uri.encode(feedbackSubject)}&body=${Uri.encode(feedbackBody)}"
                        )
                        val emailIntent = Intent(Intent.ACTION_SENDTO, mailUri)
                        val chooser = Intent.createChooser(emailIntent, feedbackChooserTitle)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        try {
                            context.startActivity(chooser)
                        } catch (_: ActivityNotFoundException) {
                            showNoEmailDialog = true
                        } catch (_: Exception) {
                            showNoEmailDialog = true
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_send_feedback_button")
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Share App 3D Glassmorphism Button with Intent.ACTION_SEND
                val shareShape = RoundedCornerShape(16.dp)
                Surface(
                    onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, shareSubject)
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        val chooser = Intent.createChooser(shareIntent, shareChooserTitle)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        try {
                            context.startActivity(chooser)
                        } catch (_: ActivityNotFoundException) {
                        }
                    },
                    shape = shareShape,
                    color = colors.glassSurface,
                    border = BorderStroke(
                        width = 1.2.dp,
                        brush = Brush.linearGradient(
                            listOf(colors.electricBlue.copy(alpha = 0.7f), colors.violet.copy(alpha = 0.7f))
                        )
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .shadow(8.dp, shareShape, ambientColor = colors.glowBlue, spotColor = colors.glowPurple)
                        .testTag("settings_share_app_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.White.copy(alpha = if (colors.isDark) 0.08f else 0.55f),
                                        Color.Transparent
                                    )
                                )
                            )
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Brush.linearGradient(listOf(colors.electricBlue, colors.deepPurple))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.settings_share_app),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.primaryText
                        )
                    }
                }
            }
        }
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text(stringResource(R.string.settings_privacy_policy)) },
            text = { Text(stringResource(R.string.settings_privacy_policy_body)) },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text(stringResource(R.string.settings_about_app)) },
            text = { Text(stringResource(R.string.settings_about_body)) },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }

    if (showNoEmailDialog) {
        AlertDialog(
            onDismissRequest = { showNoEmailDialog = false },
            title = { Text(stringResource(R.string.settings_feedback_no_email_title)) },
            text = { Text(stringResource(R.string.settings_feedback_no_email_body)) },
            confirmButton = {
                TextButton(onClick = { showNoEmailDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionLabel(text: String) {
    val colors = RecoveryTheme.colors
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = colors.electricBlue
    )
}

@Composable
private fun SettingsPremiumToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val colors = RecoveryTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.primaryText,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        PremiumToggle(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String
) {
    val colors = RecoveryTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.primaryBlue.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = colors.electricBlue,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = colors.primaryText,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.secondaryText
        )
    }
}
