package com.skyplus.shopping.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.skyplus.shopping.R
import com.skyplus.shopping.ui.theme.BrandChampagne
import com.skyplus.shopping.ui.theme.BrandDeepNavy
import com.skyplus.shopping.ui.theme.ChatColors
import com.skyplus.shopping.ui.theme.SkyGradient
import com.skyplus.shopping.ui.theme.SkySpacing

/**
 * The screen a person sees exactly once.
 *
 * Two choices and no third: start a household, or join one by scanning. A welcome screen that also
 * offers "skip" is a welcome screen that teaches nothing, and the user lands in an empty app with no
 * idea that a household is the thing that makes it work.
 *
 * Glassy, in the same dark language as the chat: a soft gradient behind a translucent card. The
 * rest of the app is light, and that is deliberate - this is the one moment that should feel like
 * an invitation rather than a form.
 */
@Composable
fun WelcomeScreen(
    onCreate: () -> Unit,
    onScanQr: () -> Unit,
    onEnterCode: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            // The invitation gradient, from the approved token set. It used to be three hex
            // values written here, which is exactly the second source of truth Color.kt forbids.
            .background(Brush.verticalGradient(SkyGradient.Welcome)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // The gradient is deliberately full-bleed under the status bar; the content inside
                // it is not, or the panel would sit under the clock.
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(SkySpacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(SkySpacing.md)
        ) {
            // A glass card: a light tint over the gradient, a soft edge, no hard border.
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = Color.White.copy(alpha = 0.07f),
                contentColor = ChatColors.OnCanvas,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(SkySpacing.xl),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(SkySpacing.sm)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(20.dp))
                            // Champagne, the approved highlight, replacing the WhatsApp green.
                            .background(BrandChampagne.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "S",
                            style = MaterialTheme.typography.headlineMedium,
                            color = BrandChampagne
                        )
                    }

                    Text(
                        text = stringResource(R.string.welcome_title),
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(R.string.welcome_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = ChatColors.Muted,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(Modifier.height(SkySpacing.sm))

            Button(
                onClick = onCreate,
                modifier = Modifier.fillMaxWidth(),
                // Champagne on Deep Navy is 8.02:1. The previous pair was WhatsApp's green
                // (#25D366) with near-black text, which is not a SkyPlus colour.
                colors = ButtonDefaults.buttonColors(
                    containerColor = BrandChampagne,
                    contentColor = BrandDeepNavy
                )
            ) { Text(stringResource(R.string.welcome_start)) }

            OutlinedButton(
                onClick = onScanQr,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ChatColors.OnCanvas)
            ) { Text(stringResource(R.string.welcome_scan)) }

            // A camera that will not focus, or a screen that will not scan, should not be a dead end.
            androidx.compose.material3.TextButton(onClick = onEnterCode) {
                Text(
                    text = stringResource(R.string.welcome_enter_code),
                    color = ChatColors.Muted
                )
            }
        }
    }
}
