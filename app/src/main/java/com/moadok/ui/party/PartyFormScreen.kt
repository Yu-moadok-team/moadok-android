package com.moadok.ui.party

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moadok.data.model.PartyRole
import com.moadok.di.AppContainer
import com.moadok.domain.party.PartyCalculator
import com.moadok.ui.common.ViewModelFactory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartyFormScreen(
    appContainer: AppContainer,
    partyId: String?,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onAddSubscription: () -> Unit
) {
    val vm: PartyFormViewModel = viewModel(
        key = "party_form_$partyId",
        factory = ViewModelFactory {
            PartyFormViewModel(appContainer.partyRepository, appContainer.subscriptionRepository, partyId)
        }
    )
    val s by vm.state.collectAsState()
    var menuOpen by remember { mutableStateOf(false) }
    val currency = s.selected?.currencyCode ?: "KRW"

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (vm.isEdit) "파티 수정" else "파티 만들기") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로 가기")
                    }
                }
            )
        },
        bottomBar = {
            Button(
                onClick = { vm.submit(onSaved) },
                enabled = s.canSubmit,
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.dp)
            ) { Text(if (vm.isEdit) "저장하기" else "파티 만들기") }
        }
    ) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 공유할 구독: 등록된 구독에서 선택 (멤버로 참여하는 구독도 먼저 등록, D-15)
            Column {
                Text("공유할 구독", style = MaterialTheme.typography.labelLarge)
                Box {
                    OutlinedButton(onClick = { menuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(s.selected?.serviceName ?: "구독을 선택해 주세요", modifier = Modifier.weight(1f))
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        s.subscriptions.forEach { sub ->
                            DropdownMenuItem(
                                text = { Text(sub.serviceName) },
                                onClick = { vm.selectSubscription(sub); menuOpen = false }
                            )
                        }
                        if (s.subscriptions.isNotEmpty()) HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("새 구독 추가") },
                            leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null) },
                            onClick = { menuOpen = false; vm.onAddSubscriptionClick(); onAddSubscription() }
                        )
                    }
                }
                if (s.subscriptions.isEmpty()) {
                    // 등록된 구독이 없으면 바로 추가할 수 있게
                    TextButton(onClick = { vm.onAddSubscriptionClick(); onAddSubscription() }) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("새 구독 추가")
                    }
                }
            }

            OutlinedTextField(
                value = s.totalText, onValueChange = vm::setTotal,
                label = { Text("총 요금") }, singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // 본인 역할
            Column {
                Text("내 역할", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = s.role == PartyRole.HOST, onClick = { vm.setRole(PartyRole.HOST) }, label = { Text("호스트") })
                    FilterChip(selected = s.role == PartyRole.MEMBER, onClick = { vm.setRole(PartyRole.MEMBER) }, label = { Text("멤버") })
                }
            }

            // 인원 (본인 포함 2~6명)
            Column {
                Text("인원 (본인 포함)", style = MaterialTheme.typography.labelLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { vm.changeHeadcount(-1) }, enabled = s.headcount > PartyCalculator.MIN_HEADCOUNT) {
                        Icon(Icons.Default.Remove, contentDescription = "인원 줄이기")
                    }
                    Text("${s.headcount}명", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 16.dp))
                    IconButton(onClick = { vm.changeHeadcount(1) }, enabled = s.headcount < PartyCalculator.MAX_HEADCOUNT) {
                        Icon(Icons.Default.Add, contentDescription = "인원 늘리기")
                    }
                }
                if (s.headcount <= PartyCalculator.MIN_HEADCOUNT || s.headcount >= PartyCalculator.MAX_HEADCOUNT) {
                    Text("2~6명까지 함께할 수 있어요", style = MaterialTheme.typography.bodySmall)
                }
            }

            // 이름 칸: 호스트는 파티원 (인원-1)칸, 멤버는 호스트 이름 1칸
            if (s.role == PartyRole.HOST) {
                Text("파티원 이름", style = MaterialTheme.typography.labelLarge)
                val needed = s.headcount - 1
                s.names.take(s.nameSlots).forEachIndexed { index, name ->
                    OutlinedTextField(
                        value = name, onValueChange = { vm.setName(index, it) },
                        label = { Text("파티원 ${index + 1}") }, singleLine = true,
                        isError = s.namesTouched && name.isBlank(),
                        supportingText = {
                            if (s.namesTouched && name.isBlank()) Text("${needed}명 이상 입력해 주세요")
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                OutlinedTextField(
                    value = s.names.firstOrNull().orEmpty(), onValueChange = { vm.setName(0, it) },
                    label = { Text("호스트 이름") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // 계산 카드 (FN-17): 호스트는 1인당·받을 금액, 멤버는 보낼 금액
            val per = s.perPerson
            if (per != null) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (s.role == PartyRole.HOST) {
                            Text("1인당 금액 ${formatMoney(per, currency)}", style = MaterialTheme.typography.bodyLarge)
                            Text("받을 금액 ${formatMoney(s.hostReceive ?: 0L, currency)}", style = MaterialTheme.typography.bodyLarge)
                        } else {
                            Text("보낼 금액 ${formatMoney(per, currency)}", style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}