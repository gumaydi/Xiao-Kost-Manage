package id.xiaosystems.kostmanage.core.ui.components

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import id.xiaosystems.kostmanage.core.files.LocalImageStore
import id.xiaosystems.kostmanage.core.money.RupiahMoney
import id.xiaosystems.kostmanage.core.time.BillingCycle
import id.xiaosystems.kostmanage.core.ui.theme.KostColors
import id.xiaosystems.kostmanage.core.ui.theme.KostDimens
import id.xiaosystems.kostmanage.core.ui.theme.KostMonoFontFamily
import id.xiaosystems.kostmanage.core.ui.theme.KostOpenSansFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun KostBlueHeader(
    title: String,
    subtitle: String? = null,
    showOfflinePill: Boolean = false,
    onBack: (() -> Unit)? = null,
    extraBottomPadding: Boolean = false
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(KostColors.HeaderGradient)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(
                start = KostDimens.Space16,
                end = KostDimens.Space16,
                top = KostDimens.Space12,
                bottom = if (extraBottomPadding) 36.dp else KostDimens.Space16
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(KostDimens.MinTouchTarget)
                        .padding(end = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Kembali",
                        tint = Color.White
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    modifier = Modifier.semantics { heading() }
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.92f)
                    )
                }
            }
        }
    }
}

@Composable
fun HeaderOutlineActionButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .defaultMinSize(minHeight = KostDimens.MinTouchTarget)
            .padding(vertical = 4.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.14f))
                .border(1.2.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun KostCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(KostDimens.Space16),
    content: @Composable ColumnScope.() -> Unit
) {
    val cardModifier = if (onClick != null) {
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KostDimens.CardRadius))
            .clickable(onClick = onClick)
    } else {
        modifier.fillMaxWidth()
    }
    Card(
        modifier = cardModifier,
        shape = RoundedCornerShape(KostDimens.CardRadius),
        colors = CardDefaults.cardColors(containerColor = KostColors.Surface),
        border = BorderStroke(1.dp, KostColors.Border),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun OutlinedPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 36.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = KostColors.Surface,
        border = BorderStroke(1.dp, KostColors.Primary)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = KostColors.Primary
            )
        }
    }
}

data class GroupedMenuItemData(
    val icon: ImageVector,
    val title: String,
    val subtitle: String? = null,
    val trailingBadge: String? = null,
    val iconTint: Color = KostColors.PrimaryDark,
    val iconBg: Color = KostColors.PrimarySoft,
    val onClick: () -> Unit
)

@Composable
fun GroupedMenuCard(
    items: List<GroupedMenuItemData>,
    modifier: Modifier = Modifier
) {
    KostCard(
        modifier = modifier,
        contentPadding = PaddingValues(0.dp)
    ) {
        items.forEachIndexed { index, item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = item.onClick)
                    .defaultMinSize(minHeight = 58.dp)
                    .padding(horizontal = KostDimens.Space16, vertical = KostDimens.Space12),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(KostDimens.Space12)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(item.iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = item.iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = KostColors.TextPrimary
                    )
                    if (!item.subtitle.isNullOrBlank()) {
                        Text(
                            text = item.subtitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = KostColors.TextSecondary
                        )
                    }
                }
                if (!item.trailingBadge.isNullOrBlank()) {
                    Text(
                        text = item.trailingBadge,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = KostColors.PrimaryDark
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = KostColors.TextSecondary
                )
            }
            if (index < items.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = KostDimens.Space16),
                    color = KostColors.Divider
                )
            }
        }
    }
}

@Composable
fun MetricSplitRow(
    leftLabel: String,
    leftValue: String,
    rightLabel: String,
    rightValue: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(KostColors.SuccessBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowDownward,
                    contentDescription = null,
                    tint = KostColors.Success,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(leftLabel, style = MaterialTheme.typography.labelMedium)
                Text(
                    leftValue,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = KostColors.TextPrimary
                )
            }
        }

        Box(
            modifier = Modifier
                .width(1.dp)
                .height(34.dp)
                .background(KostColors.Divider)
        )

        Row(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(KostColors.AccentAmberBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowUpward,
                    contentDescription = null,
                    tint = KostColors.AccentAmber,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(rightLabel, style = MaterialTheme.typography.labelMedium)
                Text(
                    rightValue,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = KostColors.TextPrimary
                )
            }
        }
    }
}

@Composable
fun CodeCircleAvatar(
    code: String,
    tone: BadgeTone = BadgeTone.INFO,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (tone) {
        BadgeTone.SUCCESS -> KostColors.SuccessBg to KostColors.Success
        BadgeTone.WARNING -> KostColors.WarningBg to KostColors.Warning
        BadgeTone.DANGER -> KostColors.DangerBg to KostColors.Danger
        BadgeTone.NEUTRAL -> KostColors.Background to KostColors.TextSecondary
        BadgeTone.INFO -> KostColors.PrimarySoft to KostColors.PrimaryDark
    }
    Box(
        modifier = modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = code.take(4),
            style = MaterialTheme.typography.labelMedium,
            fontFamily = KostMonoFontFamily,
            fontWeight = FontWeight.Bold,
            color = fg,
            maxLines = 1
        )
    }
}

enum class BadgeTone {
    SUCCESS,
    WARNING,
    DANGER,
    INFO,
    NEUTRAL
}

@Composable
fun StatusBadge(
    label: String,
    tone: BadgeTone,
    modifier: Modifier = Modifier
) {
    val (bg, fg, icon) = when (tone) {
        BadgeTone.SUCCESS -> Triple(KostColors.SuccessBg, KostColors.Success, Icons.Rounded.CheckCircle)
        BadgeTone.WARNING -> Triple(KostColors.WarningBg, KostColors.Warning, Icons.Rounded.Schedule)
        BadgeTone.DANGER -> Triple(KostColors.DangerBg, KostColors.Danger, Icons.Rounded.ErrorOutline)
        BadgeTone.INFO -> Triple(KostColors.PrimarySoft, KostColors.PrimaryDark, Icons.Rounded.Info)
        BadgeTone.NEUTRAL -> Triple(KostColors.Background, KostColors.TextSecondary, Icons.Rounded.Info)
    }
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = fg
            )
        }
    }
}

data class QuickActionItem(
    val label: String,
    val icon: ImageVector,
    val iconTint: Color = KostColors.PrimaryDark,
    val iconBg: Color = KostColors.PrimarySoft,
    val onClick: () -> Unit
)

@Composable
fun QuickActionGrid(
    items: List<QuickActionItem>,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(KostDimens.Space8)
    ) {
        items.forEach { item ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(KostDimens.FieldRadius))
                    .clickable(onClick = item.onClick)
                    .defaultMinSize(minHeight = KostDimens.MinTouchTarget)
                    .padding(vertical = KostDimens.Space8, horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(item.iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        tint = item.iconTint,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = KostColors.TextPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    disabledReason: String? = null
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Button(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = KostDimens.MinTouchTarget),
            shape = RoundedCornerShape(KostDimens.ButtonRadius),
            colors = ButtonDefaults.buttonColors(
                containerColor = KostColors.Primary,
                contentColor = Color.White
            )
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
        if (!enabled && !disabledReason.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = disabledReason,
                style = MaterialTheme.typography.labelMedium,
                color = KostColors.TextSecondary
            )
        }
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = KostDimens.MinTouchTarget),
        shape = RoundedCornerShape(KostDimens.ButtonRadius),
        border = BorderStroke(1.dp, KostColors.Primary),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = KostColors.PrimaryDark)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(vertical = 4.dp)
        )
    }
}

@Composable
fun OfflineNoticeBanner(
    text: String,
    modifier: Modifier = Modifier,
    tone: BadgeTone = BadgeTone.INFO
) {
    val (bg, fg) = when (tone) {
        BadgeTone.WARNING -> KostColors.WarningBg to KostColors.Warning
        BadgeTone.DANGER -> KostColors.DangerBg to KostColors.Danger
        else -> KostColors.PrimarySoft to KostColors.PrimaryDark
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = bg,
        shape = RoundedCornerShape(KostDimens.FieldRadius)
    ) {
        Row(
            modifier = Modifier.padding(KostDimens.Space12),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(KostDimens.Space8)
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = fg
            )
        }
    }
}

@Composable
fun RupiahAmountField(
    label: String,
    digitsValue: String,
    onDigitsChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    errorText: String? = null,
    helperText: String? = null
) {
    val parsed = RupiahMoney.parseRupiahInput(digitsValue)
    Column(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = digitsValue,
            onValueChange = { raw ->
                val clean = raw.filter { it.isDigit() }.take(13)
                onDigitsChange(clean)
            },
            label = { Text(label) },
            prefix = { Text("Rp ", fontWeight = FontWeight.SemiBold) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            isError = errorText != null,
            shape = RoundedCornerShape(KostDimens.FieldRadius),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = KostColors.Primary,
                unfocusedBorderColor = KostColors.Border,
                focusedContainerColor = KostColors.Surface,
                unfocusedContainerColor = KostColors.Surface
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(4.dp))
        if (errorText != null) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.labelMedium,
                color = KostColors.Danger
            )
        } else if (parsed != null) {
            Text(
                text = "Terbaca: ${RupiahMoney.formatRupiah(parsed)}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = KostColors.PrimaryDark
            )
        } else if (!helperText.isNullOrBlank()) {
            Text(
                text = helperText,
                style = MaterialTheme.typography.labelMedium,
                color = KostColors.TextSecondary
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerField(
    label: String,
    selectedDate: LocalDate,
    onDateSelected: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    var showDialog by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = KostDimens.MinTouchTarget)
            .clip(RoundedCornerShape(KostDimens.FieldRadius))
            .clickable { showDialog = true },
        shape = RoundedCornerShape(KostDimens.FieldRadius),
        color = KostColors.Surface,
        border = BorderStroke(1.dp, KostColors.Border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = KostColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = BillingCycle.formatDateId(selectedDate),
                    style = MaterialTheme.typography.bodyLarge,
                    color = KostColors.TextPrimary
                )
            }
            Icon(
                imageVector = Icons.Rounded.CalendarMonth,
                contentDescription = "Pilih $label",
                tint = KostColors.PrimaryDark
            )
        }
    }

    if (showDialog) {
        val initialMillis = selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val state = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = state.selectedDateMillis
                        if (millis != null) {
                            val chosen = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            onDateSelected(chosen)
                        }
                        showDialog = false
                    }
                ) {
                    Text("Pilih")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("Batal")
                }
            }
        ) {
            DatePicker(state = state)
        }
    }
}

@Composable
fun NavigationListRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    KostCard(modifier = modifier, onClick = onClick) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = KostDimens.MinTouchTarget),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(KostDimens.Space12)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(KostColors.PrimarySoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = KostColors.PrimaryDark
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = KostColors.TextSecondary
            )
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    KostCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = KostDimens.Space12),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(KostColors.PrimarySoft)
                    .border(1.dp, KostColors.PrimarySoftBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = KostColors.PrimaryDark,
                    modifier = Modifier.size(30.dp)
                )
            }
            Spacer(modifier = Modifier.height(KostDimens.Space16))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = KostDimens.Space8)
            )
            Spacer(modifier = Modifier.height(KostDimens.Space8))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = KostDimens.Space8)
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(KostDimens.Space16))
                PrimaryButton(text = actionLabel, onClick = onAction)
            }
        }
    }
}

@Composable
fun ConfirmDestructiveDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(KostDimens.CardRadius),
            color = KostColors.Surface,
            border = BorderStroke(1.dp, KostColors.Border),
            tonalElevation = 4.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(KostColors.Danger)
                        .padding(horizontal = KostDimens.Space16, vertical = 14.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                }
                Column(
                    modifier = Modifier.padding(KostDimens.Space16),
                    verticalArrangement = Arrangement.spacedBy(KostDimens.Space12)
                ) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = KostColors.TextPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(KostDimens.Space8)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = KostDimens.MinTouchTarget),
                            shape = RoundedCornerShape(KostDimens.ButtonRadius),
                            border = BorderStroke(1.dp, KostColors.Border)
                        ) {
                            Text("Batal", color = KostColors.TextPrimary)
                        }
                        Button(
                            onClick = onConfirm,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = KostDimens.MinTouchTarget),
                            shape = RoundedCornerShape(KostDimens.ButtonRadius),
                            colors = ButtonDefaults.buttonColors(containerColor = KostColors.Danger)
                        ) {
                            Text(confirmText, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun KeyValueRow(
    label: String,
    value: String,
    valueColor: Color = KostColors.TextPrimary,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
            color = if (bold) KostColors.TextPrimary else KostColors.TextSecondary,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = if (bold) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = valueColor
        )
    }
}

@Composable
fun CashierAmountCard(
    label: String,
    digitsValue: String,
    onDigitsChange: (String) -> Unit,
    maxAmount: Long,
    errorText: String? = null,
    helperText: String? = null,
    modifier: Modifier = Modifier
) {
    val parsed = RupiahMoney.parseRupiahInput(digitsValue)
    val suggestions = remember(maxAmount) {
        if (maxAmount <= 0L) {
            emptyList()
        } else {
            val result = mutableListOf<Pair<String, Long>>()
            val seen = mutableSetOf<Long>()
            result += "Lunas" to maxAmount
            seen += maxAmount
            val half = (maxAmount / 2L / 1000L) * 1000L
            if (half >= 10_000L && half < maxAmount && seen.add(half)) {
                result += "50% (${RupiahMoney.formatRupiah(half)})" to half
            }
            listOf(100_000L, 250_000L, 500_000L, 1_000_000L).forEach { preset ->
                if (preset < maxAmount && seen.add(preset)) {
                    result += RupiahMoney.formatRupiah(preset) to preset
                }
            }
            result
        }
    }

    KostCard(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = KostColors.TextSecondary
        )
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(KostColors.PrimarySoft)
                    .border(1.dp, KostColors.PrimarySoftBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Rp",
                    style = MaterialTheme.typography.labelLarge,
                    fontFamily = KostOpenSansFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = KostColors.PrimaryDark
                )
            }

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (digitsValue.isEmpty()) {
                    Text(
                        text = "0",
                        fontFamily = KostOpenSansFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 27.sp,
                        lineHeight = 32.sp,
                        color = KostColors.TextSecondary.copy(alpha = 0.4f)
                    )
                }
                BasicTextField(
                    value = digitsValue,
                    onValueChange = { raw ->
                        onDigitsChange(raw.filter { it.isDigit() }.take(13))
                    },
                    textStyle = TextStyle(
                        fontFamily = KostOpenSansFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 27.sp,
                        lineHeight = 32.sp,
                        color = KostColors.TextPrimary
                    ),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    cursorBrush = SolidColor(KostColors.Primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(if (errorText != null) KostColors.Danger else KostColors.Primary)
        )
        Spacer(modifier = Modifier.height(8.dp))

        val isError = errorText != null
        val feedbackText = when {
            errorText != null -> errorText
            parsed != null -> "Terbaca: ${RupiahMoney.formatRupiah(parsed)}"
            !helperText.isNullOrBlank() -> helperText
            else -> null
        }
        if (feedbackText != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (isError) Icons.Rounded.ErrorOutline else Icons.Rounded.Info,
                    contentDescription = null,
                    tint = if (isError) KostColors.Danger else KostColors.PrimaryDark,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = feedbackText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isError) KostColors.Danger else KostColors.PrimaryDark
                )
            }
        }

        if (suggestions.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                suggestions.forEach { (chipLabel, amt) ->
                    val selected = parsed == amt
                    Surface(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 36.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { onDigitsChange(amt.toString()) },
                        shape = RoundedCornerShape(20.dp),
                        color = if (selected) KostColors.PrimarySoft else KostColors.Background,
                        border = BorderStroke(1.dp, if (selected) KostColors.Primary else KostColors.Border)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = chipLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) KostColors.PrimaryDark else KostColors.TextPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TicketDashedDivider(modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
    ) {
        drawLine(
            color = KostColors.Border,
            start = Offset(0f, 0f),
            end = Offset(size.width, 0f),
            strokeWidth = 2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
        )
    }
}

@Composable
fun MoneyHeroText(amount: Long, color: Color = KostColors.TextPrimary) {
    Text(
        text = RupiahMoney.formatRupiah(amount),
        fontFamily = KostOpenSansFontFamily,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        fontWeight = FontWeight.Bold,
        color = color
    )
}

@Composable
fun StoredPhotoThumbnail(
    storedPath: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val context = LocalContext.current
    var bitmap by remember(storedPath) { mutableStateOf<Bitmap?>(null) }
    androidx.compose.runtime.LaunchedEffect(storedPath) {
        bitmap = withContext(Dispatchers.IO) {
            LocalImageStore.loadBitmap(context, storedPath, maxDimension = 900)
        }
    }
    val bmp = bitmap
    if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier.background(KostColors.Background),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.PhotoLibrary,
                contentDescription = contentDescription,
                tint = KostColors.TextSecondary
            )
        }
    }
}

@Composable
fun ProofPhotoPickerCard(
    title: String,
    subtitle: String,
    storedPath: String,
    category: String,
    onPathChanged: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScopeCompat()
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var showFullscreen by remember { mutableStateOf(false) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                LocalImageStore.persistFromUri(context, uri, category)
            }
            if (saved != null) {
                onPathChanged(saved)
            } else {
                onShowMessage("Gagal membaca file gambar.")
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { captured ->
        val file = pendingCameraFile
        pendingCameraFile = null
        if (!captured || file == null) {
            runCatching { file?.delete() }
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                LocalImageStore.persistFromFile(context, file, category)
            }
            if (saved != null) {
                onPathChanged(saved)
            } else {
                onShowMessage("Gagal memproses foto kamera.")
            }
        }
    }

    KostCard {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(2.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = KostColors.TextSecondary)
        Spacer(modifier = Modifier.height(10.dp))

        if (storedPath.isNotBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, KostColors.Border, RoundedCornerShape(12.dp))
                    .clickable { showFullscreen = true }
            ) {
                StoredPhotoThumbnail(
                    storedPath = storedPath,
                    contentDescription = title,
                    modifier = Modifier.fillMaxSize()
                )
                IconButton(
                    onClick = { onPathChanged("") },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Hapus gambar",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val tempFile = LocalImageStore.createTempCameraFile(context)
                    pendingCameraFile = tempFile
                    cameraLauncher.launch(LocalImageStore.getUriForFile(context, tempFile))
                },
                shape = RoundedCornerShape(KostDimens.ButtonRadius),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = KostDimens.MinTouchTarget)
            ) {
                Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Ambil Foto", style = MaterialTheme.typography.labelLarge)
            }
            OutlinedButton(
                onClick = { galleryLauncher.launch("image/*") },
                shape = RoundedCornerShape(KostDimens.ButtonRadius),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = KostDimens.MinTouchTarget)
            ) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Pilih Galeri", style = MaterialTheme.typography.labelLarge)
            }
        }
    }

    if (showFullscreen && storedPath.isNotBlank()) {
        FullscreenPhotoDialog(
            storedPath = storedPath,
            title = title,
            onDismiss = { showFullscreen = false }
        )
    }
}

@Composable
private fun rememberCoroutineScopeCompat() = androidx.compose.runtime.rememberCoroutineScope()

@Composable
fun FullscreenPhotoDialog(
    storedPath: String,
    title: String,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = KostColors.Surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup")
                    }
                }
                StoredPhotoThumbnail(
                    storedPath = storedPath,
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            }
        }
    }
}
