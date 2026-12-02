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

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.credentials.providerevents.IntentHandler
import androidx.credentials.providerevents.exception.ImportCredentialsCancellationException
import androidx.credentials.providerevents.exception.ImportCredentialsException
import androidx.credentials.providerevents.exception.ImportCredentialsUnknownCallerException
import androidx.credentials.providerevents.exception.ImportCredentialsUnknownErrorException
import androidx.credentials.providerevents.transfer.ProviderImportCredentialsRequest
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import proton.android.pass.commonui.api.AndroidUtils
import proton.android.pass.commonui.api.PassTheme
import proton.android.pass.commonui.api.enableEdgeToEdgeProtonPass
import proton.android.pass.composecomponents.impl.theme.isDark
import proton.android.pass.features.credentials.exchange.export.presentation.CredentialExportOutcome
import proton.android.pass.features.credentials.exchange.export.presentation.CredentialExportRequest
import proton.android.pass.features.credentials.exchange.export.presentation.CredentialExportState
import proton.android.pass.features.credentials.exchange.export.presentation.CredentialExportUiEvent
import proton.android.pass.features.credentials.exchange.export.presentation.CredentialExportViewModel
import proton.android.pass.log.api.PassLogger

/**
 * Launched by the system when the user picks a Proton Pass entry while importing credentials into
 * another app. It authenticates the user, asks for confirmation and writes the CXF payload.
 */
@AndroidEntryPoint
internal class CredentialExportActivity : FragmentActivity() {

    private val viewModel: CredentialExportViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val providerRequest = IntentHandler.retrieveProviderImportCredentialsRequest(intent)
        if (providerRequest == null) {
            PassLogger.w(TAG, "Credential export launched without a valid request")
            setResult(RESULT_CANCELED)
            finish()
            return
        }

        viewModel.onRequest(providerRequest.toExportRequest())

        enableEdgeToEdgeProtonPass()
        setContent {
            val state by viewModel.stateFlow.collectAsStateWithLifecycle()

            when (val currentState = state) {
                CredentialExportState.NotReady -> Unit

                is CredentialExportState.Ready -> {
                    val isDark = isDark(currentState.themePreference)
                    LaunchedEffect(isDark) {
                        WindowCompat.getInsetsController(window, window.decorView).apply {
                            isAppearanceLightNavigationBars = !isDark
                            isAppearanceLightStatusBars = !isDark
                        }
                    }

                    BackHandler { viewModel.onCancelled() }

                    PassTheme(isDark = isDark) {
                        CredentialExportContent(
                            state = currentState,
                            onEvent = { event ->
                                when (event) {
                                    CredentialExportUiEvent.OnExportConfirmed -> viewModel.onExportConfirmed()
                                    CredentialExportUiEvent.OnCancelled -> viewModel.onCancelled()
                                }
                            }
                        )
                    }
                }

                is CredentialExportState.Finished -> {
                    LaunchedEffect(currentState.outcome) { finishWithOutcome(currentState.outcome) }
                }
            }
        }
    }

    private fun ProviderImportCredentialsRequest.toExportRequest(): CredentialExportRequest {
        val importerPackageName = callingAppInfo.packageName
        return CredentialExportRequest(
            entryId = credId,
            importerName = AndroidUtils.getApplicationName(this@CredentialExportActivity, importerPackageName)
                .value()
                ?: importerPackageName,
            requestedTypes = request.credentialTypes,
            responseUri = uri
        )
    }

    private fun finishWithOutcome(outcome: CredentialExportOutcome) {
        val resultIntent = Intent()
        outcome.toException()?.let { exception ->
            IntentHandler.setImportCredentialsException(resultIntent, exception)
        }

        // The API expects RESULT_OK even when reporting an exception; RESULT_CANCELED is reported
        // to the importer as a generic cancellation.
        setResult(RESULT_OK, resultIntent)
        finish()
    }

    private fun CredentialExportOutcome.toException(): ImportCredentialsException? = when (this) {
        CredentialExportOutcome.Exported -> null
        CredentialExportOutcome.Cancelled -> ImportCredentialsCancellationException("The user cancelled the export")
        CredentialExportOutcome.UnknownCaller -> ImportCredentialsUnknownCallerException("Unknown export entry")
        CredentialExportOutcome.NotAllowed -> ImportCredentialsUnknownErrorException("Export is not allowed")
        CredentialExportOutcome.Failed -> ImportCredentialsUnknownErrorException("Export failed")
    }

    private companion object {

        private const val TAG = "CredentialExportActivity"

    }

}
