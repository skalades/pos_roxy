package id.biz.skalades.roxy.core.design

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.graphics.vector.ImageVector

object RoxyIcons {
    fun fromName(name: String?): ImageVector = when (name) {
        "ShoppingBag" -> Icons.Rounded.ShoppingBag
        "Store" -> Icons.Rounded.Store
        "Banknote" -> Icons.Rounded.Payments
        "History" -> Icons.Rounded.History
        "Camera" -> Icons.Rounded.CameraAlt
        "Scissors" -> Icons.Rounded.ContentCut
        "Package" -> Icons.Rounded.Inventory2
        "Tag" -> Icons.AutoMirrored.Rounded.Label
        "Users" -> Icons.Rounded.Group
        "MapPin" -> Icons.Rounded.LocationOn
        "BarChart3" -> Icons.Rounded.BarChart
        "Wallet" -> Icons.Rounded.AccountBalanceWallet
        "Trophy" -> Icons.Rounded.EmojiEvents
        "Settings" -> Icons.Rounded.Settings
        "ShieldCheck" -> Icons.Rounded.VerifiedUser
        "Trash2" -> Icons.Rounded.DeleteSweep
        "Database" -> Icons.Rounded.Storage
        "User" -> Icons.Rounded.Person
        "TrendingUp" -> Icons.AutoMirrored.Rounded.TrendingUp
        "Calculator" -> Icons.Rounded.Calculate
        "CheckCircle" -> Icons.Rounded.CheckCircle
        "Home" -> Icons.Rounded.Home
        else -> Icons.Rounded.GridView
    }
}
