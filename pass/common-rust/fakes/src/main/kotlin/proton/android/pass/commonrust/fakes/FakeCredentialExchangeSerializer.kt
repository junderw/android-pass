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

package proton.android.pass.commonrust.fakes

import proton.android.pass.commonrust.api.credentialexchange.CredentialExchangeExportRequest
import proton.android.pass.commonrust.api.credentialexchange.CredentialExchangeExportResult
import proton.android.pass.commonrust.api.credentialexchange.CredentialExchangeImportOptions
import proton.android.pass.commonrust.api.credentialexchange.CredentialExchangeImportResult
import proton.android.pass.commonrust.api.credentialexchange.CredentialExchangeSerializer
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeCredentialExchangeSerializer @Inject constructor() : CredentialExchangeSerializer {

    private var exportResult: (CredentialExchangeExportRequest) -> CredentialExchangeExportResult = { request ->
        CredentialExchangeExportResult(
            payload = "{}",
            exportedItemCount = request.vaults.sumOf { it.items.size },
            skippedItemCount = 0,
            warnings = emptyList()
        )
    }

    private var importResult: (String) -> CredentialExchangeImportResult = {
        CredentialExchangeImportResult(vaults = emptyList(), skippedItemCount = 0, warnings = emptyList())
    }

    private val exportMemory: MutableList<CredentialExchangeExportRequest> = mutableListOf()

    private val importMemory: MutableList<Pair<String, CredentialExchangeImportOptions>> = mutableListOf()

    fun setExportResult(delegate: (CredentialExchangeExportRequest) -> CredentialExchangeExportResult) {
        exportResult = delegate
    }

    fun setImportResult(delegate: (String) -> CredentialExchangeImportResult) {
        importResult = delegate
    }

    fun getExportMemory(): List<CredentialExchangeExportRequest> = exportMemory

    fun getImportMemory(): List<Pair<String, CredentialExchangeImportOptions>> = importMemory

    override fun export(request: CredentialExchangeExportRequest): CredentialExchangeExportResult {
        exportMemory.add(request)
        return exportResult(request)
    }

    override fun import(payload: String, options: CredentialExchangeImportOptions): CredentialExchangeImportResult {
        importMemory.add(payload to options)
        return importResult(payload)
    }

}
