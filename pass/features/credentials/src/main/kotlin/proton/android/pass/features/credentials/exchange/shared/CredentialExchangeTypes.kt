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

package proton.android.pass.features.credentials.exchange.shared

import androidx.annotation.StringRes
import androidx.credentials.providerevents.transfer.CredentialTypes
import proton.android.pass.commonrust.api.credentialexchange.CredentialExchangeType
import proton.android.pass.features.credentials.R

/**
 * Maps between [CredentialExchangeType] and the identifiers of the Android credential transfer API.
 */
internal object CredentialExchangeTypes {

    val exportTypes: Set<String> = CredentialExchangeType.exportable.mapTo(mutableSetOf()) { it.toTransferType() }

    val importTypes: Set<String> = CredentialExchangeType.importable.mapTo(mutableSetOf()) { it.toTransferType() }

    /**
     * Returns the types Proton Pass can export out of [transferTypes]. Unknown types are ignored, as
     * the API requires.
     */
    fun exportableFrom(transferTypes: Set<String>): Set<CredentialExchangeType> = transferTypes
        .mapNotNull { transferType ->
            CredentialExchangeType.exportable.firstOrNull { it.toTransferType() == transferType }
        }
        .toSet()

    /**
     * Groups [types] into the item categories shown to the user, in a stable order.
     */
    fun categoryLabels(types: Set<CredentialExchangeType>): List<Int> = CredentialExchangeType.entries
        .filter { it in types }
        .mapNotNull { it.categoryLabel() }
        .distinct()

    private fun CredentialExchangeType.toTransferType(): String = when (this) {
        CredentialExchangeType.BasicAuth -> CredentialTypes.CREDENTIAL_TYPE_BASIC_AUTH
        CredentialExchangeType.Passkey -> CredentialTypes.CREDENTIAL_TYPE_PUBLIC_KEY
        CredentialExchangeType.Totp -> CredentialTypes.CREDENTIAL_TYPE_TOTP
        CredentialExchangeType.Note -> CredentialTypes.CREDENTIAL_TYPE_NOTE
        CredentialExchangeType.CreditCard -> CredentialTypes.CREDENTIAL_TYPE_CREDIT_CARD
        CredentialExchangeType.Address -> CredentialTypes.CREDENTIAL_TYPE_ADDRESS
        CredentialExchangeType.PersonName -> CredentialTypes.CREDENTIAL_TYPE_PERSON_NAME
        CredentialExchangeType.DriversLicense -> CredentialTypes.CREDENTIAL_TYPE_DRIVERS_LICENSE
        CredentialExchangeType.IdentityDocument -> CredentialTypes.CREDENTIAL_TYPE_IDENTITY_DOCUMENT
        CredentialExchangeType.Passport -> CredentialTypes.CREDENTIAL_TYPE_PASSPORT
        CredentialExchangeType.SshKey -> CredentialTypes.CREDENTIAL_TYPE_SSH_KEY
        CredentialExchangeType.Wifi -> CredentialTypes.CREDENTIAL_TYPE_WIFI
        CredentialExchangeType.CustomFields -> CredentialTypes.CREDENTIAL_TYPE_CUSTOM_FIELDS
        CredentialExchangeType.ApiKey -> CredentialTypes.CREDENTIAL_TYPE_API_KEY
        CredentialExchangeType.GeneratedPassword -> CredentialTypes.CREDENTIAL_TYPE_GENERATED_PASSWORD
    }

    @StringRes
    private fun CredentialExchangeType.categoryLabel(): Int? = when (this) {
        CredentialExchangeType.BasicAuth -> R.string.credential_exchange_category_passwords
        CredentialExchangeType.Passkey -> R.string.credential_exchange_category_passkeys
        CredentialExchangeType.Totp -> R.string.credential_exchange_category_totp
        CredentialExchangeType.Note -> R.string.credential_exchange_category_notes
        CredentialExchangeType.CreditCard -> R.string.credential_exchange_category_cards
        CredentialExchangeType.Address,
        CredentialExchangeType.PersonName,
        CredentialExchangeType.DriversLicense,
        CredentialExchangeType.IdentityDocument,
        CredentialExchangeType.Passport -> R.string.credential_exchange_category_identities
        CredentialExchangeType.SshKey -> R.string.credential_exchange_category_ssh_keys
        CredentialExchangeType.Wifi -> R.string.credential_exchange_category_wifi
        CredentialExchangeType.CustomFields -> R.string.credential_exchange_category_custom_items
        CredentialExchangeType.ApiKey,
        CredentialExchangeType.GeneratedPassword -> null
    }

}
