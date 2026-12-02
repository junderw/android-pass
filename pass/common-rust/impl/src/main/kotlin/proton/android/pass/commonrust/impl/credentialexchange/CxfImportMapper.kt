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

import proton.android.pass.commonrust.api.credentialexchange.CredentialExchangeImportOptions
import proton.android.pass.types.CustomSection as LibraryCustomSection
import proton.android.pass.types.ItemContent as LibraryItemContent
import proton.android.pass.types.ItemData as LibraryItemData
import proton.android.pass.types.ItemExtraField as LibraryItemExtraField
import proton.android.pass.types.ItemExtraFieldContent as LibraryItemExtraFieldContent

/**
 * Prepares an imported item to be stored.
 *
 * Returns null for items that cannot be created from an import (aliases need a server-side alias).
 * Passkeys and TOTP secrets are removed when the organization does not allow storing them.
 */
internal fun LibraryItemData.sanitizeForImport(options: CredentialExchangeImportOptions): LibraryItemData? {
    if (content is LibraryItemContent.Alias) return null

    val withAllowedPasskeys = if (options.allowPasskeys) this else withoutPasskeys()
    return if (options.allowTotp) withAllowedPasskeys else withAllowedPasskeys.withoutTotp()
}

private fun LibraryItemData.withoutPasskeys(): LibraryItemData = when (val itemContent = content) {
    is LibraryItemContent.Login -> copy(
        content = LibraryItemContent.Login(itemContent.v1.copy(passkeys = emptyList()))
    )

    else -> this
}

private fun LibraryItemData.withoutTotp(): LibraryItemData {
    val strippedContent = when (val itemContent = content) {
        is LibraryItemContent.Login -> LibraryItemContent.Login(itemContent.v1.copy(totpUri = ""))
        is LibraryItemContent.Custom -> LibraryItemContent.Custom(
            itemContent.v1.copy(sections = itemContent.v1.sections.withoutTotpFields())
        )

        is LibraryItemContent.SshKey -> LibraryItemContent.SshKey(
            itemContent.v1.copy(sections = itemContent.v1.sections.withoutTotpFields())
        )

        is LibraryItemContent.Wifi -> LibraryItemContent.Wifi(
            itemContent.v1.copy(sections = itemContent.v1.sections.withoutTotpFields())
        )

        is LibraryItemContent.Identity -> LibraryItemContent.Identity(
            itemContent.v1.copy(
                extraPersonalDetails = itemContent.v1.extraPersonalDetails.withoutTotp(),
                extraAddressDetails = itemContent.v1.extraAddressDetails.withoutTotp(),
                extraContactDetails = itemContent.v1.extraContactDetails.withoutTotp(),
                extraWorkDetails = itemContent.v1.extraWorkDetails.withoutTotp(),
                extraSections = itemContent.v1.extraSections.withoutTotpFields()
            )
        )

        is LibraryItemContent.Note,
        is LibraryItemContent.CreditCard,
        is LibraryItemContent.Alias -> itemContent
    }

    return copy(content = strippedContent, extraFields = extraFields.withoutTotp())
}

private fun List<LibraryItemExtraField>.withoutTotp(): List<LibraryItemExtraField> =
    filterNot { field -> field.content is LibraryItemExtraFieldContent.Totp }

private fun List<LibraryCustomSection>.withoutTotpFields(): List<LibraryCustomSection> =
    map { section -> section.copy(sectionFields = section.sectionFields.withoutTotp()) }
