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

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import proton.android.pass.commonrust.api.credentialexchange.CredentialExchangeImportOptions
import proton.android.pass.commonrust.api.credentialexchange.CredentialExchangeType
import proton.android.pass.types.AliasItem as LibraryAliasItem
import proton.android.pass.types.CustomItem as LibraryCustomItem
import proton.android.pass.types.CustomSection as LibraryCustomSection
import proton.android.pass.types.ItemContent as LibraryItemContent
import proton.android.pass.types.ItemData as LibraryItemData
import proton.android.pass.types.ItemExtraField as LibraryItemExtraField
import proton.android.pass.types.ItemExtraFieldContent as LibraryItemExtraFieldContent
import proton.android.pass.types.LoginItem as LibraryLoginItem
import proton.android.pass.types.NoteItem as LibraryNoteItem
import proton.android.pass.types.Passkey as LibraryPasskey

internal class CxfMappersTest {

    @Test
    internal fun `WHEN only passkeys are requested THEN login keeps passkeys and drops password data`() {
        val restricted = requireNotNull(loginItem().restrictToCredentialTypes(setOf(CredentialExchangeType.Passkey)))

        val login = (restricted.content as LibraryItemContent.Login).v1
        assertThat(login.passkeys).hasSize(1)
        assertThat(login.password).isEmpty()
        assertThat(login.username).isEmpty()
        assertThat(login.email).isEmpty()
        assertThat(login.totpUri).isEmpty()
        assertThat(login.urls).containsExactly(URL)
        assertThat(restricted.note).isEmpty()
        assertThat(restricted.extraFields).isEmpty()
    }

    @Test
    internal fun `WHEN only basic auth is requested THEN login drops passkeys and totp`() {
        val restricted = requireNotNull(loginItem().restrictToCredentialTypes(setOf(CredentialExchangeType.BasicAuth)))

        val login = (restricted.content as LibraryItemContent.Login).v1
        assertThat(login.password).isEqualTo(PASSWORD)
        assertThat(login.email).isEqualTo(EMAIL)
        assertThat(login.passkeys).isEmpty()
        assertThat(login.totpUri).isEmpty()
        assertThat(restricted.note).isEqualTo(NOTE)
        assertThat(restricted.extraFields).hasSize(2)
    }

    @Test
    internal fun `WHEN all login types are requested THEN login is unchanged`() {
        val item = loginItem()

        val restricted = requireNotNull(
            item.restrictToCredentialTypes(
                setOf(CredentialExchangeType.BasicAuth, CredentialExchangeType.Passkey, CredentialExchangeType.Totp)
            )
        )

        val login = (restricted.content as LibraryItemContent.Login).v1
        assertThat(login.password).isEqualTo(PASSWORD)
        assertThat(login.totpUri).isEqualTo(TOTP_URI)
        assertThat(login.passkeys).hasSize(1)
        assertThat(restricted.extraFields).isEqualTo(item.extraFields)
    }

    @Test
    internal fun `WHEN passkeys are requested for a login without passkeys THEN login is excluded`() {
        val restricted = loginItem(withPasskey = false)
            .restrictToCredentialTypes(setOf(CredentialExchangeType.Passkey))

        assertThat(restricted).isNull()
    }

    @Test
    internal fun `WHEN note type is not requested THEN note is excluded`() {
        val restricted = noteItem().restrictToCredentialTypes(setOf(CredentialExchangeType.BasicAuth))

        assertThat(restricted).isNull()
    }

    @Test
    internal fun `WHEN note type is requested THEN note is kept`() {
        val item = noteItem()

        val restricted = item.restrictToCredentialTypes(setOf(CredentialExchangeType.Note))

        assertThat(restricted).isEqualTo(item)
    }

    @Test
    internal fun `WHEN exporting an alias THEN alias is excluded`() {
        val restricted = aliasItem().restrictToCredentialTypes(CredentialExchangeType.exportable)

        assertThat(restricted).isNull()
    }

    @Test
    internal fun `WHEN importing an alias THEN alias is skipped`() {
        val sanitized = aliasItem().sanitizeForImport(ALLOW_ALL)

        assertThat(sanitized).isNull()
    }

    @Test
    internal fun `WHEN importing with everything allowed THEN login is unchanged`() {
        val item = loginItem()

        val sanitized = item.sanitizeForImport(ALLOW_ALL)

        assertThat(sanitized).isSameInstanceAs(item)
    }

    @Test
    internal fun `WHEN passkeys are not allowed on import THEN passkeys are removed`() {
        val sanitized = requireNotNull(loginItem().sanitizeForImport(ALLOW_ALL.copy(allowPasskeys = false)))

        val login = (sanitized.content as LibraryItemContent.Login).v1
        assertThat(login.passkeys).isEmpty()
        assertThat(login.totpUri).isEqualTo(TOTP_URI)
    }

    @Test
    internal fun `WHEN totp is not allowed on import THEN totp uri and totp fields are removed`() {
        val sanitized = requireNotNull(loginItem().sanitizeForImport(ALLOW_ALL.copy(allowTotp = false)))

        val login = (sanitized.content as LibraryItemContent.Login).v1
        assertThat(login.totpUri).isEmpty()
        assertThat(login.passkeys).hasSize(1)
        assertThat(sanitized.extraFields.map { it.name }).containsExactly(TEXT_FIELD_NAME)
    }

    @Test
    internal fun `WHEN totp is not allowed on import THEN totp fields in sections are removed`() {
        val item = LibraryItemData(
            title = "Custom",
            note = "",
            itemUuid = "custom-uuid",
            content = LibraryItemContent.Custom(
                LibraryCustomItem(
                    sections = listOf(
                        LibraryCustomSection(sectionName = "Section", sectionFields = extraFields())
                    )
                )
            ),
            extraFields = emptyList(),
            platformSpecific = null,
            customIcon = null
        )

        val sanitized = requireNotNull(item.sanitizeForImport(ALLOW_ALL.copy(allowTotp = false)))

        val custom = (sanitized.content as LibraryItemContent.Custom).v1
        assertThat(custom.sections.single().sectionFields.map { it.name }).containsExactly(TEXT_FIELD_NAME)
    }

    private fun loginItem(withPasskey: Boolean = true) = LibraryItemData(
        title = "Login",
        note = NOTE,
        itemUuid = "login-uuid",
        content = LibraryItemContent.Login(
            LibraryLoginItem(
                email = EMAIL,
                username = "user",
                password = PASSWORD,
                urls = listOf(URL),
                totpUri = TOTP_URI,
                passkeys = if (withPasskey) listOf(passkey()) else emptyList(),
                autofillUrls = emptyList()
            )
        ),
        extraFields = extraFields(),
        platformSpecific = null,
        customIcon = null
    )

    private fun noteItem() = LibraryItemData(
        title = "Note",
        note = NOTE,
        itemUuid = "note-uuid",
        content = LibraryItemContent.Note(LibraryNoteItem()),
        extraFields = emptyList(),
        platformSpecific = null,
        customIcon = null
    )

    private fun aliasItem() = LibraryItemData(
        title = "Alias",
        note = "",
        itemUuid = "alias-uuid",
        content = LibraryItemContent.Alias(LibraryAliasItem()),
        extraFields = emptyList(),
        platformSpecific = null,
        customIcon = null
    )

    private fun extraFields() = listOf(
        LibraryItemExtraField(name = TEXT_FIELD_NAME, content = LibraryItemExtraFieldContent.Text("value")),
        LibraryItemExtraField(name = "2FA", content = LibraryItemExtraFieldContent.Totp(TOTP_URI))
    )

    private fun passkey() = LibraryPasskey(
        keyId = "key-id",
        content = byteArrayOf(1),
        domain = "example.com",
        rpId = "example.com",
        rpName = "Example",
        userName = "user",
        userDisplayName = "User",
        userId = byteArrayOf(2),
        createTime = 0u,
        note = "",
        credentialId = byteArrayOf(3),
        userHandle = byteArrayOf(4),
        creationData = null
    )

    private companion object {

        private const val EMAIL = "user@example.com"
        private const val PASSWORD = "hunter2"
        private const val NOTE = "A note"
        private const val URL = "https://example.com"
        private const val TOTP_URI = "otpauth://totp/Example:user?secret=JBSWY3DPEHPK3PXP"
        private const val TEXT_FIELD_NAME = "Text field"

        private val ALLOW_ALL = CredentialExchangeImportOptions(allowTotp = true, allowPasskeys = true)

    }

}
