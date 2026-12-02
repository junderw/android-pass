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

package proton.android.pass.features.credentials.exchange.export.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import proton.android.pass.biometry.NeedsBiometricAuth
import proton.android.pass.common.api.AppDispatchers
import proton.android.pass.common.api.safeRunCatching
import proton.android.pass.data.api.usecases.GetUser
import proton.android.pass.data.api.usecases.HasActiveAccount
import proton.android.pass.data.api.usecases.credentialexchange.ExportCredentialsToCxf
import proton.android.pass.data.api.usecases.credentialexchange.GetCredentialExchangePolicy
import proton.android.pass.domain.UserId
import proton.android.pass.features.credentials.R
import proton.android.pass.features.credentials.exchange.registry.CredentialExchangeEntryStore
import proton.android.pass.features.credentials.exchange.shared.CredentialExchangeTypes
import proton.android.pass.log.api.PassLogger
import proton.android.pass.notifications.api.ToastManager
import proton.android.pass.preferences.FeatureFlag
import proton.android.pass.preferences.FeatureFlagsPreferencesRepository
import proton.android.pass.preferences.UserPreferencesRepository
import javax.inject.Inject

@HiltViewModel
internal class CredentialExportViewModel @Inject constructor(
    userPreferencesRepository: UserPreferencesRepository,
    needsBiometricAuth: NeedsBiometricAuth,
    private val entryStore: CredentialExchangeEntryStore,
    private val featureFlagsRepository: FeatureFlagsPreferencesRepository,
    private val hasActiveAccount: HasActiveAccount,
    private val getUser: GetUser,
    private val getCredentialExchangePolicy: GetCredentialExchangePolicy,
    private val exportCredentialsToCxf: ExportCredentialsToCxf,
    private val responseWriter: CredentialExportResponseWriter,
    private val appDispatchers: AppDispatchers,
    private val toastManager: ToastManager
) : ViewModel() {

    private var hasReceivedRequest = false

    private val sessionFlow = MutableStateFlow<CredentialExportSession?>(null)

    private val isExportingFlow = MutableStateFlow(false)

    private val outcomeFlow = MutableStateFlow<CredentialExportOutcome?>(null)

    internal val stateFlow: StateFlow<CredentialExportState> = combine(
        sessionFlow,
        isExportingFlow,
        outcomeFlow,
        userPreferencesRepository.getThemePreference().distinctUntilChanged(),
        needsBiometricAuth()
    ) { session, isExporting, outcome, themePreference, isBiometricAuthRequired ->
        when {
            outcome != null -> CredentialExportState.Finished(outcome)
            session == null -> CredentialExportState.NotReady
            else -> CredentialExportState.Ready(
                themePreference = themePreference,
                isBiometricAuthRequired = isBiometricAuthRequired,
                accountName = session.accountName,
                importerName = session.importerName,
                categoryLabels = CredentialExchangeTypes.categoryLabels(session.credentialTypes).toImmutableList(),
                isExporting = isExporting
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CredentialExportState.NotReady
    )

    internal fun onRequest(request: CredentialExportRequest) {
        // The activity forwards the request again after a configuration change
        if (hasReceivedRequest) return
        hasReceivedRequest = true

        viewModelScope.launch {
            val userId = withContext(appDispatchers.io) { entryStore.findUserId(request.entryId) }
            if (userId == null) {
                PassLogger.w(TAG, "Credential export request does not match a registered entry")
                finish(CredentialExportOutcome.UnknownCaller)
                return@launch
            }

            validateAndStartSession(userId, request)
        }
    }

    internal fun onExportConfirmed() {
        val session = sessionFlow.value ?: return
        if (!isExportingFlow.compareAndSet(expect = false, update = true)) return

        viewModelScope.launch {
            val policy = safeRunCatching { getCredentialExchangePolicy(session.userId) }
                .onFailure { error ->
                    PassLogger.w(TAG, "Could not resolve the credential exchange policy")
                    PassLogger.w(TAG, error)
                }
                .getOrNull()

            when {
                policy == null -> {
                    toastManager.showToast(R.string.credential_export_error_policy)
                    finish(CredentialExportOutcome.Failed)
                }

                !policy.canExport -> {
                    toastManager.showToast(R.string.credential_export_error_not_allowed)
                    finish(CredentialExportOutcome.NotAllowed)
                }

                else -> export(session)
            }
        }
    }

    internal fun onCancelled() {
        // Once the payload is being written the export can no longer be withdrawn
        if (isExportingFlow.value) return

        finish(CredentialExportOutcome.Cancelled)
    }

    private suspend fun validateAndStartSession(userId: UserId, request: CredentialExportRequest) {
        val credentialTypes = CredentialExchangeTypes.exportableFrom(request.requestedTypes)
        val outcome = when {
            !hasActiveAccount(userId) -> CredentialExportOutcome.UnknownCaller
            !featureFlagsRepository.getCached(FeatureFlag.PASS_CREDENTIAL_EXCHANGE, userId) ->
                CredentialExportOutcome.NotAllowed

            credentialTypes.isEmpty() -> CredentialExportOutcome.Failed
            else -> null
        }

        if (outcome != null) {
            PassLogger.w(TAG, "Rejecting credential export request: $outcome")
            finish(outcome)
            return
        }

        val accountName = safeRunCatching { getUser(userId) }
            .getOrNull()
            ?.let { user -> user.email ?: user.displayName }
            .orEmpty()

        sessionFlow.update {
            CredentialExportSession(
                userId = userId,
                accountName = accountName,
                importerName = request.importerName,
                credentialTypes = credentialTypes,
                responseUri = request.responseUri
            )
        }
    }

    private suspend fun export(session: CredentialExportSession) {
        safeRunCatching {
            val result = exportCredentialsToCxf(session.userId, session.credentialTypes)
            withContext(appDispatchers.io) { responseWriter.write(session.responseUri, result.payload) }
            result
        }.onSuccess { result ->
            PassLogger.i(
                TAG,
                "Exported ${result.exportedItemCount} items " +
                    "(${result.skippedItemCount} unreadable, ${result.warnings.size} warnings)"
            )
            finish(CredentialExportOutcome.Exported)
        }.onFailure { error ->
            PassLogger.w(TAG, "Credential export failed")
            PassLogger.w(TAG, error)
            toastManager.showToast(R.string.credential_export_error_generic)
            finish(CredentialExportOutcome.Failed)
        }
    }

    private fun finish(outcome: CredentialExportOutcome) {
        outcomeFlow.compareAndSet(expect = null, update = outcome)
    }

    private companion object {

        private const val TAG = "CredentialExportViewModel"

    }

}
