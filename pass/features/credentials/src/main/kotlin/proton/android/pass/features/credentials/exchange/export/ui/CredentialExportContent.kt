/*
 * Copyright (c) 2026 Proton AG
 * This file is part of Proton AG and Proton Pass.
 *
 * Proton Pass is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Proton Pass is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with Proton Pass.  If not, see <https://www.gnu.org/licenses/>.
 */

package proton.android.pass.features.credentials.exchange.export.ui

import androidx.compose.material.ModalBottomSheetValue
import androidx.compose.material.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import com.google.accompanist.navigation.material.ExperimentalMaterialNavigationApi
import kotlinx.coroutines.Job
import proton.android.pass.commonui.api.onBottomSheetDismissed
import proton.android.pass.composecomponents.impl.bottomsheet.PassModalBottomSheetLayout
import proton.android.pass.features.auth.AUTH_GRAPH
import proton.android.pass.features.auth.AuthNavigation
import proton.android.pass.features.auth.EnterPin
import proton.android.pass.features.auth.authGraph
import proton.android.pass.features.credentials.exchange.export.presentation.CredentialExportState
import proton.android.pass.features.credentials.exchange.export.presentation.CredentialExportUiEvent
import proton.android.pass.navigation.api.NavItem
import proton.android.pass.navigation.api.composable
import proton.android.pass.navigation.api.rememberAppNavigator
import proton.android.pass.navigation.api.rememberBottomSheetNavigator

internal object CredentialExportConfirmNavItem : NavItem(baseRoute = "credentials/exchange/export/confirm")

@[Composable OptIn(ExperimentalMaterialNavigationApi::class)]
internal fun CredentialExportContent(
    modifier: Modifier = Modifier,
    state: CredentialExportState.Ready,
    onEvent: (CredentialExportUiEvent) -> Unit
) {
    val bottomSheetState = rememberModalBottomSheetState(
        initialValue = ModalBottomSheetValue.Hidden,
        skipHalfExpanded = true
    )
    val appNavigator = rememberAppNavigator(
        bottomSheetNavigator = rememberBottomSheetNavigator(bottomSheetState)
    )
    val bottomSheetJob: MutableState<Job?> = remember { mutableStateOf(null) }
    val coroutineScope = rememberCoroutineScope()

    // The app lock applies as everywhere else in the app; the user then always confirms the export
    val startDestination = remember {
        if (state.isBiometricAuthRequired) AUTH_GRAPH else CredentialExportConfirmNavItem.route
    }

    val dismissBottomSheet: (() -> Unit) -> Unit = { block ->
        onBottomSheetDismissed(
            coroutineScope = coroutineScope,
            modalBottomSheetState = bottomSheetState,
            dismissJob = bottomSheetJob,
            block = block
        )
    }

    PassModalBottomSheetLayout(bottomSheetNavigator = appNavigator.passBottomSheetNavigator) {
        NavHost(
            modifier = modifier,
            navController = appNavigator.navController,
            startDestination = startDestination
        ) {
            authGraph(
                canLogout = false,
                navigation = { destination ->
                    when (destination) {
                        AuthNavigation.CloseBottomsheet -> dismissBottomSheet {}

                        is AuthNavigation.CloseScreen,
                        AuthNavigation.Dismissed,
                        AuthNavigation.Failed,
                        is AuthNavigation.ForceSignOut -> onEvent(CredentialExportUiEvent.OnCancelled)

                        is AuthNavigation.EnterPin -> appNavigator.navigate(
                            destination = EnterPin,
                            route = EnterPin.buildRoute(origin = destination.origin)
                        )

                        is AuthNavigation.Success -> dismissBottomSheet {
                            appNavigator.navigate(CredentialExportConfirmNavItem)
                        }

                        is AuthNavigation.SignOut,
                        AuthNavigation.ForceSignOutAllUsers -> Unit
                    }
                }
            )

            composable(CredentialExportConfirmNavItem) {
                CredentialExportConfirmScreen(state = state, onEvent = onEvent)
            }
        }
    }
}
