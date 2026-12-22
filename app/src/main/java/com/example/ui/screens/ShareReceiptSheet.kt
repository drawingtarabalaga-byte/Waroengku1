package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.i18n.AppStrings
import com.example.data.model.AppLanguage
import com.example.data.model.CartItem
import com.example.data.model.SharePriceMode
import com.example.data.model.WarungProfile
import com.example.ui.theme.JetBrainsMono
import com.example.util.ReceiptShareUtil

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareReceiptSheet(
    strings: AppStrings,
    language: AppLanguage,
    profile: WarungProfile?,
    cartItems: List<CartItem>,
    onDismiss: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var priceMode by remember { mutableStateOf(SharePriceMode.WITH_PRICES) }

    val previewText = remember(profile, cartItems, priceMode, strings, language) {
        ReceiptShareUtil.buildReceiptText(
            profile = profile,
            items = cartItems,
            priceMode = priceMode,
            strings = strings,
            languageCode = language.code
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = strings.shareSheetTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = strings.shareSheetSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 2 Explicit Price Mode Options
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilterChip(
                    selected = priceMode == SharePriceMode.WITH_PRICES,
                    onClick = { priceMode = SharePriceMode.WITH_PRICES },
                    label = { Text(strings.shareWithPrice) },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("share_mode_with_price")
                )
                FilterChip(
                    selected = priceMode == SharePriceMode.WITHOUT_PRICES,
                    onClick = { priceMode = SharePriceMode.WITHOUT_PRICES },
                    label = { Text(strings.shareWithoutPrice) },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("share_mode_without_price")
                )
            }

            // Thermal Receipt Live Preview
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = strings.sharePreviewTitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            // Share Action Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ShareOptionTile(
                    icon = Icons.Rounded.Chat,
                    label = strings.shareViaWhatsApp,
                    highlight = true,
                    onClick = {
                        runCatching {
                            ReceiptShareUtil.shareToWhatsApp(context, previewText, strings.shareSheetTitle)
                        }.onFailure { onShowMessage(strings.msgNoAppFound) }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("share_whatsapp_button")
                )
                ShareOptionTile(
                    icon = Icons.Rounded.Share,
                    label = strings.shareViaText,
                    onClick = {
                        runCatching {
                            ReceiptShareUtil.shareText(context, previewText, strings.shareSheetTitle)
                        }.onFailure { onShowMessage(strings.msgNoAppFound) }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("share_text_button")
                )
                ShareOptionTile(
                    icon = Icons.Rounded.ContentCopy,
                    label = strings.shareCopyText,
                    onClick = {
                        ReceiptShareUtil.copyTextToClipboard(context, strings.appName, previewText)
                        onShowMessage(strings.msgCopied)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("share_copy_button")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ShareOptionTile(
                    icon = Icons.Rounded.Image,
                    label = strings.shareAsImage,
                    onClick = {
                        ReceiptShareUtil.shareImageReceipt(
                            context = context,
                            profile = profile,
                            items = cartItems,
                            priceMode = priceMode,
                            strings = strings,
                            languageCode = language.code,
                            chooserTitle = strings.shareSheetTitle
                        ).onFailure { onShowMessage(strings.msgShareError) }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("share_image_button")
                )
                ShareOptionTile(
                    icon = Icons.Rounded.PictureAsPdf,
                    label = strings.shareAsPdf,
                    onClick = {
                        ReceiptShareUtil.sharePdfReceipt(
                            context = context,
                            profile = profile,
                            items = cartItems,
                            priceMode = priceMode,
                            strings = strings,
                            languageCode = language.code,
                            chooserTitle = strings.shareSheetTitle
                        ).onFailure { onShowMessage(strings.msgShareError) }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("share_pdf_button")
                )
                ShareOptionTile(
                    icon = Icons.Rounded.Description,
                    label = strings.shareAsTxt,
                    onClick = {
                        ReceiptShareUtil.shareTxtFile(
                            context = context,
                            text = previewText,
                            chooserTitle = strings.shareSheetTitle
                        ).onFailure { onShowMessage(strings.msgShareError) }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("share_txt_button")
                )
            }

            // Dedicated Print Button
            Surface(
                onClick = {
                    ReceiptShareUtil.printReceipt(
                        context = context,
                        profile = profile,
                        items = cartItems,
                        priceMode = priceMode,
                        strings = strings,
                        languageCode = language.code
                    ).onFailure { onShowMessage(strings.msgShareError) }
                },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("share_print_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Print,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = strings.sharePrint,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun ShareOptionTile(
    icon: ImageVector,
    label: String,
    highlight: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (highlight) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 1.dp,
            color = if (highlight) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (highlight) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (highlight) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }
    }
}
