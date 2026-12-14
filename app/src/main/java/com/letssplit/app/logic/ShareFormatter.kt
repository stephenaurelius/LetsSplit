package com.letssplit.app.logic

import android.content.Context
import android.content.Intent
import com.letssplit.app.model.BankAccount
import com.letssplit.app.model.Bill
import com.letssplit.app.model.formatDate
import kotlin.math.abs

/**
 * Plain text with WhatsApp/Telegram markdown (*bold*, _italic_):
 * readable everywhere, copy-paste friendly, and each friend can find their name fast.
 */
object ShareFormatter {
    fun format(bill: Bill, result: SplitResult, accounts: List<BankAccount> = emptyList()): String = buildString {
        val dec = bill.usesDecimals
        appendLine("🧾 *${bill.displayTitle}*")
        appendLine("${formatDate(bill.createdAt)} · ${bill.people.size} people")
        appendLine()
        for (share in result.shares) {
            appendLine("👤 *${share.person.name}* — *${Money.format(share.total, dec, bill.currency)}*")
            for (line in share.lines) {
                val suffix = if (line.splitCount > 1) " (1/${line.splitCount})" else ""
                appendLine("   • ${line.label}$suffix — ${Money.format(line.amount, dec, bill.currency)}")
            }
            if (abs(share.chargesShare) >= 0.005) {
                appendLine("   • Tax/service/discount — ${Money.format(share.chargesShare, dec, bill.currency)}")
            }
            appendLine()
        }
        appendLine("💰 *Total: ${Money.format(result.grandTotal, dec, bill.currency)}*")
        val transferTo = accounts.filter { it.includeInShare }
        if (transferTo.isNotEmpty()) {
            appendLine("\uD83C\uDFE6 *Transfer to:*")
            appendLine()
            for (a in transferTo) {
                appendLine("\u2022 *${a.bank}*")
                appendLine()
                appendLine(if (a.holder.isNotBlank()) "${a.holder.uppercase()} - ${a.number}" else a.number)
                appendLine()
            }
        }
        append("_Split with Let's Split_")
    }

    fun share(context: Context, text: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(send, "Share split"))
    }
}

