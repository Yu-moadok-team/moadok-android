package com.moadok.ui.subscription.form

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moadok.data.model.PaymentCycle
import com.moadok.data.model.SubscriptionCategory
import com.moadok.data.repository.SubscriptionInput
import com.moadok.data.repository.SubscriptionRepository
import com.moadok.data.repository.SubscriptionResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

const val SERVICE_NAME_MAX = 30
const val PAYMENT_METHOD_MAX = 30
const val MEMO_MAX = 100

data class SubscriptionFormUiState(
    val isEditMode: Boolean = false,
    val serviceName: String = "",
    val currencyCode: String = "KRW",
    val amountText: String = "",
    val cycle: PaymentCycle = PaymentCycle.MONTHLY,
    val nextPaymentDate: LocalDate? = null,
    val paymentMethod: String = "",
    val startDate: LocalDate? = null,
    val category: SubscriptionCategory = SubscriptionCategory.ETC,
    val memo: String = "",
    val isLoading: Boolean = false,
    val amountError: String? = null,
    val nextPaymentDateError: String? = null,
    val showDiscardDialog: Boolean = false,
    val isDirty: Boolean = false,
    val saved: Boolean = false
) {
    val isSaveEnabled: Boolean
        get() {
            val amount = amountText.toLongOrNull()
            return serviceName.isNotBlank() &&
                amount != null && amount > 0 &&
                nextPaymentDate != null &&
                nextPaymentDateError == null &&
                !isLoading
        }
}

class SubscriptionFormViewModel(
    private val subscriptionId: String?,
    private val repository: SubscriptionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        SubscriptionFormUiState(isEditMode = subscriptionId != null)
    )
    val uiState: StateFlow<SubscriptionFormUiState> = _uiState.asStateFlow()

    init {
        subscriptionId?.let { id ->
            repository.getById(id)?.let { sub ->
                _uiState.update {
                    it.copy(
                        serviceName = sub.serviceName,
                        currencyCode = sub.currencyCode,
                        amountText = sub.amount.toString(),
                        cycle = sub.cycle,
                        nextPaymentDate = sub.nextPaymentDate,
                        paymentMethod = sub.paymentMethod ?: "",
                        startDate = sub.startDate,
                        category = sub.category,
                        memo = sub.memo ?: ""
                    )
                }
            }
        }
    }

    fun onServiceNameChange(value: String) {
        if (value.length <= SERVICE_NAME_MAX) {
            _uiState.update { it.copy(serviceName = value, isDirty = true) }
        }
    }

    fun onAmountChange(value: String) {
        if (value.all { it.isDigit() }) {
            _uiState.update { it.copy(amountText = value, amountError = null, isDirty = true) }
        }
    }

    fun onCycleChange(cycle: PaymentCycle) {
        _uiState.update { it.copy(cycle = cycle, isDirty = true) }
    }

    fun onNextPaymentDateChange(date: LocalDate) {
        val error = if (date.isBefore(LocalDate.now())) "오늘 이후 날짜만 선택할 수 있어요" else null
        _uiState.update { it.copy(nextPaymentDate = date, nextPaymentDateError = error, isDirty = true) }
    }

    fun onPaymentMethodChange(value: String) {
        if (value.length <= PAYMENT_METHOD_MAX) {
            _uiState.update { it.copy(paymentMethod = value, isDirty = true) }
        }
    }

    fun onStartDateChange(date: LocalDate?) {
        _uiState.update { it.copy(startDate = date, isDirty = true) }
    }

    fun onCategoryChange(category: SubscriptionCategory) {
        _uiState.update { it.copy(category = category, isDirty = true) }
    }

    fun onMemoChange(value: String) {
        if (value.length <= MEMO_MAX) {
            _uiState.update { it.copy(memo = value, isDirty = true) }
        }
    }

    fun onBackPressed(onConfirmExit: () -> Unit) {
        if (_uiState.value.isDirty) {
            _uiState.update { it.copy(showDiscardDialog = true) }
        } else {
            onConfirmExit()
        }
    }

    fun dismissDiscardDialog() {
        _uiState.update { it.copy(showDiscardDialog = false) }
    }

    fun onSaveClick() {
        val state = _uiState.value
        if (!state.isSaveEnabled) return
        val input = SubscriptionInput(
            serviceName = state.serviceName,
            currencyCode = state.currencyCode,
            amount = state.amountText.toLong(),
            cycle = state.cycle,
            nextPaymentDate = state.nextPaymentDate!!,
            paymentMethod = state.paymentMethod.ifBlank { null },
            startDate = state.startDate,
            category = state.category,
            memo = state.memo.ifBlank { null }
        )
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            val result = if (subscriptionId == null) repository.add(input) else repository.update(subscriptionId, input)
            when (result) {
                is SubscriptionResult.Success -> _uiState.update { it.copy(isLoading = false, saved = true) }
                is SubscriptionResult.Failure -> _uiState.update { it.copy(isLoading = false, amountError = result.message) }
            }
        }
    }
}
