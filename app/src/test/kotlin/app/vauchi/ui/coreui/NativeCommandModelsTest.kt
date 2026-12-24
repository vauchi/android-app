// SPDX-FileCopyrightText: 2026 Mattia Egloff <mattia.egloff@pm.me>
//
// SPDX-License-Identifier: GPL-3.0-or-later

package app.vauchi.ui.coreui

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeCommandModelsTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun orientation_restore_decodes_as_null() {
        val command =
            json.decodeFromString<CommandDTO>(
                """{"SetOrientationLock":{"orientation":null}}""",
            )

        assertTrue(command is CommandDTO.SetOrientationLock)
        assertNull((command as CommandDTO.SetOrientationLock).orientation)
    }

    @Test
    fun ble_stop_commands_decode_from_their_wire_strings() {
        assertEquals(
            CommandDTO.BleStopAdvertising,
            json.decodeFromString<CommandDTO>("\"BleStopAdvertising\""),
        )
        assertEquals(
            CommandDTO.BleStopScanning,
            json.decodeFromString<CommandDTO>("\"BleStopScanning\""),
        )
    }

    @Test
    fun unknown_native_command_fails_visible() {
        val command = json.decodeFromString<CommandDTO>("""{"FutureEffect":{}}""")

        assertEquals(CommandDTO.Unknown("FutureEffect"), command)
    }

    /**
     * Core computes the wait (earliest, never past the deadline) and sends it
     * as `delay_millis`; Android used to derive it and ignored the deadline
     * (vauchi/private#548).
     */
    @Test
    fun schedule_wakeup_waits_cores_delay_never_past_the_deadline() {
        val command =
            json.decodeFromString<CommandDTO>(
                """{"ScheduleWakeup":{"earliest_secs":5,"deadline_secs":2,""" +
                    """"min_interval_secs":1,"earliest_millis":null,"delay_millis":2000}}""",
            )

        assertEquals(2000L, (command as CommandDTO.ScheduleWakeup).waitMillis)
    }

    @Test
    fun request_biometric_unlock_decodes_from_unit_variant() {
        val command = json.decodeFromString<CommandDTO>(""""RequestBiometricUnlock"""")

        assertEquals(CommandDTO.RequestBiometricUnlock, command)
    }

    @Test
    fun create_user_presence_secret_carries_cores_prompt_and_binding() {
        for ((wire, binding) in listOf(
            "biometry" to UserPresenceBinding.BIOMETRY,
            "device_credential" to UserPresenceBinding.DEVICE_CREDENTIAL,
        )) {
            val command =
                json.decodeFromString<CommandDTO>(
                    """{"CreateUserPresenceSecret":{"prompt":"Confirm it is you","binding":"$wire"}}""",
                )

            assertEquals(wire, CommandDTO.CreateUserPresenceSecret("Confirm it is you", binding), command)
        }
    }

    /** An unknown or absent binding must not pick a seal (vauchi/private#778). */
    @Test
    fun an_unknown_or_missing_binding_decodes_to_none() {
        for (payload in listOf(
            """{"prompt":"p","binding":"face_or_pin"}""",
            """{"prompt":"p","binding":null}""",
            """{"prompt":"p"}""",
        )) {
            val command = json.decodeFromString<CommandDTO>("""{"CreateUserPresenceSecret":$payload}""")

            assertEquals(payload, CommandDTO.CreateUserPresenceSecret("p", null), command)
        }
    }

    @Test
    fun reveal_user_presence_secret_carries_cores_prompt() {
        val command =
            json.decodeFromString<CommandDTO>(
                """{"RevealUserPresenceSecret":{"prompt":"Bestätige, dass du es bist"}}""",
            )

        assertEquals(CommandDTO.RevealUserPresenceSecret("Bestätige, dass du es bist"), command)
    }

    // @scenario: contacts_management :: An opted-in contact update reaches the phone address book
    @Test
    fun address_book_commands_decode_contact_and_field_values() {
        val upsert =
            json.decodeFromString<CommandDTO>(
                """{"UpsertAddressBookContact":{"contact_id":"c1","display_name":"Böb",""" +
                    """"fields":[{"field_type":"phone","label":"Mobile","value":"+41 79 000 00 01"},""" +
                    """{"field_type":"email","label":"Work","value":"bob@example.invalid"}]}}""",
            )
        val remove =
            json.decodeFromString<CommandDTO>(
                """{"RemoveAddressBookContact":{"contact_id":"c1"}}""",
            )

        assertEquals(
            CommandDTO.UpsertAddressBookContact(
                "c1",
                "Böb",
                listOf(
                    AddressBookFieldDTO("phone", "Mobile", "+41 79 000 00 01"),
                    AddressBookFieldDTO("email", "Work", "bob@example.invalid"),
                ),
            ),
            upsert,
        )
        assertEquals(CommandDTO.RemoveAddressBookContact("c1"), remove)
    }
}
