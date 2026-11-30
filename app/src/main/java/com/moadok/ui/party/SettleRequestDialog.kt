package com.moadok.ui.party

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.time.LocalDate

private const val PREFS = "settle_request"
private const val KEY_ACCOUNT = "account"

/** 정산 요청 문구. 계좌가 있으면 괄호로 덧붙임 */
fun settleRequestMessage(serviceName: String, month: Int, amountText: String, account: String): String =
    "$serviceName ${month}월 분담금 $amountText 보내주세요 🙏" +
        account.trim().takeIf { it.isNotEmpty() }?.let { " ($it)" }.orEmpty()

/**
 * 미납 파티원에게 보낼 정산 요청 메시지를 확인하고 공유 시트(카카오톡·문자 등)로 넘김.
 * 계좌는 한 번 입력하면 기기에 기억해 다음부터 자동으로 채움
 */
@Composable
fun SettleRequestDialog(
    memberName: String,
    serviceName: String,
    amountText: String,
    onMarkPaid: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    var account by remember { mutableStateOf(prefs.getString(KEY_ACCOUNT, "").orEmpty()) }
    val message = settleRequestMessage(serviceName, LocalDate.now().monthValue, amountText, account)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("$memberName 님에게 정산 요청") },
        text = {
            Column {
                OutlinedTextField(
                    value = account,
                    onValueChange = { if (it.length <= 40) account = it },
                    label = { Text("받을 계좌 (선택)") },
                    placeholder = { Text("예: 신한 110-123-456789") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Text("보낼 메시지", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(4.dp))
                Text(message, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(16.dp))
                // 이미 돈을 받았으면 여기서 바로 납부 완료로 변경
                OutlinedButton(
                    onClick = { onDismiss(); onMarkPaid() },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("받았어요 · 납부 완료로 변경") }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                prefs.edit().putString(KEY_ACCOUNT, account.trim()).apply()
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, message)
                }
                // 창을 먼저 닫고 공유 시트를 띄움 (창이 열린 채로 다른 화면으로 넘어가지 않게)
                onDismiss()
                context.startActivity(Intent.createChooser(send, "정산 요청 보내기"))
            }) { Text("보내기") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } }
    )
}
