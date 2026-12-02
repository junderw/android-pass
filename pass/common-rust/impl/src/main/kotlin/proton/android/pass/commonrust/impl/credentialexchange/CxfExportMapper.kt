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

package proton.android.pass.commonrust.impl.credentialexchange

import proton.android.pass.commonrust.api.credentialexchange.CredentialExchangeType
import proton.android.pass.types.ItemContent as LibraryItemContent
import proton.android.pass.types.ItemData as LibraryItemData
import proton.android.pass.types.LoginItem as LibraryLoginItem

/**
 * Restricts an item to the credential types the importer asked for.
 *
 * The Rust CXF exporter exports every credential of an item, so anything the importer did not request
 * is removed here before the item reaches it. Returns null when nothing of the item was requested.
 */
internal fun LibraryItemData.restrictToCredentialTypes(allowed: Set<CredentialExchangeType>): LibraryItemData? =
    when (val itemContent = content) {
        is LibraryItemContent.Login -> restrictLogin(itemContent.v1, allowed)
        is LibraryItemContent.Note -> takeIf { CredentialExchangeType.Note in allowed }
        is LibraryItemContent.CreditCard -> takeIf { CredentialExchangeType.CreditCard in allowed }
        is LibraryItemContent.Identity -> takeIf { allowed.any { it in CredentialExchangeType.identityTypes } }
        is LibraryItemContent.SshKey -> takeIf { CredentialExchangeType.SshKey in allowed }
        is LibraryItemContent.Wifi -> takeIf { CredentialExchangeType.Wifi in allowed }
        is LibraryItemContent.Custom -> takeIf { CredentialExchangeType.CustomFields in allowed }
        // Aliases have no CXF representation
        is LibraryItemContent.Alias -> null
    }

private fun LibraryItemData.restrictLogin(
    login: LibraryLoginItem,
    allowed: Set<CredentialExchangeType>
): LibraryItemData? {
    val keepBasicAuth = CredentialExchangeType.BasicAuth in allowed
    val keepPasskeys = CredentialExchangeType.Passkey in allowed && login.passkeys.isNotEmpty()
    val keepTotp = CredentialExchangeType.Totp in allowed && login.totpUri.isNotBlank()

    if (!keepBasicAuth && !keepPasskeys && !keepTotp) return null

    val restrictedLogin = login.copy(
        email = if (keepBasicAuth) login.email else "",
        username = if (keepBasicAuth) login.username else "",
        password = if (keepBasicAuth) login.password else "",
        totpUri = if (keepTotp) login.totpUri else "",
        passkeys = if (keepPasskeys) login.passkeys else emptyList()
    )

    // Notes and custom fields travel alongside the basic-auth credential, so they are only
    // shared when the importer asked for it.
    return copy(
        note = if (keepBasicAuth) note else "",
        content = LibraryItemContent.Login(restrictedLogin),
        extraFields = if (keepBasicAuth) extraFields else emptyList()
    )
}
