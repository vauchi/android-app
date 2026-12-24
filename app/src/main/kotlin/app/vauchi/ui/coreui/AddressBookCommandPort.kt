// SPDX-FileCopyrightText: 2026 Mattia Egloff <mattia.egloff@pm.me>
// SPDX-License-Identifier: GPL-3.0-or-later

package app.vauchi.ui.coreui

import app.vauchi.contract.AddressBookField
import app.vauchi.contract.Command

const val ADDRESS_BOOK_TRANSPORT = "contacts"

interface AddressBookCommandPort {
    fun hasPermission(): Boolean

    fun execute(command: Command): Boolean
}

fun CommandDTO.toAddressBookCommand(): Command =
    when (this) {
        is CommandDTO.UpsertAddressBookContact ->
            Command.UpsertAddressBookContact(
                contactId,
                displayName,
                fields.map { AddressBookField(it.fieldType, it.label, it.value) },
            )
        is CommandDTO.RemoveAddressBookContact -> Command.RemoveAddressBookContact(contactId)
        else -> error("Not an address-book command: $this")
    }
