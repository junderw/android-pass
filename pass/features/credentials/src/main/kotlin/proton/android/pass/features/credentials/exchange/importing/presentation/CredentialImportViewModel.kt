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

package proton.android.pass.features.credentials.exchange.importing.presentation

import androidx.credentials.providerevents.exception.ImportCredentialsCancellationException
import androidx.credentials.providerevents.exception.ImportCredentialsException
import androidx.credentials.providerevents.exception.ImportCredentialsNoExportOptionException
import androidx.credentials.providerevents.exception.ImportCredentialsProviderConfigurationException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import proton.android.pass.common.api.safeRunCatching
import proton.android.pass.data.api.usecases.GetPrimaryUserId
import proton.android.pass.data.api.usecases.credentialexchange.ImportCredentialsFromCxf
import proton.android.pass.data.api.usecases.credentialexchange.NoVaultAvailableForImportException
import proton.android.pass.log.api.PassLogger
import javax.inject.Inject

@HiltViewModel
internal class CredentialImportViewModel @Inject constructor(
    private val getPrimaryUserId: GetPrimaryUserId,
    private val importCredentialsFromCxf: ImportCredentialsFromCxf
) : ViewModel() {

    private val mutableStateFlow = MutableStateFlow<CredentialImportState>(CredentialImportState.Idle)

    internal val stateFlow: StateFlow<CredentialImportState> = mutableStateFlow

    internal fun onChooseProvider() {
        mutableStateFlow.update { currentState ->
            if (currentState.isBusy) currentState else CredentialImportState.AwaitingProvider
        }
    }

    internal fun onProviderResponse(payload: String, sourceName: String) {
        mutableStateFlow.update { CredentialImportState.Importing }

        viewModelScope.launch {
            val userId = getPrimaryUserId()
            if (userId == null) {
                PassLogger.w(TAG, "Cannot import credentials without a primary user")
                mutableStateFlow.update { CredentialImportState.Failed(CredentialImportFailure.Generic) }
                return@launch
            }

            safeRunCatching { importCredentialsFromCxf(userId = userId, payload = payload, sourceName = sourceName) }
                .onSuccess { summary ->
                    PassLogger.i(
                        TAG,
                        "Imported ${summary.importedItemCount} items, " +
                            "${summary.failedItemCount} failed, ${summary.skippedItemCount} skipped"
                    )
                    mutableStateFlow.update { CredentialImportState.Imported(summary) }
                }
                .onFailure { error ->
                    PassLogger.w(TAG, "Credential import failed")
                    PassLogger.w(TAG, error)
                    val reason = when (error) {
                        is NoVaultAvailableForImportException -> CredentialImportFailure.NoVaultAvailable
                        else -> CredentialImportFailure.Generic
                    }
                    mutableStateFlow.update { CredentialImportState.Failed(reason) }
                }
        }
    }

    internal fun onProviderError(error: ImportCredentialsException) {
        val newState = when (error) {
            is ImportCredentialsCancellationException -> CredentialImportState.Idle
            is ImportCredentialsNoExportOptionException ->
                CredentialImportState.Failed(CredentialImportFailure.NoProviderAvailable)

            is ImportCredentialsProviderConfigurationException ->
                CredentialImportState.Failed(CredentialImportFailure.Unsupported)

            else -> {
                PassLogger.w(TAG, "Credential transfer failed")
                PassLogger.w(TAG, error)
                CredentialImportState.Failed(CredentialImportFailure.Generic)
            }
        }
        mutableStateFlow.update { newState }
    }

    private companion object {

        private const val TAG = "CredentialImportViewModel"

    }

}
