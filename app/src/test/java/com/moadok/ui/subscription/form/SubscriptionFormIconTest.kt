package com.moadok.ui.subscription.form

import com.moadok.data.model.Subscription
import com.moadok.data.repository.ServiceIcon
import com.moadok.data.repository.ServiceIconRepository
import com.moadok.data.repository.SubscriptionInput
import com.moadok.data.repository.SubscriptionRepository
import com.moadok.data.repository.SubscriptionResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/** FN-23: 구독 폼의 아이콘 검색(0.5초 디바운스)·자동 선택·사용자 선택 유지 */
@OptIn(ExperimentalCoroutinesApi::class)
class SubscriptionFormIconTest {
    private val dispatcher = StandardTestDispatcher()

    private val netflixVerified = ServiceIcon("https://thumb.wikimedia.org/netflix-icon.png", "https://commons/1", true)
    private val netflixSearch = ServiceIcon("https://thumb.wikimedia.org/netflix-kaos.png", "https://commons/2", false)
    private val alightSearch = ServiceIcon("https://thumb.wikimedia.org/alight.png", "https://commons/3", false)

    /** 이름별 검색 결과를 돌려주고, 몇 번 어떤 이름으로 불렸는지 기록 */
    private class FakeIcons(
        private val results: Map<String, List<ServiceIcon>>,
        private val uploadResult: Result<String> = Result.success("/api/images/uploaded-1")
    ) : ServiceIconRepository {
        val queries = mutableListOf<String>()
        val uploads = mutableListOf<ByteArray>()
        override suspend fun search(serviceName: String): List<ServiceIcon> {
            queries += serviceName
            return results[serviceName].orEmpty()
        }
        override suspend fun upload(jpeg: ByteArray): Result<String> {
            uploads += jpeg
            return uploadResult
        }
    }

    private class FakeSubscriptions(existing: Subscription? = null) : SubscriptionRepository {
        override val subscriptions: StateFlow<List<Subscription>> = MutableStateFlow(listOfNotNull(existing))
        var saved: SubscriptionInput? = null
        override fun getById(id: String) = subscriptions.value.find { it.id == id }
        override suspend fun add(input: SubscriptionInput): SubscriptionResult {
            saved = input
            return SubscriptionResult.Success(
                Subscription(id = "new", serviceName = input.serviceName, amount = input.amount,
                    nextPaymentDate = input.nextPaymentDate, iconUrl = input.iconUrl)
            )
        }
        override suspend fun update(id: String, input: SubscriptionInput) = add(input)
        override suspend fun delete(id: String) = Unit
        override suspend fun markAsCanceled(id: String) = Unit
    }

    private val icons = FakeIcons(mapOf(
        "Netflix" to listOf(netflixVerified, netflixSearch),
        "Alight Motion" to listOf(alightSearch)
    ))

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.type(vm: SubscriptionFormViewModel, text: String) {
        vm.onServiceNameChange(text)
        runCurrent()
    }

    @Test
    fun verifiedIconIsSelectedAutomaticallyAfterTypingStops() = runTest(dispatcher) {
        val vm = SubscriptionFormViewModel(null, FakeSubscriptions(), icons)
        type(vm, "Netflix")
        advanceTimeBy(499); runCurrent()
        assertEquals("0.5초 전에는 검색하지 않음", emptyList<String>(), icons.queries)

        advanceTimeBy(1); runCurrent()
        assertEquals(listOf("Netflix"), icons.queries)
        assertEquals(netflixVerified.imageUrl, vm.uiState.value.iconUrl)
        assertEquals(2, vm.uiState.value.iconCandidates.size)
    }

    @Test
    fun typingQuicklySearchesOnlyTheFinalName() = runTest(dispatcher) {
        val vm = SubscriptionFormViewModel(null, FakeSubscriptions(), icons)
        for (partial in listOf("N", "Ne", "Netf", "Netflix")) {
            type(vm, partial)
            advanceTimeBy(200)
        }
        advanceUntilIdle()
        assertEquals(listOf("Netflix"), icons.queries)
    }

    @Test
    fun unverifiedResultsAreShownButNotSelected() = runTest(dispatcher) {
        val vm = SubscriptionFormViewModel(null, FakeSubscriptions(), icons)
        type(vm, "Alight Motion")
        advanceUntilIdle()
        assertNull("검색 결과는 사용자가 골라야 함", vm.uiState.value.iconUrl)
        assertEquals(listOf(alightSearch), vm.uiState.value.iconCandidates)
    }

    @Test
    fun userChoiceIsKeptWhenNameChanges() = runTest(dispatcher) {
        val vm = SubscriptionFormViewModel(null, FakeSubscriptions(), icons)
        type(vm, "Alight Motion"); advanceUntilIdle()
        vm.onIconSelect(alightSearch.imageUrl)

        type(vm, "Netflix"); advanceUntilIdle()
        assertEquals("직접 고른 아이콘은 자동 선택으로 바뀌지 않음", alightSearch.imageUrl, vm.uiState.value.iconUrl)

        vm.onIconSelect(null)
        type(vm, "Netflix "); advanceUntilIdle()
        assertNull("'없음'을 고른 것도 유지", vm.uiState.value.iconUrl)
    }

    @Test
    fun clearingNameClearsAutoSelectedIcon() = runTest(dispatcher) {
        val vm = SubscriptionFormViewModel(null, FakeSubscriptions(), icons)
        type(vm, "Netflix"); advanceUntilIdle()
        type(vm, "")
        assertNull(vm.uiState.value.iconUrl)
        assertEquals(emptyList<ServiceIcon>(), vm.uiState.value.iconCandidates)
    }

    @Test
    fun selectedIconIsSaved() = runTest(dispatcher) {
        val repo = FakeSubscriptions()
        val vm = SubscriptionFormViewModel(null, repo, icons)
        type(vm, "Netflix"); advanceUntilIdle()
        vm.onAmountChange("17000")
        vm.onNextPaymentDateChange(LocalDate.now().plusDays(3))
        vm.onSaveClick(); advanceUntilIdle()
        assertEquals(netflixVerified.imageUrl, repo.saved?.iconUrl)
    }

    @Test
    fun editKeepsExistingIcon() = runTest(dispatcher) {
        val existing = Subscription(id = "1", serviceName = "Netflix", amount = 17000,
            nextPaymentDate = LocalDate.now().plusDays(3), iconUrl = "https://example.com/my-icon.png")
        val vm = SubscriptionFormViewModel("1", FakeSubscriptions(existing), icons)
        advanceUntilIdle()
        assertEquals("수정 화면은 저장된 아이콘 유지", existing.iconUrl, vm.uiState.value.iconUrl)
        assertEquals("후보는 바로 보여줌", listOf("Netflix"), icons.queries)
    }

    // ---- 직접 이미지 추가 (FN-23) ----

    @Test
    fun uploadedImageIsSelectedAndSaved() = runTest(dispatcher) {
        val repo = FakeSubscriptions()
        val vm = SubscriptionFormViewModel(null, repo, icons)
        type(vm, "My Service"); advanceUntilIdle()
        vm.onIconModeChange(IconMode.UPLOAD)
        vm.onIconImagePicked(byteArrayOf(1, 2, 3)); advanceUntilIdle()

        assertEquals("/api/images/uploaded-1", vm.uiState.value.iconUrl)
        assertEquals("/api/images/uploaded-1", vm.uiState.value.uploadedIconUrl)
        assertNull(vm.uiState.value.iconError)

        type(vm, "Netflix"); advanceUntilIdle()
        assertEquals("올린 아이콘은 이름이 바뀌어도 유지", "/api/images/uploaded-1", vm.uiState.value.iconUrl)

        vm.onAmountChange("5000")
        vm.onNextPaymentDateChange(LocalDate.now().plusDays(1))
        vm.onSaveClick(); advanceUntilIdle()
        assertEquals("/api/images/uploaded-1", repo.saved?.iconUrl)
    }

    @Test
    fun uploadFailureShowsSpecMessageAndKeepsPreviousIcon() = runTest(dispatcher) {
        val failing = FakeIcons(mapOf("Netflix" to listOf(netflixVerified)), Result.failure(RuntimeException("500")))
        val vm = SubscriptionFormViewModel(null, FakeSubscriptions(), failing)
        type(vm, "Netflix"); advanceUntilIdle()
        vm.onIconModeChange(IconMode.UPLOAD)
        vm.onIconImagePicked(byteArrayOf(1)); advanceUntilIdle()

        assertEquals(ICON_UPLOAD_FAILED, vm.uiState.value.iconError)
        assertEquals("이미지를 올리지 못했어요. 다시 시도해 주세요", ICON_UPLOAD_FAILED)
        assertEquals(netflixVerified.imageUrl, vm.uiState.value.iconUrl)
        assertEquals(false, vm.uiState.value.isUploadingIcon)
    }

    @Test
    fun unreadableImageShowsFormatMessageWithoutUploading() = runTest(dispatcher) {
        val vm = SubscriptionFormViewModel(null, FakeSubscriptions(), icons)
        vm.onIconImagePicked(null); advanceUntilIdle()
        assertEquals(ICON_FORMAT_INVALID, vm.uiState.value.iconError)
        assertEquals(0, icons.uploads.size)
    }

    @Test
    fun editWithUploadedIconOpensUploadMode() = runTest(dispatcher) {
        val existing = Subscription(id = "1", serviceName = "My Service", amount = 5000,
            nextPaymentDate = LocalDate.now().plusDays(3), iconUrl = "/api/images/abc")
        val vm = SubscriptionFormViewModel("1", FakeSubscriptions(existing), icons)
        advanceUntilIdle()
        assertEquals(IconMode.UPLOAD, vm.uiState.value.iconMode)
        assertEquals("/api/images/abc", vm.uiState.value.uploadedIconUrl)

        vm.onIconSelect(null)
        vm.onIconModeChange(IconMode.UPLOAD)
        assertEquals("탭을 다시 열면 올린 아이콘을 다시 선택", "/api/images/abc", vm.uiState.value.iconUrl)
    }
}
