package app.bekindrewind.ui.kit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import app.bekindrewind.ui.theme.Theme

@Composable
fun EmptyState(
    title: String,
    modifier: Modifier = Modifier,
    body: String? = null,
    illustration: (@Composable () -> Unit)? = null,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(Theme.spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        illustration?.invoke()
        Text(title, style = Theme.typography.title, textAlign = TextAlign.Center)
        if (body != null) {
            Text(
                body,
                color = Theme.colors.contentMuted,
                style = Theme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
        }
        action?.invoke()
    }
}
