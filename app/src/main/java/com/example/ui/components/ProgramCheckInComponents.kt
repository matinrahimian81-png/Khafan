package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.ProgramEntity
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberBg
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusGreenBg
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusRedBg

@Composable
fun ProgramCapacityBanner(
    registeredCount: Int,
    capacity: Int,
    modifier: Modifier = Modifier
) {
    val safeCapacity = capacity.coerceAtLeast(1)
    val remaining = (safeCapacity - registeredCount).coerceAtLeast(0)
    val isFull = remaining == 0
    val progress = (registeredCount.toFloat() / safeCapacity.toFloat()).coerceIn(0f, 1f)

    val accentColor = when {
        isFull -> StatusRed
        progress >= 0.8f -> StatusAmber
        else -> MaterialTheme.colorScheme.primary
    }
    val statusText = if (isFull) "تکمیل ظرفیت" else "${remaining.toPersianDigits()} نفر باقی‌مانده"
    val statusBg = when {
        isFull -> StatusRedBg
        progress >= 0.8f -> StatusAmberBg
        else -> StatusGreenBg
    }
    val statusTextColor = when {
        isFull -> StatusRed
        progress >= 0.8f -> StatusAmber
        else -> StatusGreen
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Groups,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "ظرفیت: ${safeCapacity.toPersianDigits()} نفر  •  ثبت‌شده: ${registeredCount.toPersianDigits()} نفر",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                StatusPill(
                    label = statusText,
                    textColor = statusTextColor,
                    backgroundColor = statusBg
                )
            }
            LinearProgressIndicator(
                progress = { progress },
                color = accentColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
            )
        }
    }
}

@Composable
fun ProgramCheckInDialog(
    program: ProgramEntity,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val safeCapacity = program.capacity.coerceAtLeast(1)
    val remaining = (safeCapacity - program.registeredCount).coerceAtLeast(0)
    val isFull = remaining == 0 && !program.userCheckedIn
    val progress = (program.registeredCount.toFloat() / safeCapacity.toFloat()).coerceIn(0f, 1f)

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = when {
                    isFull -> Icons.Default.WarningAmber
                    program.userCheckedIn -> Icons.Default.CheckCircle
                    else -> Icons.Default.EventAvailable
                },
                contentDescription = null,
                tint = when {
                    isFull -> StatusRed
                    program.userCheckedIn -> StatusGreen
                    else -> MaterialTheme.colorScheme.primary
                },
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = when {
                    isFull -> "تکمیل ظرفیت برنامه"
                    program.userCheckedIn -> "وضعیت حضور شما"
                    else -> "تأیید ثبت حضور در برنامه"
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = program.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${program.dateFa} • ${program.timeFa}\n${program.location}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Prominent 3-stat capacity box
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CapacityStatBox(
                        label = "محدودیت ظرفیت",
                        value = "${safeCapacity.toPersianDigits()} نفر",
                        color = MaterialTheme.colorScheme.primary,
                        bg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.weight(1f)
                    )
                    CapacityStatBox(
                        label = "ثبت‌نام‌شده",
                        value = "${program.registeredCount.toPersianDigits()} نفر",
                        color = StatusAmber,
                        bg = StatusAmberBg,
                        modifier = Modifier.weight(1f)
                    )
                    CapacityStatBox(
                        label = "باقی‌مانده",
                        value = "${remaining.toPersianDigits()} نفر",
                        color = if (remaining == 0) StatusRed else StatusGreen,
                        bg = if (remaining == 0) StatusRedBg else StatusGreenBg,
                        modifier = Modifier.weight(1f)
                    )
                }

                LinearProgressIndicator(
                    progress = { progress },
                    color = if (remaining == 0) StatusRed else MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                )

                Text(
                    text = when {
                        isFull -> "متأسفانه ظرفیت این برنامه (${safeCapacity.toPersianDigits()} نفر) تکمیل شده است و امکان ثبت حضور جدید وجود ندارد."
                        program.userCheckedIn -> "حضور شما قبلاً ثبت شده است. تا این لحظه ${program.registeredCount.toPersianDigits()} نفر از ظرفیت ${safeCapacity.toPersianDigits()} نفره ثبت‌نام کرده‌اند. آیا مایل به لغو حضور هستید؟"
                        else -> "تا این لحظه ${program.registeredCount.toPersianDigits()} نفر از سقف ${safeCapacity.toPersianDigits()} نفر حضور خود را ثبت کرده‌اند. پس از تأیید، تعداد به ${(program.registeredCount + 1).toPersianDigits()} نفر می‌رسد."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            if (!isFull) {
                Button(
                    onClick = onConfirm,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (program.userCheckedIn) StatusRed else StatusGreen,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("confirm_program_checkin_button")
                ) {
                    Text(if (program.userCheckedIn) "لغو ثبت حضور" else "تأیید و ثبت حضور")
                }
            } else {
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("full_program_ok_button")
                ) {
                    Text("متوجه شدم")
                }
            }
        },
        dismissButton = {
            if (!isFull) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("cancel_program_checkin_button")
                ) {
                    Text("انصراف")
                }
            }
        }
    )
}

@Composable
private fun CapacityStatBox(
    label: String,
    value: String,
    color: Color,
    bg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = bg
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = color,
                textAlign = TextAlign.Center
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}
