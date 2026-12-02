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

import androidx.compose.runtime.Immutable
import proton.android.pass.data.api.usecases.credentialexchange.CredentialExchangeImportSummary

@Immutable
internal sealed interface CredentialImportState {

    val isBusy: Boolean

    @Immutable
    data object Idle : CredentialImportState {
        override val isBusy: Boolean = false
    }

    /** The system picker is showing, waiting for the user to choose an app to import from. */
    @Immutable
    data object AwaitingProvider : CredentialImportState {
        override val isBusy: Boolean = true
    }

    @Immutable
    data object Importing : CredentialImportState {
        override val isBusy: Boolean = true
    }

    @Immutable
    data class Imported(val summary: CredentialExchangeImportSummary) : CredentialImportState {
        override val isBusy: Boolean = false
    }

    @Immutable
    data class Failed(val reason: CredentialImportFailure) : CredentialImportState {
        override val isBusy: Boolean = false
    }

}

internal enum class CredentialImportFailure {
    NoProviderAvailable,
    Unsupported,
    NoVaultAvailable,
    Generic
}

internal sealed interface CredentialImportUiEvent {

    data object OnBack : CredentialImportUiEvent

    data object OnChooseProvider : CredentialImportUiEvent

}
