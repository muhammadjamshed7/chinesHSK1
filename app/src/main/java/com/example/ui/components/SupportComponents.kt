package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.core.net.toUri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.HeadsetMic
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.config.DeveloperConfig
import com.example.ui.theme.JimiTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

private object SupportAvatarCache {
    @Volatile
    var cachedBitmap: Bitmap? = null
}

/**
 * Small round Customer Support icon button (48dp touch target, pressed scale feedback).
 */
@Composable
fun SupportIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(stiffness = 700f),
        label = "support_btn_scale"
    )

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        shadowElevation = 2.dp,
        interactionSource = interactionSource,
        modifier = modifier
            .size(JimiTokens.MinTouchTarget)
            .scale(scale)
            .semantics { contentDescription = "Customer Support" }
            .testTag("support_icon_button")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Filled.HeadsetMic,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupportBottomSheet(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var avatarBitmap by remember { mutableStateOf(SupportAvatarCache.cachedBitmap) }
    LaunchedEffect(DeveloperConfig.AVATAR_URL) {
        if (avatarBitmap == null) {
            val loaded = loadAvatarBitmap(DeveloperConfig.AVATAR_URL)
            if (loaded != null) {
                SupportAvatarCache.cachedBitmap = loaded
                avatarBitmap = loaded
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = JimiTokens.CardRadius, topEnd = JimiTokens.CardRadius),
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = JimiTokens.ScreenPadding)
                .padding(bottom = 24.dp)
                .testTag("support_bottom_sheet")
        ) {
            // Header row with title and close button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Support",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(JimiTokens.MinTouchTarget)
                        .testTag("support_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close Support",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Developer Profile Card
            JimiCard(
                contentPadding = 20.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .size(88.dp)
                            .testTag("support_avatar")
                    ) {
                        val bmp = avatarBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "${DeveloperConfig.NAME} profile picture",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                        } else {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = DeveloperConfig.INITIALS,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = DeveloperConfig.NAME,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = DeveloperConfig.ROLE,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Contact Rows
            SupportContactRowCard(
                label = "Phone / Support",
                value = DeveloperConfig.PHONE,
                icon = Icons.Filled.Phone,
                onTapValue = {
                    launchExternalUri(context, Intent.ACTION_DIAL, "tel:${DeveloperConfig.PHONE}")
                },
                onCopy = { copyWithToast(context, "Phone", DeveloperConfig.PHONE) },
                testTagPrefix = "support_phone"
            )

            Spacer(modifier = Modifier.height(10.dp))

            SupportContactRowCard(
                label = "Phone (China)",
                value = DeveloperConfig.PHONE_CHINA,
                icon = Icons.Filled.Phone,
                onTapValue = {
                    launchExternalUri(context, Intent.ACTION_DIAL, "tel:${DeveloperConfig.PHONE_CHINA}")
                },
                onCopy = { copyWithToast(context, "China Phone", DeveloperConfig.PHONE_CHINA) },
                testTagPrefix = "support_phone_china"
            )

            Spacer(modifier = Modifier.height(10.dp))

            SupportContactRowCard(
                label = "Email",
                value = DeveloperConfig.EMAIL_PRIMARY,
                icon = Icons.Filled.Email,
                onTapValue = {
                    launchExternalUri(context, Intent.ACTION_SENDTO, "mailto:${DeveloperConfig.EMAIL_PRIMARY}")
                },
                onCopy = { copyWithToast(context, "Email", DeveloperConfig.EMAIL_PRIMARY) },
                testTagPrefix = "support_email_primary"
            )

            Spacer(modifier = Modifier.height(10.dp))

            SupportContactRowCard(
                label = "Email",
                value = DeveloperConfig.EMAIL_SECONDARY,
                icon = Icons.Filled.Email,
                onTapValue = {
                    launchExternalUri(context, Intent.ACTION_SENDTO, "mailto:${DeveloperConfig.EMAIL_SECONDARY}")
                },
                onCopy = { copyWithToast(context, "Email", DeveloperConfig.EMAIL_SECONDARY) },
                testTagPrefix = "support_email_secondary"
            )
        }
    }
}

@Composable
private fun SupportContactRowCard(
    label: String,
    value: String,
    icon: ImageVector,
    onTapValue: () -> Unit,
    onCopy: () -> Unit,
    testTagPrefix: String
) {
    JimiCard(
        onClick = onTapValue,
        contentPadding = 12.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_row")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            TextButton(
                onClick = onCopy,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .heightIn(min = JimiTokens.MinTouchTarget)
                    .testTag("${testTagPrefix}_copy")
            ) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = "Copy $label",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Copy",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

private fun copyWithToast(context: Context, label: String, value: String) {
    runCatching {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, value))
        Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
    }
}

private fun launchExternalUri(context: Context, action: String, uriString: String) {
    runCatching {
        val intent = Intent(action, uriString.toUri()).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

private suspend fun loadAvatarBitmap(urlString: String): Bitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            connectTimeout = 4000
            readTimeout = 4000
            doInput = true
            instanceFollowRedirects = true
        }
        try {
            if (conn.responseCode in 200..299) {
                conn.inputStream.use { stream -> BitmapFactory.decodeStream(stream) }
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()
}
