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

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import proton.android.pass.common.api.None
import proton.android.pass.common.api.Some
import proton.android.pass.common.fakes.FakeAppDispatchers
import proton.android.pass.commonrust.api.credentialexchange.CredentialExchangeImportResult
import proton.android.pass.commonrust.api.credentialexchange.CredentialExchangeImportedItem
import proton.android.pass.commonrust.api.credentialexchange.CredentialExchangeImportedVault
import proton.android.pass.commonrust.fakes.FakeCredentialExchangeSerializer
import proton.android.pass.crypto.fakes.context.FakeEncryptionContextProvider
import proton.android.pass.data.api.repositories.ImportItemsResult
import proton.android.pass.data.api.usecases.credentialexchange.CredentialExchangePolicy
import proton.android.pass.data.api.usecases.credentialexchange.NoVaultAvailableForImportException
import proton.android.pass.data.api.usecases.defaultvault.VaultWithFolder
import proton.android.pass.data.fakes.repositories.FakeItemRepository
import proton.android.pass.data.fakes.usecases.FakeCanCreateVault
import proton.android.pass.data.fakes.usecases.FakeCreateVault
import proton.android.pass.data.fakes.usecases.FakeObserveDefaultVault
import proton.android.pass.data.fakes.usecases.FakeObserveVaults
import proton.android.pass.data.fakes.usecases.credentialexchange.FakeGetCredentialExchangePolicy
import proton.android.pass.domain.ItemId
import proton.android.pass.domain.ShareColor
import proton.android.pass.domain.ShareIcon
import proton.android.pass.domain.ShareId
import proton.android.pass.domain.ShareRole
import proton.android.pass.domain.UserId
import proton.android.pass.domain.VaultProperties
import proton.android.pass.domain.VaultWithItemCount
import proton.android.pass.test.domain.ShareTestFactory
import proton.android.pass.test.domain.VaultTestFactory
import kotlin.test.assertFailsWith

internal class ImportCredentialsFromCxfImplTest {

    private lateinit var instance: ImportCredentialsFromCxfImpl

    private lateinit var getCredentialExchangePolicy: FakeGetCredentialExchangePolicy
    private lateinit var serializer: FakeCredentialExchangeSerializer
    private lateinit var canCreateVault: FakeCanCreateVault
    private lateinit var createVault: FakeCreateVault
    private lateinit var observeVaults: FakeObserveVaults
    private lateinit var observeDefaultVault: FakeObserveDefaultVault
    private lateinit var itemRepository: FakeItemRepository

    @Before
    internal fun setup() {
        getCredentialExchangePolicy = FakeGetCredentialExchangePolicy()
        serializer = FakeCredentialExchangeSerializer()
        canCreateVault = FakeCanCreateVault()
        createVault = FakeCreateVault()
        observeVaults = FakeObserveVaults()
        observeDefaultVault = FakeObserveDefaultVault()
        itemRepository = FakeItemRepository()

        instance = ImportCredentialsFromCxfImpl(
            getCredentialExchangePolicy = getCredentialExchangePolicy,
            credentialExchangeSerializer = serializer,
            canCreateVault = canCreateVault,
            createVault = createVault,
            observeVaults = observeVaults,
            observeDefaultVault = observeDefaultVault,
            itemRepository = itemRepository,
            encryptionContextProvider = FakeEncryptionContextProvider(),
            appDispatchers = FakeAppDispatchers()
        )
    }

    @Test
    internal fun `GIVEN vaults can be created WHEN importing THEN each collection gets its own vault`() = runTest {
        canCreateVault.sendValue(true)
        createVault.setResult(Result.success(ShareTestFactory.Vault.create(id = CREATED_SHARE_ID)))
        serializer.setImportResult {
            importResult(
                importedVault(name = "Personal", itemCount = 2),
                importedVault(name = "Work", itemCount = 1)
            )
        }

        val summary = instance(userId = USER_ID, payload = PAYLOAD, sourceName = SOURCE_NAME)

        assertThat(createVault.memory()).hasSize(2)
        assertThat(itemRepository.getImportItemsMemory().map { it.first }).containsExactly(
            ShareId(CREATED_SHARE_ID),
            ShareId(CREATED_SHARE_ID)
        )
        assertThat(summary.importedItemCount).isEqualTo(3)
        assertThat(summary.createdVaultCount).isEqualTo(2)
    }

    @Test
    internal fun `GIVEN vaults cannot be created WHEN importing THEN items go to the default vault`() = runTest {
        canCreateVault.sendValue(false)
        observeDefaultVault.emitValue(Some(defaultVault(shareId = DEFAULT_SHARE_ID)))
        serializer.setImportResult {
            importResult(
                importedVault(name = "Personal", itemCount = 2),
                importedVault(name = "Work", itemCount = 1)
            )
        }

        val summary = instance(userId = USER_ID, payload = PAYLOAD, sourceName = SOURCE_NAME)

        assertThat(createVault.memory()).isEmpty()
        assertThat(itemRepository.getImportItemsMemory().map { it.first }).containsExactly(
            ShareId(DEFAULT_SHARE_ID),
            ShareId(DEFAULT_SHARE_ID)
        )
        assertThat(summary.importedItemCount).isEqualTo(3)
        assertThat(summary.createdVaultCount).isEqualTo(0)
    }

    @Test
    internal fun `GIVEN vault creation fails WHEN importing THEN items go to the default vault`() = runTest {
        canCreateVault.sendValue(true)
        createVault.setResult(Result.failure(IllegalStateException("limit reached")))
        observeDefaultVault.emitValue(Some(defaultVault(shareId = DEFAULT_SHARE_ID)))
        serializer.setImportResult { importResult(importedVault(name = "Personal", itemCount = 1)) }

        val summary = instance(userId = USER_ID, payload = PAYLOAD, sourceName = SOURCE_NAME)

        assertThat(itemRepository.getImportItemsMemory().single().first).isEqualTo(ShareId(DEFAULT_SHARE_ID))
        assertThat(summary.createdVaultCount).isEqualTo(0)
    }

    @Test
    internal fun `GIVEN no default vault WHEN importing THEN items go to the first owned writable vault`() = runTest {
        canCreateVault.sendValue(false)
        observeDefaultVault.emitValue(None)
        observeVaults.sendResult(
            Result.success(
                listOf(
                    VaultTestFactory.create(shareId = ShareId("read-only"), userId = USER_ID, role = ShareRole.Read),
                    VaultTestFactory.create(shareId = ShareId("owned"), userId = USER_ID, isOwned = true)
                )
            )
        )
        serializer.setImportResult { importResult(importedVault(name = "Personal", itemCount = 1)) }

        instance(userId = USER_ID, payload = PAYLOAD, sourceName = SOURCE_NAME)

        assertThat(itemRepository.getImportItemsMemory().single().first).isEqualTo(ShareId("owned"))
    }

    @Test
    internal fun `GIVEN no writable vault WHEN importing THEN throws`() = runTest {
        canCreateVault.sendValue(false)
        observeDefaultVault.emitValue(None)
        observeVaults.sendResult(
            Result.success(
                listOf(VaultTestFactory.create(shareId = ShareId("read-only"), userId = USER_ID, role = ShareRole.Read))
            )
        )
        serializer.setImportResult { importResult(importedVault(name = "Personal", itemCount = 1)) }

        assertFailsWith<NoVaultAvailableForImportException> {
            instance(userId = USER_ID, payload = PAYLOAD, sourceName = SOURCE_NAME)
        }
    }

    @Test
    internal fun `GIVEN collections without a name WHEN importing THEN they share a vault named after the source`() =
        runTest {
            canCreateVault.sendValue(true)
            createVault.setResult(Result.success(ShareTestFactory.Vault.create(id = CREATED_SHARE_ID)))
            serializer.setImportResult {
                importResult(
                    importedVault(name = null, itemCount = 1),
                    importedVault(name = " ", itemCount = 2)
                )
            }

            val summary = instance(userId = USER_ID, payload = PAYLOAD, sourceName = SOURCE_NAME)

            assertThat(createVault.memory()).hasSize(1)
            assertThat(itemRepository.getImportItemsMemory().single().second).hasSize(3)
            assertThat(summary.importedItemCount).isEqualTo(3)
        }

    @Test
    internal fun `GIVEN empty collections WHEN importing THEN no vault is created`() = runTest {
        canCreateVault.sendValue(true)
        serializer.setImportResult { importResult(importedVault(name = "Empty", itemCount = 0)) }

        val summary = instance(userId = USER_ID, payload = PAYLOAD, sourceName = SOURCE_NAME)

        assertThat(createVault.memory()).isEmpty()
        assertThat(itemRepository.getImportItemsMemory()).isEmpty()
        assertThat(summary.importedItemCount).isEqualTo(0)
    }

    @Test
    internal fun `GIVEN organization policy WHEN importing THEN serializer receives the restrictions`() = runTest {
        getCredentialExchangePolicy.setResult(
            Result.success(CredentialExchangePolicy(canExport = true, canStoreTotp = false, canStorePasskeys = false))
        )

        instance(userId = USER_ID, payload = PAYLOAD, sourceName = SOURCE_NAME)

        val (payload, options) = serializer.getImportMemory().single()
        assertThat(payload).isEqualTo(PAYLOAD)
        assertThat(options.allowTotp).isFalse()
        assertThat(options.allowPasskeys).isFalse()
    }

    @Test
    internal fun `GIVEN some items fail WHEN importing THEN summary reports them`() = runTest {
        canCreateVault.sendValue(true)
        createVault.setResult(Result.success(ShareTestFactory.Vault.create(id = CREATED_SHARE_ID)))
        itemRepository.setImportItemsResult { items ->
            ImportItemsResult(importedItemIds = listOf(ItemId("imported")), failedItemCount = items.size - 1)
        }
        serializer.setImportResult { importResult(importedVault(name = "Personal", itemCount = 3)) }

        val summary = instance(userId = USER_ID, payload = PAYLOAD, sourceName = SOURCE_NAME)

        assertThat(summary.importedItemCount).isEqualTo(1)
        assertThat(summary.failedItemCount).isEqualTo(2)
    }

    private fun importResult(vararg vaults: CredentialExchangeImportedVault) = CredentialExchangeImportResult(
        vaults = vaults.toList(),
        skippedItemCount = 0,
        warnings = emptyList()
    )

    private fun importedVault(name: String?, itemCount: Int) = CredentialExchangeImportedVault(
        properties = name?.let {
            VaultProperties(name = it, description = "", icon = ShareIcon.Icon1, color = ShareColor.Color1)
        },
        items = List(itemCount) { CredentialExchangeImportedItem(serializedContent = byteArrayOf(1, 2, 3)) }
    )

    private fun defaultVault(shareId: String) = VaultWithFolder(
        vault = VaultWithItemCount(
            vault = VaultTestFactory.create(shareId = ShareId(shareId), userId = USER_ID),
            activeItemCount = 0,
            trashedItemCount = 0
        ),
        folderId = None
    )

    private companion object {

        private val USER_ID = UserId("user-id")

        private const val PAYLOAD = "{\"version\":1}"

        private const val SOURCE_NAME = "Other app"

        private const val CREATED_SHARE_ID = "created-share"

        private const val DEFAULT_SHARE_ID = "default-share"

    }

}
