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

/**
 * What a user may transfer through credential exchange, according to their organization.
 */
data class CredentialExchangePolicy(
    val canExport: Boolean,
    val canStoreTotp: Boolean,
    val canStorePasskeys: Boolean
) {

    companion object {

        val Unrestricted = CredentialExchangePolicy(
            canExport = true,
            canStoreTotp = true,
            canStorePasskeys = true
        )

    }

}

/**
 * Resolves the [CredentialExchangePolicy] of a user.
 *
 * Organization members get the policy from the server, so this can fail when offline. Callers must
 * treat a failure as "not allowed".
 */
interface GetCredentialExchangePolicy {

    suspend operator fun invoke(userId: UserId): CredentialExchangePolicy

}
