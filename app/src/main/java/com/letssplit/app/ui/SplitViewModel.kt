package com.letssplit.app.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.letssplit.app.data.HistoryRepository
import com.letssplit.app.data.ProfileRepository
import com.letssplit.app.model.AppCurrency
import com.letssplit.app.model.Bill
import com.letssplit.app.model.BillItem
import com.letssplit.app.model.Charge
import com.letssplit.app.model.BankAccount
import com.letssplit.app.model.Person
import com.letssplit.app.model.PersonDraft
import com.letssplit.app.model.Profile
import com.letssplit.app.model.SavedContact
import com.letssplit.app.model.defaultPersonName
import com.letssplit.app.ocr.ReceiptScanner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SplitUiState(
    val bill: Bill = Bill(),
    val currency: AppCurrency? = null,
    val isScanning: Boolean = false,
    val showPeopleDialog: Boolean = false,
    val notice: String? = null,
    val error: String? = null,
)

class SplitViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = HistoryRepository(app)
    val history: StateFlow<List<Bill>> = repo.history

    private val profileRepo = ProfileRepository(app)
    val profile: StateFlow<Profile> = profileRepo.profile

    fun saveContact(contact: SavedContact) = profileRepo.saveContact(contact)
    fun deleteContact(id: String) = profileRepo.deleteContact(id)
    fun saveAccount(account: BankAccount) = profileRepo.saveAccount(account)
    fun deleteAccount(id: String) = profileRepo.deleteAccount(id)

    private val prefs = app.getSharedPreferences("settings", Context.MODE_PRIVATE)

    // Null until the user has picked a currency once
    private val _state = MutableStateFlow(
        prefs.getString(KEY_CURRENCY, null).let { code ->
            val saved = AppCurrency.fromCodeOrNull(code)
            SplitUiState(
                bill = Bill(currencyCode = (saved ?: AppCurrency.DEFAULT).code),
                currency = saved,
            )
        }
    )
    val state: StateFlow<SplitUiState> = _state.asStateFlow()

    private var nextId = 1L
    private fun newId() = nextId++

    init {
        viewModelScope.launch { repo.load() }
    }

    // ---------- Step 1: bill input ----------

    /** The currency must be chosen before scanning: it decides how amounts on the receipt are read. */
    fun setCurrency(currency: AppCurrency) {
        prefs.edit().putString(KEY_CURRENCY, currency.code).apply()
        _state.update { it.copy(currency = currency, bill = it.bill.copy(currencyCode = currency.code)) }
    }

    fun scan(uri: Uri) {
        val currency = _state.value.currency ?: return
        if (_state.value.isScanning) return
        _state.update { it.copy(isScanning = true, error = null) }
        viewModelScope.launch {
            try {
                val result = ReceiptScanner.read(getApplication(), uri, currency)
                val items = result.items.map { BillItem(newId(), it.name, it.price, qty = it.qty) }
                val charges = result.charges.map { Charge(newId(), it.name, it.amount) }
                _state.value = SplitUiState(
                    bill = Bill(
                        items = items,
                        charges = charges,
                        receiptTotal = result.total,
                        currencyCode = currency.code,
                    ),
                    currency = currency,
                    showPeopleDialog = true,
                    notice = if (items.isEmpty())
                        "We couldn't read any items. Add them manually below."
                    else
                        "Found ${items.size} items. Tap any item to fix its name or price.",
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(isScanning = false, error = "Couldn't read that photo. Try again with better light.")
                }
            }
        }
    }

    fun startManual() {
        val currency = _state.value.currency ?: AppCurrency.DEFAULT
        _state.value = SplitUiState(
            bill = Bill(currencyCode = currency.code),
            currency = currency,
            showPeopleDialog = true,
            notice = "Add each item from the bill below.",
        )
    }

    fun clearError() = _state.update { it.copy(error = null) }
    fun dismissNotice() = _state.update { it.copy(notice = null) }

    // ---------- Step 2: people ----------

    fun openPeopleDialog() = _state.update { it.copy(showPeopleDialog = true) }
    fun closePeopleDialog() = _state.update { it.copy(showPeopleDialog = false) }

    fun setPeople(drafts: List<PersonDraft>) {
        val people = drafts.mapIndexed { i, d ->
            Person(i, d.name.trim().ifBlank { defaultPersonName(i) }, d.phone.trim())
        }
        // Remember real names (not the "Person A" placeholders) for next time
        drafts.forEachIndexed { i, d ->
            if (d.name.isNotBlank() && d.name.trim() != defaultPersonName(i)) profileRepo.upsertContact(d.name, d.phone)
        }
        val valid = people.map { it.id }.toSet()
        _state.update { s ->
            s.copy(
                showPeopleDialog = false,
                bill = s.bill.copy(
                    people = people,
                    items = s.bill.items.map { it.copy(assignees = it.assignees intersect valid, units = it.units.filterKeys { k -> k in valid }) },
                ),
            )
        }
    }

    // ---------- Step 3: assign ----------

    fun toggleAssignee(itemId: Long, personId: Int) = updateItems { item ->
        if (item.id != itemId) item
        else item.copy(
            assignees = if (personId in item.assignees) item.assignees - personId
            else item.assignees + personId,
            units = item.units - personId,
        )
    }

    fun setUnits(itemId: Long, personId: Int, units: Int) = updateItems { item ->
        if (item.id != itemId) item
        else {
            // Once units are customised, every assignee gets an explicit value
            val base = item.assignees.associateWith { item.weightOf(it) }
            item.copy(units = base + (personId to units.coerceIn(1, 999)))
        }
    }

    fun toggleEveryone(itemId: Long) {
        val all = _state.value.bill.people.map { it.id }.toSet()
        updateItems { item ->
            if (item.id != itemId) item
            else item.copy(assignees = if (item.assignees == all) emptySet() else all)
        }
    }

    /** [unitPrice] is the price of one unit; the stored price is the line total. */
    fun saveItem(id: Long?, name: String, unitPrice: Double, qty: Int) = updateBill { b ->
        val total = unitPrice * qty
        if (id == null) b.copy(items = b.items + BillItem(newId(), name, total, qty = qty))
        else b.copy(items = b.items.map { if (it.id == id) it.copy(name = name, price = total, qty = qty) else it })
    }

    fun deleteItem(id: Long) = updateBill { b -> b.copy(items = b.items.filterNot { it.id == id }) }

    fun saveCharge(id: Long?, name: String, amount: Double) = updateBill { b ->
        if (id == null) b.copy(charges = b.charges + Charge(newId(), name, amount))
        else b.copy(charges = b.charges.map { if (it.id == id) it.copy(name = name, amount = amount) else it })
    }

    fun deleteCharge(id: Long) = updateBill { b -> b.copy(charges = b.charges.filterNot { it.id == id }) }

    // ---------- Step 4/5: summary & history ----------

    fun setTitle(title: String) = updateBill { it.copy(title = title) }

    fun saveToHistory() {
        val bill = _state.value.bill
        val toSave = bill.copy(
            title = bill.displayTitle,
            createdAt = System.currentTimeMillis(),
        )
        viewModelScope.launch { repo.add(toSave) }
        reset()
    }

    fun deleteFromHistory(id: String) {
        viewModelScope.launch { repo.delete(id) }
    }

    fun reset() {
        val currency = _state.value.currency
        _state.value = SplitUiState(
            bill = Bill(currencyCode = (currency ?: AppCurrency.DEFAULT).code),
            currency = currency,
        )
    }

    private companion object {
        const val KEY_CURRENCY = "currency"
    }

    private fun updateBill(transform: (Bill) -> Bill) =
        _state.update { it.copy(bill = transform(it.bill)) }

    private fun updateItems(transform: (BillItem) -> BillItem) =
        updateBill { b -> b.copy(items = b.items.map(transform)) }
}
