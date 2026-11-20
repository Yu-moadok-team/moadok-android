package com.moadok.ui.party

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moadok.data.model.Party
import com.moadok.data.model.PartyRole
import com.moadok.di.AppContainer
import com.moadok.domain.party.PartyCalculator
import com.moadok.ui.common.ViewModelFactory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartyListScreen(
    appContainer: AppContainer,
    onAdd: () -> Unit,
    onEdit: (String) -> Unit
) {
    val vm: PartyListViewModel = viewModel(
        factory = ViewModelFactory { PartyListViewModel(appContainer.partyRepository) }
    )
    val parties by vm.parties.collectAsState()
    var deleteTarget by remember { mutableStateOf<Party?>(null) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("파티") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) { Icon(Icons.Default.Add, contentDescription = "파티 만들기") }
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
                    PartyCard(party, onEdit = { onEdit(party.id) }, onDelete = { deleteTarget = party })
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
}

@Composable
private fun PartyCard(party: Party, onEdit: () -> Unit, onDelete: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    val perPerson = PartyCalculator.perPerson(party.totalAmount, party.headcount)

    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(party.serviceName, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${if (party.role == PartyRole.HOST) "호스트" else "멤버"} · ${party.headcount}명 · 총 ${formatMoney(party.totalAmount, party.currencyCode)}",
                    style = MaterialTheme.typography.bodySmall
                )
                if (perPerson != null) {
                    if (party.role == PartyRole.HOST) {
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
    }
}