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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import proton.android.pass.commonui.api.PassTheme
import proton.android.pass.commonui.api.Spacing
import proton.android.pass.composecomponents.impl.buttons.PassCircleButton
import proton.android.pass.composecomponents.impl.text.Text
import proton.android.pass.composecomponents.impl.topbar.PassExtendedTopBar
import proton.android.pass.features.credentials.R
import proton.android.pass.features.credentials.exchange.export.presentation.CredentialExportState
import proton.android.pass.features.credentials.exchange.export.presentation.CredentialExportUiEvent

@Composable
internal fun CredentialExportConfirmScreen(
    modifier: Modifier = Modifier,
    state: CredentialExportState.Ready,
    onEvent: (CredentialExportUiEvent) -> Unit
) {
    val categories = state.categoryLabels.map { stringResource(it) }.joinToString(separator = ", ")

    Scaffold(
        modifier = modifier
            .background(PassTheme.colors.backgroundStrong)
            .systemBarsPadding(),
        topBar = {
            PassExtendedTopBar(
                title = stringResource(R.string.credential_export_title),
                onUpClick = {
                    if (!state.isExporting) onEvent(CredentialExportUiEvent.OnCancelled)
                }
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
                Text.Body1Regular(
                    text = stringResource(
                        R.string.credential_export_description,
                        state.importerName
                    )
                )

                if (state.accountName.isNotBlank()) {
                    Text.Body3Weak(
                        text = stringResource(R.string.credential_export_account, state.accountName)
                    )
                }

                Text.Body3Weak(text = stringResource(R.string.credential_export_requested_items, categories))

                Text.Body3Weak(
                    text = stringResource(R.string.credential_export_warning, state.importerName)
                )
            }

            Column(
                modifier = Modifier
                    .padding(horizontal = Spacing.medium)
                    .padding(top = Spacing.medium, bottom = Spacing.large),
                verticalArrangement = Arrangement.spacedBy(Spacing.medium)
            ) {
                PassCircleButton(
                    text = stringResource(R.string.credential_export_confirm),
                    isLoading = state.isExporting,
                    onClick = {
                        if (!state.isExporting) onEvent(CredentialExportUiEvent.OnExportConfirmed)
                    }
                )

                PassCircleButton(
                    text = stringResource(R.string.credential_export_cancel),
                    backgroundColor = PassTheme.colors.interactionNormMinor1,
                    textColor = PassTheme.colors.interactionNormMajor2,
                    onClick = {
                        if (!state.isExporting) onEvent(CredentialExportUiEvent.OnCancelled)
                    }
                )
            }
        }
    }
}
