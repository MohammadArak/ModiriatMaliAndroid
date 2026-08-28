package com.personal.financemanager.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.financemanager.ui.theme.FinanceSizes
import com.personal.financemanager.ui.theme.FinanceSpacing
import com.personal.financemanager.ui.theme.FinanceThemeTokens

internal enum class FinanceTone {
    PRIMARY,
    SUCCESS,
    WARNING,
    ERROR,
    INFO,
    NEUTRAL
}

private data class FinanceTonePalette(
    val container: Color,
    val content: Color
)

@Composable
private fun financeTonePalette(tone: FinanceTone): FinanceTonePalette {
    val semantic = FinanceThemeTokens.colors
    return when (tone) {
        FinanceTone.PRIMARY -> FinanceTonePalette(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )
        FinanceTone.SUCCESS -> FinanceTonePalette(
            semantic.successContainer,
            semantic.onSuccessContainer
        )
        FinanceTone.WARNING -> FinanceTonePalette(
            semantic.warningContainer,
            semantic.onWarningContainer
        )
        FinanceTone.ERROR -> FinanceTonePalette(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer
        )
        FinanceTone.INFO -> FinanceTonePalette(
            semantic.infoContainer,
            semantic.onInfoContainer
        )
        FinanceTone.NEUTRAL -> FinanceTonePalette(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
internal fun FinanceIconTile(
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tone: FinanceTone = FinanceTone.PRIMARY
) {
    val palette = financeTonePalette(tone)
    Surface(
        modifier = modifier.size(FinanceSizes.iconTile),
        shape = MaterialTheme.shapes.medium,
        color = palette.container,
        tonalElevation = 0.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = palette.content,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
internal fun FinanceStatusPill(
    text: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tone: FinanceTone = FinanceTone.NEUTRAL,
    onClick: (() -> Unit)? = null
) {
    val palette = financeTonePalette(tone)
    val interaction = if (onClick != null) {
        Modifier.clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }
    Surface(
        modifier = modifier
            .then(interaction)
            .heightIn(min = 40.dp),
        shape = CircleShape,
        color = palette.container
    ) {
        Row(
            modifier = Modifier.padding(horizontal = FinanceSpacing.sm, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.content,
                modifier = Modifier.size(17.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Default Material 3 content container.
 *
 * Cards are intentionally low-elevation and use shape + tonal contrast instead
 * of heavy borders/shadows. This keeps dense financial screens calm.
 */
@Composable
internal fun FinanceCard(
    modifier: Modifier = Modifier,
    containerColor: Color? = null,
    borderColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(FinanceSpacing.md),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val interaction = if (onClick != null) {
        Modifier.clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }
    val border = borderColor?.let { BorderStroke(1.dp, it) }
    Surface(
        modifier = modifier.then(interaction),
        shape = MaterialTheme.shapes.large,
        color = containerColor ?: FinanceThemeTokens.colors.elevatedCard,
        border = border,
        tonalElevation = if (containerColor == null) 1.dp else 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}
