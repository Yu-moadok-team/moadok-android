package com.moadok.ui.party

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moadok.data.model.Party
import com.moadok.data.model.PartyRole
import com.moadok.di.AppContainer
import com.moadok.domain.party.PartyCalculator
import com.moadok.ui.common.ViewModelFactory

private val PaidGreen = Color(0xFF2E7D32)
private val UnpaidOrange = Color(0xFFEF6C00)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartyListScreen(
    appContainer: AppContainer,
    onAdd: () -> Unit,
    onEdit: (String) -> Unit
) {
    val vm: PartyListViewModel = viewModel(
        factory = ViewModelFactory {
            PartyListViewModel(appContainer.partyRepository, appContainer.subscriptionRepository)
        }
    )
    val parties by vm.parties.collectAsState()
    var deleteTarget by remember { mutableStateOf<Party?>(null) }
    // 납부 상태 바텀시트 대상: (파티 ID, 파티원 순서)
    var sheetTarget by remember { mutableStateOf<Pair<String, Int>?>(null) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("파티") }) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAdd,
                elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp)
            ) { Icon(Icons.Default.Add, contentDescription = "파티 만들기") }
        }
    ) { padding ->
        if (parties.isEmpty()) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("아직 파티가 없어요", style = MaterialTheme.typography.titleMedium)   // 임시 문구
            }
        } else {
            LazyColumn(
                Modifier.padding(padding).fillMaxSize().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                items(parties, key = { it.id }) { party ->
                    PartyCard(
                        party = party,
                        onEdit = { onEdit(party.id) },
                        onDelete = { deleteTarget = party },
                        onMemberClick = { index -> sheetTarget = party.id to index }
                    )
                }
            }
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("이 파티를 삭제할까요?") },
            confirmButton = {
                TextButton(onClick = { vm.delete(target.id); deleteTarget = null }) { Text("삭제") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("취소") } }
        )
    }

    // FN-18: 파티원 납부 상태 선택 바텀시트
    sheetTarget?.let { (partyId, index) ->
        val party = parties.firstOrNull { it.id == partyId }
        if (party == null || party.role != PartyRole.HOST || index !in party.names.indices) {
            sheetTarget = null
        } else {
            val paid = party.paid.getOrElse(index) { false }
            ModalBottomSheet(onDismissRequest = { sheetTarget = null }) {
                Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp)) {
                    Text("${party.names[index]} 납부 상태", style = MaterialTheme.typography.titleMedium)   // 임시 문구
                    Spacer(Modifier.height(8.dp))
                    StatusOption("납부 완료", PaidGreen, selected = paid) {
                        vm.setPaid(partyId, index, true); sheetTarget = null
                    }
                    StatusOption("미납", UnpaidOrange, selected = !paid) {
                        vm.setPaid(partyId, index, false); sheetTarget = null
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusOption(label: String, color: Color, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = color, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        if (selected) Icon(Icons.Default.Check, contentDescription = "선택됨", tint = color)
    }
}

@Composable
private fun PartyCard(
    party: Party,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onMemberClick: (Int) -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val perPerson = PartyCalculator.perPerson(party.totalAmount, party.headcount)
    val isHost = party.role == PartyRole.HOST
    val unpaidCount = if (isHost) party.paid.count { !it } else 0

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(party.serviceName, style = MaterialTheme.typography.titleMedium)
                        // "N명 미납" 뱃지
                        if (unpaidCount > 0) {
                            Surface(shape = RoundedCornerShape(50), color = UnpaidOrange.copy(alpha = 0.15f)) {
                                Text(
                                    "${unpaidCount}명 미납", color = UnpaidOrange,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        "${if (isHost) "호스트" else "멤버"} · ${party.headcount}명 · 총 ${formatMoney(party.totalAmount, party.currencyCode)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (perPerson != null) {
                        if (isHost) {
                            val receive = PartyCalculator.hostReceive(party.totalAmount, party.headcount) ?: 0L
                            Text("1인당 ${formatMoney(perPerson, party.currencyCode)}", style = MaterialTheme.typography.bodyMedium)
                            Text("받을 금액 ${formatMoney(receive, party.currencyCode)}", style = MaterialTheme.typography.bodyMedium)
                        } else {
                            Text("보낼 금액 ${formatMoney(perPerson, party.currencyCode)}", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, contentDescription = "더보기") }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(text = { Text("수정") }, onClick = { menuOpen = false; onEdit() })
                        DropdownMenuItem(text = { Text("삭제") }, onClick = { menuOpen = false; onDelete() })
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            HorizontalDivider()

            if (isHost) {
                // 파티원 납부 상태: 이름을 누르면 바텀시트 (완료 초록 / 미납 주황)
                party.names.forEachIndexed { index, name ->
                    val paid = party.paid.getOrElse(index) { false }
                    Row(
                        Modifier.fillMaxWidth().clickable { onMemberClick(index) }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            if (paid) "납부 완료" else "미납",
                            color = if (paid) PaidGreen else UnpaidOrange,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
                Text(
                    "결제일마다 납부 상태가 미납으로 초기화돼요",   // 임시 문구 (명세는 "안내 문구 표시"만 있음)
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            } else {
                // 멤버 파티: 파티원 목록 대신 안내 (변경 UI 없음)
                Text(
                    "납부 상태는 호스트가 관리해요",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
        }
    }
}