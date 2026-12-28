package com.alimuzaffar.weatherapp.ui.accessibility

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.alimuzaffar.weatherapp.R

/**
 * The menu with the switch between the two versions. It is the one thing that is the same in both:
 * without its labels a screen reader user could not find the way back.
 */
@Composable
fun AccessibilityMenu(isAccessible: Boolean, onChange: (Boolean) -> Unit) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton({ isOpen = true }) {
            Icon(painterResource(R.drawable.ic_more), stringResource(R.string.more_options))
        }
        DropdownMenu(isOpen, { isOpen = false }) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .toggleable(isAccessible, role = Role.Switch, onValueChange = onChange)
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 16.dp),
                Arrangement.spacedBy(16.dp),
                Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.accessibility_switch), Modifier.weight(1f))
                Switch(isAccessible, onCheckedChange = null)
            }
        }
    }
}
