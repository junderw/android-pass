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

package proton.android.pass.data.impl.usecases.credentialexchange

import proton.android.pass.data.api.usecases.GetUser
import proton.android.pass.data.api.usecases.credentialexchange.CredentialExchangePolicy
import proton.android.pass.data.api.usecases.credentialexchange.GetCredentialExchangePolicy
import proton.android.pass.data.impl.remote.RemoteOrganizationSettingsDataSource
import proton.android.pass.domain.UserId
import javax.inject.Inject

/**
 * The export and storage modes are not persisted with the rest of the organization settings, so they
 * are read from the server every time. This only happens for organization members, right before a
 * transfer, and a failure propagates so callers deny the transfer.
 */
class GetCredentialExchangePolicyImpl @Inject constructor(
    private val getUser: GetUser,
    private val remoteOrganizationSettingsDataSource: RemoteOrganizationSettingsDataSource
) : GetCredentialExchangePolicy {

    override suspend fun invoke(userId: UserId): CredentialExchangePolicy {
        val user = getUser(userId)
        if (user.isNotOrganizationUser) return CredentialExchangePolicy.Unrestricted

        val settings = remoteOrganizationSettingsDataSource.request(userId).settings
            ?: return CredentialExchangePolicy.Unrestricted

        return CredentialExchangePolicy(
            canExport = settings.exportMode != EXPORT_MODE_ONLY_ADMINS || user.isOrganizationAdmin,
            canStoreTotp = settings.canStoreTotp != STORE_MODE_DISABLED,
            canStorePasskeys = settings.canStorePasskey != STORE_MODE_DISABLED
        )
    }

    private companion object {

        private const val EXPORT_MODE_ONLY_ADMINS = 1

        private const val STORE_MODE_DISABLED = 1

    }

}
