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

import android.net.Uri
import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import proton.android.pass.commonrust.api.credentialexchange.CredentialExchangeType
import proton.android.pass.domain.UserId
import proton.android.pass.preferences.ThemePreference

/**
 * An export request received from the system.
 *
 * @param entryId the export entry the user picked, which must be one Proton Pass registered.
 * @param importerName the user-facing name of the app that will receive the credentials.
 * @param requestedTypes the credential types the importer asked for, as transfer API identifiers.
 * @param responseUri where the CXF payload must be written.
 */
internal data class CredentialExportRequest(
    val entryId: String,
    val importerName: String,
    val requestedTypes: Set<String>,
    val responseUri: Uri
)

internal data class CredentialExportSession(
    val userId: UserId,
    val accountName: String,
    val importerName: String,
    val credentialTypes: Set<CredentialExchangeType>,
    val responseUri: Uri
)

internal enum class CredentialExportOutcome {
    Exported,
    Cancelled,
    UnknownCaller,
    NotAllowed,
    Failed
}

@Immutable
internal sealed interface CredentialExportState {

    @Immutable
    data object NotReady : CredentialExportState

    @Immutable
    data class Ready(
        val themePreference: ThemePreference,
        val isBiometricAuthRequired: Boolean,
        val accountName: String,
        val importerName: String,
        val categoryLabels: ImmutableList<Int>,
        val isExporting: Boolean
    ) : CredentialExportState

    @Immutable
    data class Finished(val outcome: CredentialExportOutcome) : CredentialExportState

}

internal sealed interface CredentialExportUiEvent {

    data object OnExportConfirmed : CredentialExportUiEvent

    data object OnCancelled : CredentialExportUiEvent

}
