package com.letssplit.app.data

import android.content.Context
import com.letssplit.app.model.BankAccount
import com.letssplit.app.model.Profile
import com.letssplit.app.model.SavedContact
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Saved people and bank accounts, kept on the device. */
class ProfileRepository(context: Context) {
    private val prefs = context.getSharedPreferences("profile", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _profile = MutableStateFlow(
        runCatching { json.decodeFromString<Profile>(prefs.getString(KEY, null) ?: "") }
            .getOrDefault(Profile())
    )
    val profile: StateFlow<Profile> = _profile.asStateFlow()

    private fun update(transform: (Profile) -> Profile) {
        val updated = transform(_profile.value)
        _profile.value = updated
        prefs.edit().putString(KEY, json.encodeToString(updated)).apply()
    }

    /** Adds the contact, or updates the phone of an existing one with the same name. */
    fun upsertContact(name: String, phone: String) {
        val n = name.trim()
        if (n.isEmpty()) return
        update { p ->
            val i = p.contacts.indexOfFirst { it.name.equals(n, ignoreCase = true) }
            val list = if (i < 0) p.contacts + SavedContact(name = n, phone = phone.trim())
            else p.contacts.toMutableList().also {
                it[i] = it[i].copy(phone = phone.trim().ifBlank { it[i].phone })
            }
            p.copy(contacts = list.sortedBy { it.name.lowercase() })
        }
    }

    fun saveContact(contact: SavedContact) = update { p ->
        val list = p.contacts.filterNot { it.id == contact.id } + contact
        p.copy(contacts = list.sortedBy { it.name.lowercase() })
    }

    fun deleteContact(id: String) = update { p -> p.copy(contacts = p.contacts.filterNot { it.id == id }) }

    fun saveAccount(account: BankAccount) = update { p ->
        val i = p.accounts.indexOfFirst { it.id == account.id }
        p.copy(accounts = if (i < 0) p.accounts + account else p.accounts.toMutableList().also { it[i] = account })
    }

    fun deleteAccount(id: String) = update { p -> p.copy(accounts = p.accounts.filterNot { it.id == id }) }

    private companion object {
        const val KEY = "profile_json"
    }
}
