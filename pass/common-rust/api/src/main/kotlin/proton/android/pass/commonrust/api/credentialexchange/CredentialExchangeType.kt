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

package proton.android.pass.commonrust.api.credentialexchange

/**
 * Credential types defined by the FIDO Credential Exchange Format (CXF).
 *
 * [wireValue] is the identifier used on the wire by CXF and by the Android credential transfer API.
 */
enum class CredentialExchangeType(val wireValue: String) {
    BasicAuth("basic-auth"),
    Passkey("passkey"),
    Totp("totp"),
    Note("note"),
    CreditCard("credit-card"),
    Address("address"),
    PersonName("person-name"),
    DriversLicense("drivers-license"),
    IdentityDocument("identity-document"),
    Passport("passport"),
    SshKey("ssh-key"),
    Wifi("wifi"),
    CustomFields("custom-fields"),
    ApiKey("api-key"),
    GeneratedPassword("generated-password");

    companion object {

        /** Types Proton Pass can produce when exporting. */
        val exportable: Set<CredentialExchangeType> = setOf(
            BasicAuth,
            Passkey,
            Totp,
            Note,
            CreditCard,
            Address,
            PersonName,
            DriversLicense,
            IdentityDocument,
            Passport,
            SshKey,
            Wifi,
            CustomFields
        )

        /** Types Proton Pass can consume when importing. */
        val importable: Set<CredentialExchangeType> = entries.toSet()

        /** Types that are all produced from a single Proton identity item. */
        val identityTypes: Set<CredentialExchangeType> = setOf(
            Address,
            PersonName,
            DriversLicense,
            IdentityDocument,
            Passport
        )

        fun fromWireValue(value: String): CredentialExchangeType? = entries.firstOrNull { it.wireValue == value }

    }

}
