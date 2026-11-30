package com.moadok.ui.subscription.form

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moadok.data.model.PaymentCycle
import com.moadok.data.model.SubscriptionCategory
import com.moadok.data.repository.NoServiceIconRepository
import com.moadok.data.repository.ServiceIcon
import com.moadok.data.repository.ServiceIconRepository
import com.moadok.data.repository.SubscriptionInput
import com.moadok.data.repository.UPLOADED_ICON_PREFIX
import com.moadok.data.repository.SubscriptionRepository
import com.moadok.data.repository.SubscriptionResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

const val SERVICE_NAME_MAX = 30
const val PAYMENT_METHOD_MAX = 30
const val MEMO_MAX = 100

/** FN-23 아이콘 방식: 서비스 이미지 불러오기(기본) / 직접 이미지 추가 */
enum class IconMode { SEARCH, UPLOAD }

/** FN-23 명세 문구 */
const val ICON_UPLOAD_FAILED = "이미지를 올리지 못했어요. 다시 시도해 주세요"
/** D-14(미결정)는 서버 구현 기준(JPG·PNG, 5MB)으로 안내. 앱이 JPEG로 변환하므로 사실상 읽을 수 없는 파일일 때만 표시 */
const val ICON_FORMAT_INVALID = "JPG·PNG 이미지(5MB 이하)만 올릴 수 있어요"

data class SubscriptionFormUiState(
    val isEditMode: Boolean = false,
    val serviceName: String = "",
    val currencyCode: String = "KRW",
    val amountText: String = "",
    val cycle: PaymentCycle = PaymentCycle.MONTHLY,
    val nextPaymentDate: LocalDate? = null,
    /** 무료 체험 중이면 nextPaymentDate 가 체험 종료일(= 첫 결제일) */
    val isFreeTrial: Boolean = false,
    val paymentMethod: String = "",
    val startDate: LocalDate? = null,
    val category: SubscriptionCategory = SubscriptionCategory.ETC,
    val memo: String = "",
    /** FN-23: 선택한 아이콘 주소. null 이면 첫 글자 아바타 (지원 서비스는 서버가 기본 아이콘을 채움) */
    val iconUrl: String? = null,
    val iconCandidates: List<ServiceIcon> = emptyList(),
    val isSearchingIcon: Boolean = false,
    val iconMode: IconMode = IconMode.SEARCH,
    /** 직접 올린 아이콘 주소("/api/images/{id}") */
    val uploadedIconUrl: String? = null,
    val isUploadingIcon: Boolean = false,
    val iconError: String? = null,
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
                !isLoading &&
                !isUploadingIcon
        }
}

class SubscriptionFormViewModel(
    private val subscriptionId: String?,
    private val repository: SubscriptionRepository,
    private val iconRepository: ServiceIconRepository = NoServiceIconRepository
) : ViewModel() {

    private var iconSearch: Job? = null
    /** 사용자가 아이콘을 직접 고르거나 '없음'을 누르면 true → 이름이 바뀌어도 자동 선택하지 않음 */
    private var iconPickedByUser = false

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
                        isFreeTrial = sub.isInTrial,
                        paymentMethod = sub.paymentMethod ?: "",
                        startDate = sub.startDate,
                        category = sub.category,
                        memo = sub.memo ?: "",
                        iconUrl = sub.iconUrl
                    )
                }
                // 수정 화면: 기존 아이콘을 유지하고 후보만 보여줌. 직접 올린 아이콘이면 '직접 이미지 추가' 탭으로
                iconPickedByUser = sub.iconUrl != null
                if (sub.iconUrl?.startsWith(UPLOADED_ICON_PREFIX) == true) {
                    _uiState.update { it.copy(iconMode = IconMode.UPLOAD, uploadedIconUrl = sub.iconUrl) }
                }
                searchIcons(sub.serviceName, delayMillis = 0)
            }
        }
    }

    fun onServiceNameChange(value: String) {
        if (value.length <= SERVICE_NAME_MAX) {
            _uiState.update { it.copy(serviceName = value, isDirty = true) }
            searchIcons(value)
        }
    }

    /** 입력이 멈추고 0.5초 뒤 검색. 확인된 아이콘(verified)이 1순위면 자동 선택 */
    private fun searchIcons(name: String, delayMillis: Long = 500) {
        iconSearch?.cancel()
        if (name.isBlank()) {
            _uiState.update {
                it.copy(iconCandidates = emptyList(), isSearchingIcon = false,
                    iconUrl = if (iconPickedByUser) it.iconUrl else null)
            }
            return
        }
        iconSearch = viewModelScope.launch {
            delay(delayMillis)
            _uiState.update { it.copy(isSearchingIcon = true) }
            val candidates = iconRepository.search(name)
            _uiState.update { state ->
                val auto = candidates.firstOrNull()?.takeIf { it.verified }?.imageUrl
                state.copy(
                    iconCandidates = candidates,
                    isSearchingIcon = false,
                    iconUrl = if (iconPickedByUser) state.iconUrl else auto
                )
            }
        }
    }

    /** null = 아이콘 없음(첫 글자 아바타) */
    fun onIconSelect(url: String?) {
        iconPickedByUser = true
        _uiState.update { it.copy(iconUrl = url, isDirty = true) }
    }

    fun onIconModeChange(mode: IconMode) {
        _uiState.update {
            // 직접 올린 아이콘이 있으면 탭을 바꿀 때 그 아이콘을 다시 선택
            if (mode == IconMode.UPLOAD && it.uploadedIconUrl != null) {
                iconPickedByUser = true
                it.copy(iconMode = mode, iconUrl = it.uploadedIconUrl, iconError = null)
            } else it.copy(iconMode = mode, iconError = null)
        }
    }

    /** FN-23 직접 이미지 추가: jpeg = 정사각형으로 자른 JPEG. null 이면 사진을 읽지 못한 것 */
    fun onIconImagePicked(jpeg: ByteArray?) {
        if (jpeg == null) {
            _uiState.update { it.copy(iconError = ICON_FORMAT_INVALID) }
            return
        }
        _uiState.update { it.copy(isUploadingIcon = true, iconError = null) }
        viewModelScope.launch {
            iconRepository.upload(jpeg)
                .onSuccess { url ->
                    iconPickedByUser = true
                    _uiState.update {
                        it.copy(isUploadingIcon = false, uploadedIconUrl = url, iconUrl = url, isDirty = true)
                    }
                }
                .onFailure { _uiState.update { it.copy(isUploadingIcon = false, iconError = ICON_UPLOAD_FAILED) } }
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

    fun onFreeTrialChange(enabled: Boolean) {
        _uiState.update { it.copy(isFreeTrial = enabled, isDirty = true) }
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
            memo = state.memo.ifBlank { null },
            iconUrl = state.iconUrl,
            trialEndDate = if (state.isFreeTrial) state.nextPaymentDate
                else subscriptionId?.let { repository.getById(it)?.trialEndDate }?.takeIf { it.isBefore(state.nextPaymentDate) }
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
