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

package proton.android.pass.features.credentials.exchange.export.presentation

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.WorkerThread
import androidx.credentials.providerevents.IntentHandler
import androidx.credentials.providerevents.transfer.ImportCredentialsResponse
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * Writes the CXF payload to the content URI the importer reads it from.
 *
 * The payload goes through the URI rather than the result intent because a full vault can exceed
 * the binder transaction limit. The URI permission is granted to the app, so the application
 * context can write it and the payload never has to reach the UI layer.
 */
internal class CredentialExportResponseWriter @Inject constructor(
    @param:ApplicationContext private val context: Context
) {

    @WorkerThread
    fun write(uri: Uri, payload: String) {
        IntentHandler.setImportCredentialsResponse(
            context = context,
            uri = uri,
            intent = Intent(),
            response = ImportCredentialsResponse(responseJson = payload)
        )
    }

}
