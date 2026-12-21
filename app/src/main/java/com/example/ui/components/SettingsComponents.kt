package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Single-line, non-wrapping Material 3 option chip with guaranteed 48.dp touch target
 * and crisp contrast in both Light and Dark themes.
 */
@Composable
fun OptionChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  selectedContainerColor: Color = MaterialTheme.colorScheme.primary,
  selectedContentColor: Color = MaterialTheme.colorScheme.onPrimary
) {
  Surface(
    onClick = onClick,
    modifier = modifier
      .minimumInteractiveComponentSize()
      .heightIn(min = 38.dp),
    shape = RoundedCornerShape(12.dp),
    color = if (selected) selectedContainerColor else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    border = BorderStroke(
      width = 1.dp,
      color = if (selected) selectedContainerColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    )
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
      Text(
        text = label,
        color = if (selected) selectedContentColor else MaterialTheme.colorScheme.onSurface,
        fontSize = 12.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center
      )
    }
  }
}

/**
 * Clean numeric stepper using proper Remove (-) and Add (+) icons,
 * 48.dp interactive touch targets, and generous value spacing.
 */
@Composable
fun CompactStepper(
  valueText: String,
  onDecrement: () -> Unit,
  onIncrement: () -> Unit,
  decrementEnabled: Boolean = true,
  incrementEnabled: Boolean = true,
  decrementDescription: String = "Decrease",
  incrementDescription: String = "Increase",
  valueColor: Color = MaterialTheme.colorScheme.primary
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(2.dp)
  ) {
    IconButton(
      onClick = onDecrement,
      enabled = decrementEnabled
    ) {
      Box(
        modifier = Modifier
          .size(34.dp)
          .clip(CircleShape)
          .background(
            if (decrementEnabled) MaterialTheme.colorScheme.surfaceVariant
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
          ),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = Icons.Default.Remove,
          contentDescription = decrementDescription,
          tint = if (decrementEnabled) MaterialTheme.colorScheme.onSurface
          else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
          modifier = Modifier.size(18.dp)
        )
      }
    }

    Text(
      text = valueText,
      fontSize = 16.sp,
      fontWeight = FontWeight.Bold,
      color = valueColor,
      maxLines = 1,
      textAlign = TextAlign.Center,
      modifier = Modifier.widthIn(min = 28.dp)
    )

    IconButton(
      onClick = onIncrement,
      enabled = incrementEnabled
    ) {
      Box(
        modifier = Modifier
          .size(34.dp)
          .clip(CircleShape)
          .background(
            if (incrementEnabled) MaterialTheme.colorScheme.surfaceVariant
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
          ),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = Icons.Default.Add,
          contentDescription = incrementDescription,
          tint = if (incrementEnabled) MaterialTheme.colorScheme.onSurface
          else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
          modifier = Modifier.size(18.dp)
        )
      }
    }
  }
}

@Composable
fun SettingsSectionHeader(
  title: String,
  icon: ImageVector
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.padding(top = 6.dp, bottom = 6.dp)
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.primary,
      modifier = Modifier.size(20.dp)
    )
    Spacer(modifier = Modifier.width(8.dp))
    Text(
      text = title,
      fontSize = 16.sp,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.onBackground
    )
  }
}

fun formatSpeedLabel(speed: Float): String = when {
  kotlin.math.abs(speed - 1.0f) < 0.01f -> "1x"
  kotlin.math.abs(speed - 1.25f) < 0.01f -> "1.25x"
  kotlin.math.abs(speed - 1.5f) < 0.01f -> "1.5x"
  kotlin.math.abs(speed - 2.0f) < 0.01f -> "2x"
  kotlin.math.abs(speed - 3.0f) < 0.01f -> "3x"
  else -> "${speed}x"
}
