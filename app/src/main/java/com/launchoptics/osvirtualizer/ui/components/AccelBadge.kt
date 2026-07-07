package com.launchoptics.osvirtualizer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.launchoptics.osvirtualizer.engine.AccelDecision
import com.launchoptics.osvirtualizer.engine.VmRuntimeState
import com.launchoptics.osvirtualizer.ui.theme.AccelAmber
import com.launchoptics.osvirtualizer.ui.theme.AccelGreen

/** Small pill showing whether a running VM is on the KVM (near-native) or TCG (emulated) path. */
@Composable
fun AccelBadge(state: VmRuntimeState, modifier: Modifier = Modifier) {
    val running = state as? VmRuntimeState.Running ?: return
    val isKvm = running.accel.decision == AccelDecision.KVM
    val color = if (isKvm) AccelGreen else AccelAmber
    val label = if (isKvm) "KVM · near-native" else "TCG · emulated"

    Text(
        text = label,
        color = Color.Black.copy(alpha = 0.8f),
        style = MaterialTheme.typography.labelSmall,
        modifier = modifier
            .padding(top = 6.dp)
            .background(color, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}
