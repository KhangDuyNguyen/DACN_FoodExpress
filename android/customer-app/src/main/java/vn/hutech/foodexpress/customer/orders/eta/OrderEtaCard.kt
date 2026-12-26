package vn.hutech.foodexpress.customer.orders.eta

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import vn.hutech.foodexpress.customer.tracking.TrackingColors
import vn.hutech.foodexpress.customer.tracking.TrackingIconTile

/** The delivery estimate shown above the map on the order tracking screen. */
@Composable
internal fun OrderEtaCard(eta: EtaView, modifier: Modifier = Modifier) {
    val look = when (eta.tone) {
        EtaTone.Normal -> EtaLook(Icons.Outlined.Schedule, TrackingColors.OrangeText, TrackingColors.OrangeSurface, Color.White, Color(0xFFBBF7D0))
        EtaTone.Late -> EtaLook(Icons.Outlined.WarningAmber, TrackingColors.Gold, Color(0xFFFFE2B0), TrackingColors.GoldSurface, Color(0xFFF1D29A))
        EtaTone.Done -> EtaLook(Icons.Outlined.CheckCircle, TrackingColors.Green, TrackingColors.GreenSurface, Color.White, TrackingColors.Border)
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = look.card,
        border = BorderStroke(1.dp, look.border),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            TrackingIconTile(look.icon, tint = look.ink, background = look.tile)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    if (eta.tone == EtaTone.Done) "Thời gian giao thực tế" else "Thời gian giao dự kiến",
                    style = MaterialTheme.typography.labelMedium,
                    color = TrackingColors.Secondary,
                )
                Text(
                    eta.headline,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (eta.tone == EtaTone.Normal) TrackingColors.Ink else look.ink,
                )
                Text(eta.detail, style = MaterialTheme.typography.bodyMedium, color = TrackingColors.Ink)
                eta.note?.takeIf { eta.tone != EtaTone.Done }?.let {
                    Text("Thời gian có thể thay đổi theo tình hình giao hàng.", style = MaterialTheme.typography.bodySmall, color = TrackingColors.Secondary)
                }
            }
        }
    }
}

private class EtaLook(
    val icon: ImageVector,
    val ink: Color,
    val tile: Color,
    val card: Color,
    val border: Color,
)
