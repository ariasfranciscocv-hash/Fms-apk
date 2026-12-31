package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import com.example.ui.WorkshopScreen

@Composable
fun WorkshopBottomBar(
    currentScreen: WorkshopScreen,
    onNavigate: (WorkshopScreen) -> Unit
) {
    val activeColor = Color(0xFFFF6600)
    NavigationBar(
        containerColor = Color(0xFF111111),
        contentColor = Color.White
    ) {
        val items = listOf(
            Triple(WorkshopScreen.DASHBOARD, "Inicio", Icons.Default.Dashboard),
            Triple(WorkshopScreen.ORDER_LIST, "Órdenes", Icons.AutoMirrored.Filled.ListAlt),
            Triple(WorkshopScreen.COUPONS, "Cupones", Icons.Default.CardGiftcard),
            Triple(WorkshopScreen.CLIENTS, "Clientes", Icons.Default.People)
        )
        items.forEach { (screen, label, icon) ->
            NavigationBarItem(
                selected = currentScreen == screen,
                onClick = { onNavigate(screen) },
                icon = { Icon(icon, contentDescription = label) },
                label = { Text(label) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Color.White,
                    selectedTextColor = activeColor,
                    indicatorColor = activeColor,
                    unselectedIconColor = Color(0xFFB0B0B5),
                    unselectedTextColor = Color(0xFFB0B0B5)
                ),
                modifier = Modifier.testTag("nav_${screen.name.lowercase()}")
            )
        }
    }
}
