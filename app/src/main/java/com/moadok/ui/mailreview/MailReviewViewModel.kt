package com.moadok.ui.mailreview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moadok.data.mail.BillingCycle
import com.moadok.data.mail.ParsedPayment
import com.moadok.data.mail.PaymentMailParser
import com.moadok.data.mail.PaymentMailResult
import com.moadok.data.mail.PaymentMailSearcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

sealed interface ReviewUiState {
    data object Loading : ReviewUiState
    data object NetworkError : ReviewUiState
    data object Empty : ReviewUiState
    data class Content(
        val items: List<ReviewItem>,
        val editingKey: String? = null,
        val saving: Boolean = false
    ) : ReviewUiState {
        val selectedCount: Int get() = items.count { it.selected && it.selectable }
    }
}

class MailReviewViewModel(
    private val searcher: PaymentMailSearcher,
    private val parser: PaymentMailParser,
    /** 이미 등록된 구독 이름 목록 (소문자) */
    private val registeredNames: suspend () -> Set<String>,
    /** 선택 항목 일괄 저장 */
    private val register: suspend (List<ImportedSubscription>) -> Result<Unit>
) : ViewModel() {

    private val _state = MutableStateFlow<ReviewUiState>(ReviewUiState.Loading)
    val state: StateFlow<ReviewUiState> = _state

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    private var registered: Set<String> = emptySet()

    init { load() }

    /** 다시 시도 버튼, FN-20 "다시 불러오기"에서도 호출 */
    fun load() {
        viewModelScope.launch {
            _state.value = ReviewUiState.Loading
            when (val r = searcher.search()) {
                is PaymentMailResult.Success -> {
                    registered = runCatching { registeredNames() }.getOrDefault(emptySet())
                    val items = toItems(parser.parse(r.mails))
                    _state.value =
                        if (items.isEmpty()) ReviewUiState.Empty else ReviewUiState.Content(items)
                }
                PaymentMailResult.NetworkError -> _state.value = ReviewUiState.NetworkError
                PaymentMailResult.Empty, PaymentMailResult.NotLinked -> _state.value = ReviewUiState.Empty
                PaymentMailResult.Loading -> Unit
            }
        }
    }

    /** 같은 서비스의 12개월치 메일 중 대표 1건만 사용 (정상 추출 우선, 그다음 최근 결제일) */
    private fun toItems(parsed: List<ParsedPayment>): List<ReviewItem> =
        parsed.groupBy { it.service }.map { (service, list) ->
            val best = list.sortedWith(
                compareBy<ParsedPayment> { it.needsCheck }
                    .thenByDescending { it.paymentDate ?: LocalDate.MIN }
            ).first()

            val item = ReviewItem(
                service = service,
                serviceName = service.displayName,
                amountText = best.amount?.stripTrailingZeros()?.toPlainString().orEmpty(),
                currency = best.currency ?: "KRW",
                nextPaymentDate = nextPaymentDate(best.paymentDate, best.cycle),
                cycle = best.cycle,
                alreadyRegistered = service.displayName.lowercase() in registered,
                selected = false
            )
            item.copy(selected = item.selectable)   // 정상 항목만 기본 선택
        }

    /** 마지막 결제일 + 주기 반복으로 오늘 이후의 다음 결제일 계산 */
    private fun nextPaymentDate(last: LocalDate?, cycle: BillingCycle?): LocalDate? {
        if (last == null || cycle == null) return last
        val today = LocalDate.now()
        var k = 1L
        fun at(n: Long): LocalDate =
            if (cycle == BillingCycle.MONTHLY) last.plusMonths(n) else last.plusYears(n)
        while (!at(k).isAfter(today)) k++
        return at(k)
    }

    // ---- 사용자 조작 ----

    fun toggle(key: String) =
        updateItem(key) { if (it.selectable) it.copy(selected = !it.selected) else it }

    fun openEdit(key: String) = updateContent { it.copy(editingKey = key) }

    fun closeEdit() = updateContent { it.copy(editingKey = null) }

    /** 수정 시트 저장. 값이 유효해져도 선택은 사용자가 직접 켠다 */
    fun saveEdit(key: String, name: String, amountText: String, date: LocalDate?, cycle: BillingCycle?) {
        updateContent { content ->
            content.copy(
                editingKey = null,
                items = content.items.map {
                    if (it.key != key) it else {
                        val edited = it.copy(
                            serviceName = name.trim(),
                            amountText = amountText,
                            nextPaymentDate = date,
                            cycle = cycle
                        )
                        val already = edited.serviceName.lowercase() in registered
                        edited.copy(
                            alreadyRegistered = already,
                            selected = edited.selected && edited.isComplete && !already
                        )
                    }
                }
            )
        }
    }

    fun registerSelected(onDone: (Int) -> Unit) {
        val content = _state.value as? ReviewUiState.Content ?: return
        val targets = content.items.filter { it.selected && it.selectable }
        if (targets.isEmpty() || content.saving) return

        updateContent { it.copy(saving = true) }
        viewModelScope.launch {
            val payload = targets.map {
                ImportedSubscription(
                    name = it.serviceName,
                    amount = it.amount!!,
                    currency = it.currency,
                    cycle = it.cycle!!,
                    nextPaymentDate = it.nextPaymentDate!!,
                    service = it.service
                )
            }
            register(payload)
                .onSuccess { onDone(payload.size) }
                .onFailure {
                    updateContent { c -> c.copy(saving = false) }
                    _message.value = "등록하지 못했어요. 다시 시도해 주세요"   // 임시 문구 (명세에 없음)
                }
        }
    }

    fun clearMessage() { _message.value = null }

    private fun updateContent(block: (ReviewUiState.Content) -> ReviewUiState.Content) {
        (_state.value as? ReviewUiState.Content)?.let { _state.value = block(it) }
    }

    private fun updateItem(key: String, block: (ReviewItem) -> ReviewItem) =
        updateContent { c -> c.copy(items = c.items.map { if (it.key == key) block(it) else it }) }
}