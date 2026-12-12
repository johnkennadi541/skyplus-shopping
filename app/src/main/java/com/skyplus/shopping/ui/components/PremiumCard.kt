package com.skyplus.shopping.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.skyplus.shopping.ui.theme.SkyElevation
import com.skyplus.shopping.ui.theme.SkySpacing

/**
 * The one card container.
 *
 * Everything that used to be a Material Card is a PremiumCard: 24 dp radius, the surface colour, no
 * border, and a shadow only at rest. A card is a container, not a decoration — if a screen needs the
 * card to shout, it uses [HeroCard] instead.
 *
 * [accent] draws a 3 dp bar along the top edge. It exists for the one card per screen that carries a
 * state (over budget, offline), not for decoration.
 */
@Composable
fun PremiumCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    accent: Color? = null,
    contentPadding: PaddingValues = PaddingValues(SkySpacing.lg),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = containerColor,
            contentColor = contentColor,
            shadowElevation = SkyElevation.Resting
        ) {
            CardBody(accent, contentPadding, content)
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = containerColor,
            contentColor = contentColor,
            shadowElevation = SkyElevation.Resting
        ) {
            CardBody(accent, contentPadding, content)
        }
    }
}

@Composable
private fun CardBody(
    accent: Color?,
    contentPadding: PaddingValues,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (accent != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(accent)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content
        )
    }
}
