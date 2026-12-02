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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Scaffold
import androidx.compose.material.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import proton.android.pass.commonui.api.PassTheme
import proton.android.pass.commonui.api.Spacing
import proton.android.pass.commonui.api.ThemePreviewProvider
import proton.android.pass.composecomponents.impl.buttons.PassCircleButton
import proton.android.pass.composecomponents.impl.text.Text
import proton.android.pass.composecomponents.impl.topbar.PassExtendedTopBar
import proton.android.pass.data.api.usecases.credentialexchange.CredentialExchangeImportSummary
import proton.android.pass.features.credentials.R
import proton.android.pass.features.credentials.exchange.importing.presentation.CredentialImportFailure
import proton.android.pass.features.credentials.exchange.importing.presentation.CredentialImportState
import proton.android.pass.features.credentials.exchange.importing.presentation.CredentialImportUiEvent

@Composable
internal fun CredentialImportContent(
    state: CredentialImportState,
    onEvent: (CredentialImportUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.systemBarsPadding(),
        topBar = {
            PassExtendedTopBar(
                title = stringResource(R.string.credential_import_title),
                onUpClick = { onEvent(CredentialImportUiEvent.OnBack) }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.medium),
                verticalArrangement = Arrangement.spacedBy(Spacing.medium)
            ) {
                Text.Body1Regular(text = stringResource(R.string.credential_import_description))

                when (state) {
                    is CredentialImportState.Imported -> ImportSummary(summary = state.summary)
                    is CredentialImportState.Failed -> Text.Body1Regular(
                        text = stringResource(state.reason.messageRes()),
                        color = PassTheme.colors.signalDanger
                    )

                    CredentialImportState.Idle,
                    CredentialImportState.AwaitingProvider,
                    CredentialImportState.Importing -> Unit
                }
            }

            Column(
                modifier = Modifier
                    .padding(horizontal = Spacing.medium)
                    .padding(top = Spacing.medium, bottom = Spacing.large),
                verticalArrangement = Arrangement.spacedBy(Spacing.medium)
            ) {
                PassCircleButton(
                    text = stringResource(R.string.credential_import_choose_app),
                    isLoading = state.isBusy,
                    onClick = {
                        if (!state.isBusy) onEvent(CredentialImportUiEvent.OnChooseProvider)
                    }
                )

                if (state is CredentialImportState.Imported) {
                    PassCircleButton(
                        text = stringResource(R.string.credential_import_done),
                        backgroundColor = PassTheme.colors.interactionNormMinor1,
                        textColor = PassTheme.colors.interactionNormMajor2,
                        onClick = { onEvent(CredentialImportUiEvent.OnBack) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ImportSummary(summary: CredentialExchangeImportSummary) {
    Text.Body1Regular(
        text = pluralStringResource(
            R.plurals.credential_import_success,
            summary.importedItemCount,
            summary.importedItemCount
        )
    )

    if (summary.failedItemCount > 0) {
        Text.Body3Weak(
            text = pluralStringResource(
                R.plurals.credential_import_failed_items,
                summary.failedItemCount,
                summary.failedItemCount
            ),
            color = PassTheme.colors.signalDanger
        )
    }

    if (summary.skippedItemCount > 0) {
        Text.Body3Weak(
            text = pluralStringResource(
                R.plurals.credential_import_skipped_items,
                summary.skippedItemCount,
                summary.skippedItemCount
            )
        )
    }
}

private fun CredentialImportFailure.messageRes(): Int = when (this) {
    CredentialImportFailure.NoProviderAvailable -> R.string.credential_import_error_no_provider
    CredentialImportFailure.Unsupported -> R.string.credential_import_error_unsupported
    CredentialImportFailure.NoVaultAvailable -> R.string.credential_import_error_no_vault
    CredentialImportFailure.Generic -> R.string.credential_import_error_generic
}

@[Preview Composable]
internal fun CredentialImportContentPreview(@PreviewParameter(ThemePreviewProvider::class) isDark: Boolean) {
    PassTheme(isDark = isDark) {
        Surface {
            CredentialImportContent(
                state = CredentialImportState.Imported(
                    summary = CredentialExchangeImportSummary(
                        importedItemCount = 42,
                        failedItemCount = 1,
                        skippedItemCount = 3,
                        createdVaultCount = 2
                    )
                ),
                onEvent = {}
            )
        }
    }
}
