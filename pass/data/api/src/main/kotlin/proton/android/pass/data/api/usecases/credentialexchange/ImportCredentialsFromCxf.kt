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

package proton.android.pass.data.api.usecases.credentialexchange

import proton.android.pass.domain.UserId

data class CredentialExchangeImportSummary(
    val importedItemCount: Int,
    val failedItemCount: Int,
    val skippedItemCount: Int,
    val createdVaultCount: Int
)

class NoVaultAvailableForImportException : IllegalStateException("No vault available to import into")

/**
 * Imports a CXF payload into the vaults of [userId].
 *
 * Each collection of the payload gets its own vault while the plan and organization allow creating
 * vaults; the rest is imported into the default vault. [sourceName] names vaults for items that
 * do not belong to a named collection.
 */
interface ImportCredentialsFromCxf {

    suspend operator fun invoke(
        userId: UserId,
        payload: String,
        sourceName: String
    ): CredentialExchangeImportSummary

}
