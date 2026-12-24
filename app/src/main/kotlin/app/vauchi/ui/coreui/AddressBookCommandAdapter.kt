// SPDX-FileCopyrightText: 2026 Mattia Egloff <mattia.egloff@pm.me>
// SPDX-License-Identifier: GPL-3.0-or-later

package app.vauchi.ui.coreui

import android.content.Context
import app.vauchi.contract.Command
import app.vauchi.contract.ContractJson
import app.vauchi.hardware.addressbook.AndroidAddressBookExecutor
import java.util.concurrent.Executor

internal class AddressBookCommandAdapter(
    context: Context,
    ioExecutor: Executor? = null,
    private val onEventJson: (String) -> Boolean,
) : AddressBookCommandPort, AutoCloseable {
    private val executor =
        AndroidAddressBookExecutor(context, ioExecutor) { event ->
            onEventJson(ContractJson.encodeEvent(event))
        }

    override fun hasPermission(): Boolean = executor.hasPermission()

    override fun execute(command: Command): Boolean = executor.execute(command)

    override fun close() = executor.close()
}
