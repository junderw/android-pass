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

package proton.android.pass.features.credentials.exchange.importing.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.providerevents.ProviderEventsManager
import androidx.credentials.providerevents.exception.ImportCredentialsException
import androidx.credentials.providerevents.transfer.ImportCredentialsRequest
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import proton.android.pass.commonui.api.AndroidUtils
import proton.android.pass.features.credentials.exchange.importing.presentation.CredentialImportState
import proton.android.pass.features.credentials.exchange.importing.presentation.CredentialImportUiEvent
import proton.android.pass.features.credentials.exchange.importing.presentation.CredentialImportViewModel
import proton.android.pass.features.credentials.exchange.shared.CredentialExchangeTypes

@Composable
internal fun CredentialImportScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CredentialImportViewModel = hiltViewModel()
) {
    val state by viewModel.stateFlow.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // The system picker needs an activity context, so the transfer is driven from the UI
    LaunchedEffect(state) {
        if (state != CredentialImportState.AwaitingProvider) return@LaunchedEffect

        try {
            val response = ProviderEventsManager.create(context).importCredentials(
                context = context,
                request = ImportCredentialsRequest(
                    credentialTypes = CredentialExchangeTypes.importTypes,
                    knownExtensions = emptySet()
                )
            )
            val exporterPackageName = response.callingAppInfo.packageName
            viewModel.onProviderResponse(
                payload = response.response.responseJson,
                sourceName = AndroidUtils.getApplicationName(context, exporterPackageName).value()
                    ?: exporterPackageName
            )
        } catch (error: ImportCredentialsException) {
            viewModel.onProviderError(error)
        }
    }

    CredentialImportContent(
        modifier = modifier,
        state = state,
        onEvent = { event ->
            when (event) {
                CredentialImportUiEvent.OnBack -> onNavigateBack()
                CredentialImportUiEvent.OnChooseProvider -> viewModel.onChooseProvider()
            }
        }
    )
}
