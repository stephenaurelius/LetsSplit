package com.letssplit.app.model

import kotlinx.serialization.Serializable
import java.util.UUID

/** A reusable person: name plus an optional phone number. */
@Serializable
data class SavedContact(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val phone: String = "",
)

/** A bank account that is printed under the shared summary as the place to transfer to. */
@Serializable
data class BankAccount(
    val id: String = UUID.randomUUID().toString(),
    val holder: String,
    val bank: String,
    val number: String,
    val includeInShare: Boolean = true,
)

@Serializable
data class Profile(
    val contacts: List<SavedContact> = emptyList(),
    val accounts: List<BankAccount> = emptyList(),
)

/** Name and phone being edited in the people dialog. */
data class PersonDraft(val name: String, val phone: String = "")
